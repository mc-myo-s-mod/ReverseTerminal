package me.myogoo.reverseterminal.server;

import java.util.concurrent.ThreadLocalRandom;

import com.mojang.logging.LogUtils;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageHelper;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTPlayerSlots;
import me.myogoo.reverseterminal.RTStatus;
import me.myogoo.reverseterminal.network.RTNetwork;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTCraftingStatus;
import me.myogoo.reverseterminal.network.RTUpdate;
import me.myogoo.reverseterminal.network.RTWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class RTSession {
    private static final byte[] EMPTY = new byte[0];
    private final RTHostSession host;
    private final ServerPlayer player;
    private final AbstractContainerMenu menu;
    private final RTTarget target;
    private final IActionSource source;

    private IGrid grid;
    private RTInventory inventory;
    private long token;
    private int color;
    private boolean failed;
    private RTCraftingStatus lastStatus;

    RTSession(RTHostSession host, RTTarget target) {
        this.host = host;
        player = host.player;
        menu = host.menu;
        this.target = target;
        source = IActionSource.ofPlayer(player, target.part());
    }

    RTTarget target() { return target; }
    IGrid grid() { return grid; }
    long token() { return token; }

    IGrid candidateGrid() {
        return !failed && target.valid(player) ? target.onlineGrid() : null;
    }

    boolean matches(long requested) {
        return grid != null && token == requested;
    }

    void sync(IGrid online, long tick, boolean primary, long previous) {
        if (online != candidateGrid() || !host.current()) {
            close();
            return;
        }
        int cableColor = target.part().cableColor();
        boolean opening = grid == null;
        if (opening) {
            grid = online;
            do {
                token = ThreadLocalRandom.current().nextLong();
            } while (token == 0);
            inventory = RTSessions.subscribe(online);
            color = cableColor;
            RTNetwork.send(player, RTUpdate.opening(menu.containerId, token, target.side(), color, primary,
                    target.part().minimized(), previous));
        } else if (color != cableColor) {
            color = cableColor;
            send(RTUpdate.Kind.COLOR, RTStatus.NONE, RTUpdate.colorData(color));
        }
        var view = inventory;
        if (view == null) return;
        var changes = view.update(online, tick, opening);
        if (inventory != view || !host.current()) return;
        if (changes == null) {
            fail();
            return;
        }
        var status = view.craftingStatus(online, tick);
        if (inventory != view || !host.current()) return;
        if (!status.equals(lastStatus)) {
            send(RTUpdate.Kind.CRAFTING_STATUS, RTStatus.NONE, status.encode());
            lastStatus = status;
        }
        if (!changes.isEmpty() && !RTWire.write(player.level().registryAccess(), changes,
                bytes -> send(RTUpdate.Kind.DELTA, RTStatus.NONE, bytes))) {
            message(RTStatus.SKIPPED);
        }
    }

    void act(RTRequest request) {
        var action = request.action();
        if (action == RTAction.SET_MINIMIZED) {
            target.part().setMinimized(request.entryId() != 0);
            return;
        }
        var carried = menu.getCarried();
        if (action == RTAction.OPEN_CRAFTING_STATUS || action == RTAction.OPEN_CRAFT_AMOUNT) {
            // A menu switch must never implicitly drop or place a stack from the machine cursor.
            if (!carried.isEmpty()) return;
            if (action == RTAction.OPEN_CRAFTING_STATUS) {
                RTSessions.openCrafting(host, target, grid, null);
            } else {
                var key = inventory.resolve(request.entryId());
                if (key == null || !grid.getCraftingService().isCraftable(key)) {
                    message(RTStatus.UNAVAILABLE);
                    return;
                }
                RTSessions.openCrafting(host, target, grid, key);
            }
            return; // Opening an AE2 menu synchronously closes this session.
        }
        if (action == RTAction.DRAIN) {
            if (!RTContainers.drain(player, menu, grid, source)) {
                message(RTStatus.CONTAINER);
                return;
            }
        } else if (action == RTAction.FILL || action == RTAction.QUICK_TAKE) {
            var key = inventory.resolve(request.entryId());
            boolean quick = action == RTAction.QUICK_TAKE;
            if (quick && (!carried.isEmpty() || key == null)) return;
            if (quick && key instanceof AEItemKey item) {
                if (!quickTake(item)) return;
            } else if (quick && !(key instanceof AEFluidKey)) {
                return;
            } else if (!RTContainers.fill(player, menu, grid, source, key)) {
                message(RTStatus.CONTAINER);
                menu.broadcastChanges(); // a borrowed bucket could not be returned
                return;
            } else if (quick) {
                storeFilledContainer();
            }
        } else if (action == RTAction.PUT_PLAYER_SLOT) {
            if (!depositPlayerSlot(request)) return;
        } else if (action == RTAction.PUT_ALL || action == RTAction.PUT_ONE) {
            if (carried.isEmpty()) return;
            int count = action == RTAction.PUT_ONE ? 1 : carried.getCount();
            var inserted = StorageHelper.poweredInsert(grid.getEnergyService(), grid.getStorageService().getInventory(),
                    AEItemKey.of(carried), count, source);
            if (inserted == 0) {
                message(RTStatus.FULL);
                return;
            }
            var remainder = carried.copy();
            remainder.shrink((int) inserted);
            menu.setCarried(remainder.isEmpty() ? ItemStack.EMPTY : remainder);
        } else {
            var key = inventory.resolve(request.entryId());
            if (key == null) return;
            // Never replace a cursor stack in response to a stale take packet.
            if (!(key instanceof AEItemKey item) || !carried.isEmpty()) return;
            int count = action == RTAction.TAKE_ONE ? 1 : item.getMaxStackSize();
            if (action == RTAction.TAKE_HALF) {
                var available = grid.getStorageService().getInventory().extract(key, count, Actionable.SIMULATE, source);
                count = (int) ((available + 1) / 2);
            }
            int extracted = extract(item, count);
            if (extracted <= 0) return;
            menu.setCarried(item.toStack(extracted));
        }
        if (inventory != null) inventory.markDirty();
        menu.broadcastChanges();
    }

    private boolean depositPlayerSlot(RTRequest request) {
        var slot = RTPlayerSlots.depositSource(menu, player, request.playerSlot());
        if (slot == null) return false;
        var stack = slot.getItem().copy();
        if (!host.playerSlots.matches(request, slot.getContainerSlot(), stack)) return false;
        var key = AEItemKey.of(stack);
        if (key == null) return false;
        var energy = grid.getEnergyService();
        var storage = grid.getStorageService().getInventory();
        // Reserve the actual source stack before insertion since a storage provider may
        // itself update the player's inventory. Return any rejected items to the slot.
        long inserted = RTTransfer.move(stack.getCount(), (amount, simulate) -> {
            if (simulate) return amount;
            if (RTPlayerSlots.depositSource(menu, player, request.playerSlot()) != slot
                    || !ItemStack.matches(stack, slot.getItem())) return 0;
            var taken = slot.safeTake((int) amount, (int) amount, player);
            if (taken.isEmpty()) return 0;
            if (key.equals(AEItemKey.of(taken))) return taken.getCount();
            refundPlayerSlot(slot, taken);
            return 0;
        }, (amount, simulate) -> StorageHelper.poweredInsert(energy, storage, key, amount, source,
                simulate ? Actionable.SIMULATE : Actionable.MODULATE), amount -> {
                    refundPlayerSlot(slot, stack.copyWithCount((int) amount));
                    return amount;
                });
        if (inserted <= 0) {
            message(RTStatus.FULL);
            return false;
        }
        return true;
    }

    private void refundPlayerSlot(Slot slot, ItemStack stack) {
        var remaining = slot.safeInsert(stack);
        if (!remaining.isEmpty()) player.getInventory().placeItemBackInInventory(remaining);
    }

    private int extract(AEItemKey key, int count) {
        if (count <= 0) return 0;
        return (int) StorageHelper.poweredExtraction(grid.getEnergyService(), grid.getStorageService().getInventory(),
                key, count, source);
    }

    private void storeFilledContainer() {
        // Inventory.add may report success while discarding the stack in creative.
        // Keep the cursor intact until the entire filled container has a real slot.
        var result = menu.getCarried();
        if (result.isEmpty()) return;
        var inv = player.getInventory();
        int slot = inv.getSlotWithRemainingSpace(result);
        if (slot < 0) slot = inv.getFreeSlot();
        if (slot < 0) return;
        var existing = inv.getItem(slot);
        int count = existing.getCount() + result.getCount();
        if (count > Math.min(inv.getMaxStackSize(), result.getMaxStackSize())) return;
        inv.setItem(slot, result.copyWithCount(count));
        inv.setChanged();
        menu.setCarried(ItemStack.EMPTY);
    }

    private boolean quickTake(AEItemKey key) {
        // Reserve actual room before extraction. Inventory.add can silently void excess in creative.
        var inv = player.getInventory();
        var stack = key.toStack();
        int slot = inv.getSlotWithRemainingSpace(stack);
        if (slot < 0) slot = inv.getFreeSlot();
        if (slot < 0) {
            message(RTStatus.FULL);
            return false;
        }
        var existing = inv.getItem(slot);
        if (!existing.isEmpty() && !key.equals(AEItemKey.of(existing))) return false;
        int capacity = Math.min(stack.getMaxStackSize(), inv.getMaxStackSize()) - existing.getCount();
        int taken = extract(key, capacity);
        if (taken > 0) {
            inv.setItem(slot, key.toStack(existing.getCount() + taken));
            inv.setChanged();
        }
        return taken > 0;
    }

    void fail() {
        failed = true;
        close();
    }

    void close() {
        if (grid == null) return;
        RTSessions.unsubscribe(grid, inventory);
        long closedToken = token;
        token = 0;
        grid = null;
        inventory = null;
        lastStatus = null;
        if (!player.hasDisconnected()) {
            try {
                RTNetwork.send(player, new RTUpdate(menu.containerId, closedToken, RTUpdate.Kind.CLOSE, RTStatus.NONE, EMPTY));
            } catch (RuntimeException e) {
                LogUtils.getLogger().debug("Could not send RT terminal closure", e);
            }
        }
    }

    private void message(RTStatus status) {
        send(RTUpdate.Kind.MESSAGE, status, EMPTY);
    }

    void syncPlayerSlots(byte[] data) {
        send(RTUpdate.Kind.PLAYER_SLOTS, RTStatus.NONE, data);
    }

    private void send(RTUpdate.Kind kind, RTStatus status, byte[] data) {
        if (token != 0 && host.current()) RTNetwork.send(player, new RTUpdate(menu.containerId, token, kind, status, data));
    }
}
