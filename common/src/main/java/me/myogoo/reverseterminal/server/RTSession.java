package me.myogoo.reverseterminal.server;

import java.util.concurrent.ThreadLocalRandom;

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
    private static final byte[] OPEN_FEATURES = { RTUpdate.FEATURE_PUT_PLAYER_SLOT };
    final ServerPlayer player;
    final AbstractContainerMenu menu;
    private final RTTarget target;
    private final IActionSource source;

    private IGrid grid;
    private RTInventory inventory;
    private long token;
    private boolean needsFullInventory;
    private boolean returning;
    private int actions;
    private RTCraftingStatus lastStatus;

    RTSession(ServerPlayer player, AbstractContainerMenu menu, RTTarget target) {
        this.player = player;
        this.menu = menu;
        this.target = target;
        this.source = IActionSource.ofPlayer(player, target.part());
    }

    void resumedFrom(RTTarget previous) {
        returning = target.block() == previous.block() && target.part() == previous.part();
    }

    private boolean valid() {
        return player.containerMenu == menu && target.valid(player)
                && menu.stillValid(player) && player.containerMenu == menu;
    }

    boolean tick(long tick) {
        actions = 0;
        if (!valid()) return false;
        var online = target.onlineGrid();
        if (online != grid) {
            close();
            if (online != null) {
                grid = online;
                token = ThreadLocalRandom.current().nextLong();
                inventory = RTSessions.subscribe(online);
                needsFullInventory = true;
                send(returning ? RTUpdate.Kind.RESUME : RTUpdate.Kind.OPEN, RTStatus.NONE, OPEN_FEATURES);
                returning = false;
            }
        }
        if (grid == null) return true;
        var view = inventory;
        if (view == null) return false;
        var changes = view.update(grid, tick, needsFullInventory);
        if (changes == null || inventory != view) return false;
        var status = view.craftingStatus(grid, tick);
        if (!status.equals(lastStatus)) {
            send(RTUpdate.Kind.CRAFTING_STATUS, RTStatus.NONE, status.encode());
            lastStatus = status;
        }
        needsFullInventory = false;
        if (!changes.isEmpty() && !RTWire.write(player.level().registryAccess(), changes,
                bytes -> send(RTUpdate.Kind.DELTA, RTStatus.NONE, bytes))) {
            message(RTStatus.SKIPPED);
        }
        return true;
    }

    void act(RTRequest request) {
        if (grid == null || request.session() != token || request.menuId() != menu.containerId
                || ++actions > 16 || !valid() || target.onlineGrid() != grid) return;
        var carried = menu.getCarried();
        var action = request.action();
        if (action == RTAction.OPEN_CRAFTING_STATUS || action == RTAction.OPEN_CRAFT_AMOUNT) {
            // A menu switch must never implicitly drop or place a stack from the machine cursor.
            if (!carried.isEmpty()) return;
            if (action == RTAction.OPEN_CRAFTING_STATUS) {
                RTSessions.openCrafting(player, target, grid, null);
            } else {
                var key = inventory.resolve(request.entryId());
                if (key == null || !grid.getCraftingService().isCraftable(key)) {
                    message(RTStatus.UNAVAILABLE);
                    return;
                }
                RTSessions.openCrafting(player, target, grid, key);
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
            } else if (quick && player.addItem(menu.getCarried())) {
                // AE2 shift-clicks a borrowed, filled bucket into the inventory. When
                // the inventory is full, it stays on the cursor instead of being dropped.
                menu.setCarried(ItemStack.EMPTY);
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
        if (!request.matchesPlayerSlot(RTPlayerSlots.stackSignature(stack))) return false;
        var key = AEItemKey.of(stack);
        if (key == null) return false;
        var energy = grid.getEnergyService();
        var storage = grid.getStorageService().getInventory();
        // Reserve the actual source stack before insertion since a storage provider may
        // itself update the player's inventory. Return any rejected items to the slot.
        long inserted = RTTransfer.move(stack.getCount(), (amount, simulate) -> {
            if (simulate) return amount;
            if (RTPlayerSlots.depositSource(menu, player, request.playerSlot()) != slot
                    || !key.equals(AEItemKey.of(slot.getItem()))) return 0;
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

    void close() {
        lastStatus = null;
        if (grid == null) return;
        RTSessions.unsubscribe(grid, inventory);
        grid = null;
        inventory = null;
        if (!player.hasDisconnected()) send(RTUpdate.Kind.CLOSE, RTStatus.NONE, EMPTY);
    }

    private void message(RTStatus status) {
        send(RTUpdate.Kind.MESSAGE, status, EMPTY);
    }

    private void send(RTUpdate.Kind kind, RTStatus status, byte[] data) {
        RTNetwork.send(player, new RTUpdate(menu.containerId, token, kind, status, data));
    }
}
