package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import appeng.client.gui.me.common.Repo;
import appeng.menu.me.common.GridInventoryEntry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTEntry;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTUpdate;
import me.myogoo.reverseterminal.network.RTCraftingStatus;
import me.myogoo.reverseterminal.network.RTWire;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.Slot;

/** AE2 serials and partially received frames are local to one grid, even on the same host menu. */
final class RTClientSession {
    private enum StorageState { WAITING, RECEIVING, READY }

    static final class Preferences {
        final RTSortSource sort = new RTSortSource();
        String lastSearch = "";
    }

    final long token;
    final int side;
    final String panelId;
    final boolean primary;
    final boolean initialPanel;
    final boolean supportsTakeOrCraft;
    final Preferences preferences;
    RTOverlay.View view;
    int cableColor;
    boolean minimized;

    private final boolean playerSlotDeposit;
    private Repo repo;
    private final Map<Integer, RTEntry> previews = new HashMap<>();
    private final List<GridInventoryEntry> pending = new ArrayList<>();
    private final LongOpenHashSet known = new LongOpenHashSet();
    private int viewSequence;
    private int requestedView;
    private boolean craftingReturn;
    private String search = "";
    private StorageState storageState = StorageState.WAITING;
    private long revision;
    private RTCraftingStatus crafting = RTCraftingStatus.EMPTY;

    RTClientSession(RTUpdate opening, Preferences preferences, RTOverlay.View view) {
        token = opening.session();
        side = opening.side();
        primary = opening.primary();
        panelId = "reverseterminal:network/" + side;
        cableColor = opening.cableColor();
        minimized = opening.minimized();
        initialPanel = opening.initialPanel();
        supportsTakeOrCraft = opening.supportsTakeOrCraft();
        craftingReturn = opening.kind() == RTUpdate.Kind.RESUME;
        playerSlotDeposit = opening.supportsPlayerSlotDeposit();
        this.preferences = preferences;
        this.view = view;
    }

    RTCraftingStatus crafting() {
        return crafting;
    }

    boolean consumeCraftingReturn() {
        boolean returning = craftingReturn;
        craftingReturn = false;
        return returning;
    }

    void accept(RTUpdate update) {
        if (update.kind() == RTUpdate.Kind.COLOR) {
            cableColor = update.cableColor();
        } else if (update.kind() == RTUpdate.Kind.CRAFTING_STATUS) {
            if (storageState != StorageState.WAITING) crafting = RTCraftingStatus.decode(update.data());
        } else if (update.kind() == RTUpdate.Kind.SNAPSHOT_BEGIN) {
            if (requestedView != 0 && update.viewId() == requestedView && storageState == StorageState.WAITING) {
                // AE2's Repo.clear() leaves the search cache keyed by serial. A new server
                // subscription may assign the same serial to a different item.
                repo = new Repo(() -> 0, preferences.sort);
                repo.setRowSize(0); // Ignore pins for items crafted on another network.
                repo.setSearchString(search);
                storageState = StorageState.RECEIVING;
            }
        } else if (update.kind() == RTUpdate.Kind.DELTA) {
            if (requestedView == 0 || storageState == StorageState.WAITING) return;
            var frame = RTWire.read(Minecraft.getInstance().player.level().registryAccess(), update.data());
            for (var entry : frame.entries()) {
                // Ignore subsequent serial-only deltas for keys skipped by either codec.
                if (entry.getWhat() != null) known.add(entry.getSerial());
                else if (!known.contains(entry.getSerial())) continue;
                if (!entry.isMeaningful()) known.remove(entry.getSerial());
                pending.add(entry);
            }
            if (frame.last()) {
                // A snapshot may span several ticks. Commit and sort it only after the last frame.
                boolean initial = storageState == StorageState.RECEIVING;
                repo.handleUpdate(initial, pending);
                storageState = StorageState.READY;
                pending.clear();
                previews.clear();
                revision++;
            }
        }
    }

    boolean storageReady() {
        return storageState == StorageState.READY;
    }

    boolean setStorageVisible(boolean visible) {
        if (visible == (requestedView != 0)) return false;
        if (visible) {
            viewSequence = viewSequence == Integer.MAX_VALUE ? 1 : viewSequence + 1;
            requestedView = viewSequence;
        } else {
            requestedView = 0;
            storageState = StorageState.WAITING;
            RTInventoryClicks.cancel(token);
            clearStorage();
        }
        send(RTAction.SET_VIEW, 0);
        return true;
    }

    private void clearStorage() {
        repo = null;
        crafting = RTCraftingStatus.EMPTY;
        pending.clear();
        known.clear();
        previews.clear();
        revision++;
    }

    void setPaused(boolean paused) {
        if (!storageReady() || repo.isPaused() == paused) return;
        repo.setPaused(paused);
        if (!paused) {
            // AE2 rebuilt the sorted view on release. Cached indices no longer identify the same keys.
            previews.clear();
            revision++;
        }
    }

    void refreshView() {
        if (storageReady()) {
            if (repo.isPaused()) repo.setPaused(false);
            else repo.updateView();
        }
        previews.clear();
        revision++;
    }

    long revision() {
        return revision;
    }

    void send(RTAction action, int entryId) {
        var menu = RTClientState.ownerOf(this);
        if (menu != null) RTSortSource.send(new RTRequest(menu.containerId, token, requestedView, action, entryId));
    }

    void setMinimized(boolean value) {
        minimized = value;
        send(RTAction.SET_MINIMIZED, value ? 1 : 0);
    }

    boolean canDepositPlayerSlots() {
        return playerSlotDeposit;
    }

    boolean depositPlayerSlot(Slot slot, int version) {
        if (!playerSlotDeposit) return false;
        int selection = RTRequest.playerSlotSelection(slot.index, version);
        if (selection < 0) return false;
        send(RTAction.PUT_PLAYER_SLOT, selection);
        return true;
    }

    int filter(String search) {
        if (!search.equals(this.search)) {
            this.search = search;
            if (repo != null) repo.setSearchString(search);
            refreshView();
        }
        // Ignore synthetic pins for items from other networks.
        return storageReady() ? repo.size() - repo.getPinnedEntries().size() : 0;
    }

    // Only build item previews as they scroll into view. A change to one stored
    // quantity must not copy the item components of every key on a large network.
    RTEntry entry(int index) {
        if (!storageReady() || index < 0 || index >= repo.size()) return null;
        return previews.computeIfAbsent(index, position -> {
            var entry = repo.get(position);
            if (entry == null || entry.getSerial() <= 0 || entry.getWhat() == null || !entry.isMeaningful()) return null;
            return new RTEntry(Math.toIntExact(entry.getSerial()), entry.getWhat(), entry.getStoredAmount(),
                    entry.isCraftable());
        });
    }
}
