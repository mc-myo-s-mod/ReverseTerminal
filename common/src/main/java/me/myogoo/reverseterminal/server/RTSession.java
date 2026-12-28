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
import me.myogoo.reverseterminal.network.RTNetwork;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTCraftingStatus;
import me.myogoo.reverseterminal.network.RTUpdate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class RTSession {
    private static final byte[] EMPTY = new byte[0];
    private final RTHostSession host;
    private final ServerPlayer player;
    private final AbstractContainerMenu menu;
    private final RTAccess target;
    private final int route;

    private IGrid grid;
    private RTInventory inventory;
    private final RTViewStream stream = new RTViewStream();
    private long token;
    private int color;
    private boolean failed;
    private RTCraftingStatus lastStatus;

    RTSession(RTHostSession host, RTAccess target, int route) {
        this.host = host;
        player = host.player;
        menu = host.menu;
        this.target = target;
        this.route = route;
    }

    RTAccess target() { return target; }
    IGrid grid() { return grid; }
    long token() { return token; }

    IGrid candidateGrid() {
        return failed ? null : target.onlineGrid();
    }

    boolean matches(long requested) {
        return grid != null && token == requested;
    }

    boolean canDisplay(IGrid online) {
        // SET_VIEW follows actual panel visibility, including auto-collapsed tabs.
        // Probing a new route or a folded terminal must not spend its battery.
        return online == grid && stream.viewId() > 0
                ? target.tickPower(online) : target.availableWhileHidden(online);
    }

    boolean hasActiveView(int id) {
        return id > 0 && id == stream.viewId();
    }

    void sync(IGrid online, RTLoadBudget budget, boolean primary, long previous, boolean initialPanel) {
        if (!host.current()) {
            close();
            return;
        }
        int cableColor = target.color();
        boolean opening = grid == null;
        if (opening) {
            grid = online;
            do {
                token = ThreadLocalRandom.current().nextLong();
            } while (token == 0);
            color = cableColor;
            RTNetwork.send(player, RTUpdate.opening(menu.containerId, token, route, color, primary,
                    target.minimized(), previous, initialPanel));
        } else if (color != cableColor) {
            color = cableColor;
            send(RTUpdate.Kind.COLOR, RTUpdate.colorData(color));
        }
        long tick = budget.tick();
        boolean first = inventory == null;
        if (first) {
            // Existing subscribers must not skip a shared delta if load increases mid-stream.
            if (!stream.due(budget, System.nanoTime()) || !host.beginInventory(tick)) return;
            inventory = RTSessions.subscribe(online);
        }
        var view = inventory;
        var changes = view.update(online, tick, first, !stream.loaded());
        if (inventory != view || !host.current()) return;
        if (changes == null) {
            fail();
            return;
        }
        var status = view.craftingStatus(online, tick);
        if (inventory != view || !host.current()) return;
        if (first) RTNetwork.send(player, RTUpdate.snapshotBegin(menu.containerId, token, stream.viewId()));
        if (!status.equals(lastStatus)) {
            send(RTUpdate.Kind.CRAFTING_STATUS, status.encode());
            lastStatus = status;
        }
        if (inventory == view && host.current()) {
            stream.sendPage(player.level().registryAccess(), changes, bytes -> send(RTUpdate.Kind.DELTA, bytes));
        }
    }

    void setView(int id, long tick) {
        if (!stream.setView(id, tick, System.nanoTime())) return;
        if (inventory != null) {
            RTSessions.unsubscribe(grid, inventory);
            inventory = null;
        }
        lastStatus = null;
    }

    void act(RTRequest request) {
        var action = request.action();
        if (action == RTAction.SET_MINIMIZED) {
            target.setMinimized(request.entryId() != 0);
            return;
        }
        // Cursor deposits, bucket draining and status do not require a row serial.
        if (!stream.acceptsRow(request.viewId()) && action != RTAction.PUT_ALL && action != RTAction.PUT_ONE
                && action != RTAction.PUT_PLAYER_SLOT && action != RTAction.DRAIN
                && action != RTAction.OPEN_CRAFTING_STATUS) return;
        var carried = menu.getCarried();
        if (host.isTerminal(carried)) return;
        if (action == RTAction.OPEN_CRAFTING_STATUS || action == RTAction.OPEN_CRAFT_AMOUNT) {
            // A menu switch must never implicitly drop or place a stack from the machine cursor.
            if (!carried.isEmpty()) return;
            if (action == RTAction.OPEN_CRAFTING_STATUS) {
                RTSessions.openCrafting(host, target, grid, null);
            } else {
                var key = inventory.resolve(request.entryId());
                if (key == null || !grid.getCraftingService().isCraftable(key)) return;
                RTSessions.openCrafting(host, target, grid, key);
            }
            return; // Opening an AE2 menu synchronously closes this session.
        }
        var source = IActionSource.ofPlayer(player, target.actionHost());
        if (action == RTAction.DRAIN) {
            if (!RTContainers.drain(player, menu, grid, target.energy(grid), source)) return;
        } else if (action == RTAction.FILL || action == RTAction.QUICK_TAKE) {
            var key = inventory.resolve(request.entryId());
            boolean quick = action == RTAction.QUICK_TAKE;
            if (quick && (!carried.isEmpty() || key == null)) return;
            if (quick && key instanceof AEItemKey item) {
                if (!quickTake(item, source)) return;
            } else if (quick && !(key instanceof AEFluidKey)) {
                return;
            } else if (!RTContainers.fill(player, menu, grid, target.energy(grid), source, key)) {
                menu.broadcastChanges(); // a borrowed bucket could not be returned
                return;
            } else if (quick) {
                storeFilledContainer();
            }
        } else if (action == RTAction.PUT_PLAYER_SLOT) {
            if (!depositPlayerSlot(request, source)) return;
        } else if (action == RTAction.PUT_ALL || action == RTAction.PUT_ONE) {
            if (carried.isEmpty()) return;
            int count = action == RTAction.PUT_ONE ? 1 : carried.getCount();
            long inserted = RTNetworkDeposit.storeCursor(player, menu, count, target.energy(grid),
                    grid.getStorageService().getInventory(), source);
            if (inserted == 0) return;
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
            // The cell, not its displayed remainder, decides how much can be extracted.
            // A single powered request also handles partial stacks and compression cutoffs.
            int extracted = extract(item, count, source);
            if (extracted == 0 && action == RTAction.TAKE_OR_CRAFT) {
                if (host.current() && matches(request.session()) && stream.acceptsRow(request.viewId())
                        && menu.getCarried().isEmpty() && candidateGrid() == grid && target.canAct()
                        && grid.getCraftingService().isCraftable(item)) {
                    RTSessions.openCrafting(host, target, grid, item);
                }
                return;
            }
            if (extracted <= 0) return;
            menu.setCarried(item.toStack(extracted));
        }
        RTSessions.markDirty(grid);
        menu.broadcastChanges();
    }

    private boolean depositPlayerSlot(RTRequest request, IActionSource source) {
        var slot = RTPlayerSlots.depositSource(menu, player, request.playerSlot());
        if (slot == null || host.isTerminal(slot.getItem())) return false;
        var stack = slot.getItem().copy();
        if (!host.matchesSlot(request, slot.getContainerSlot(), stack)) return false;
        var key = AEItemKey.of(stack);
        if (key == null) return false;
        var energy = target.energy(grid);
        var storage = grid.getStorageService().getInventory();
        // Reserve the actual source stack before insertion since a storage provider may
        // itself update the player's inventory. Return any rejected items to the slot.
        long inserted = RTNetworkDeposit.move(stack.getCount(), energy, storage, key, source, (amount, simulate) -> {
            if (simulate) return amount;
            if (RTPlayerSlots.depositSource(menu, player, request.playerSlot()) != slot
                    || !ItemStack.matches(stack, slot.getItem())) return 0;
            var taken = slot.safeTake((int) amount, (int) amount, player);
            if (taken.isEmpty()) return 0;
            if (key.equals(AEItemKey.of(taken))) return taken.getCount();
            refundPlayerSlot(slot, taken);
            return 0;
        }, amount -> {
            refundPlayerSlot(slot, stack.copyWithCount((int) amount));
            return amount;
        });
        return inserted > 0;
    }

    private void refundPlayerSlot(Slot slot, ItemStack stack) {
        var remaining = slot.safeInsert(stack);
        if (!remaining.isEmpty()) player.getInventory().placeItemBackInInventory(remaining);
    }

    private int extract(AEItemKey key, int count, IActionSource source) {
        if (count <= 0) return 0;
        return (int) StorageHelper.poweredExtraction(target.energy(grid), grid.getStorageService().getInventory(),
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

    private boolean quickTake(AEItemKey key, IActionSource source) {
        // Reserve actual room before extraction. Inventory.add can silently void excess in creative.
        var inv = player.getInventory();
        var stack = key.toStack();
        int slot = inv.getSlotWithRemainingSpace(stack);
        if (slot < 0) slot = inv.getFreeSlot();
        if (slot < 0) return false;
        var existing = inv.getItem(slot);
        if (!existing.isEmpty() && !key.equals(AEItemKey.of(existing))) return false;
        int capacity = Math.min(stack.getMaxStackSize(), inv.getMaxStackSize()) - existing.getCount();
        int taken = extract(key, capacity, source);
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
        setView(0, 0);
        long closedToken = token;
        token = 0;
        grid = null;
        if (!player.hasDisconnected()) {
            try {
                RTNetwork.send(player, new RTUpdate(menu.containerId, closedToken, RTUpdate.Kind.CLOSE, EMPTY));
            } catch (RuntimeException e) {
                LogUtils.getLogger().debug("Could not send RT terminal closure", e);
            }
        }
    }

    void syncPlayerSlots(byte[] data) {
        send(RTUpdate.Kind.PLAYER_SLOTS, data);
    }

    private void send(RTUpdate.Kind kind, byte[] data) {
        if (token != 0 && host.current()) RTNetwork.send(player, new RTUpdate(menu.containerId, token, kind, data));
    }
}
