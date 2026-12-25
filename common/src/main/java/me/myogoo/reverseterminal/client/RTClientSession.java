package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import appeng.client.gui.me.common.Repo;
import appeng.menu.me.common.GridInventoryEntry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTEntry;
import me.myogoo.reverseterminal.RTStatus;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTUpdate;
import me.myogoo.reverseterminal.network.RTCraftingStatus;
import me.myogoo.reverseterminal.network.RTWire;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

/** AE2 serials and partially received frames are local to one grid, even on the same host menu. */
final class RTClientSession {
    static final class Preferences {
        final RTSortSource sort = new RTSortSource();
        String lastSearch = "";
    }

    final long token;
    final int side;
    final String panelId;
    final boolean primary;
    final Preferences preferences;
    RTOverlay.View view;
    int cableColor;
    boolean minimized;

    private final boolean playerSlotDeposit;
    private final Repo repo;
    private final Map<Integer, RTEntry> previews = new HashMap<>();
    private final List<GridInventoryEntry> pending = new ArrayList<>();
    private final LongOpenHashSet known = new LongOpenHashSet();
    private long revision;
    private Component message;
    private long messageUntil;
    private RTCraftingStatus crafting = RTCraftingStatus.EMPTY;

    RTClientSession(RTUpdate opening, Preferences preferences, RTOverlay.View view) {
        token = opening.session();
        side = opening.side();
        primary = opening.primary();
        panelId = "reverseterminal:network/" + side;
        cableColor = opening.cableColor();
        minimized = opening.minimized();
        playerSlotDeposit = opening.supportsPlayerSlotDeposit();
        this.preferences = preferences;
        this.view = view;
        repo = new Repo(() -> 0, preferences.sort);
        // Disable synthetic pins for items recently crafted on other networks.
        repo.setRowSize(0);
    }

    RTCraftingStatus crafting() {
        return crafting;
    }

    void accept(RTUpdate update) {
        if (update.kind() == RTUpdate.Kind.COLOR) {
            cableColor = update.cableColor();
        } else if (update.kind() == RTUpdate.Kind.MESSAGE) {
            show(update.status());
        } else if (update.kind() == RTUpdate.Kind.CRAFTING_STATUS) {
            crafting = RTCraftingStatus.decode(update.data());
        } else if (update.kind() == RTUpdate.Kind.DELTA) {
            var frame = RTWire.read(Minecraft.getInstance().player.level().registryAccess(), update.data());
            if (!frame.complete()) show(RTStatus.SKIPPED);
            for (var entry : frame.entries()) {
                // Ignore subsequent serial-only deltas for keys skipped by either codec.
                if (entry.getWhat() != null) known.add(entry.getSerial());
                else if (!known.contains(entry.getSerial())) continue;
                if (!entry.isMeaningful()) known.remove(entry.getSerial());
                pending.add(entry);
            }
            if (frame.last()) {
                // Repo.handleUpdate sorts the view. Do it once per sampling interval.
                repo.handleUpdate(false, pending);
                pending.clear();
                previews.clear();
                revision++;
            }
        }
    }

    private void show(RTStatus status) {
        message = Component.translatable("gui.reverseterminal.status." + status.name().toLowerCase(Locale.ROOT));
        messageUntil = System.nanoTime() + 4_000_000_000L;
    }

    void setPaused(boolean paused) {
        if (repo.isPaused() == paused) return;
        repo.setPaused(paused);
        if (!paused) {
            // AE2 rebuilt the sorted view on release. Cached indices no longer identify the same keys.
            previews.clear();
            revision++;
        }
    }

    void refreshView() {
        if (repo.isPaused()) repo.setPaused(false);
        else repo.updateView();
        previews.clear();
        revision++;
    }

    long revision() {
        return revision;
    }

    Component status() {
        return System.nanoTime() < messageUntil ? message : null;
    }

    void send(RTAction action, int entryId) {
        var menu = RTClientState.ownerOf(this);
        if (menu != null) RTSortSource.send(new RTRequest(menu.containerId, token, action, entryId));
    }

    void setMinimized(boolean value) {
        minimized = value;
        send(RTAction.SET_MINIMIZED, value ? 1 : 0);
    }

    boolean depositPlayerSlot(Slot slot, int version) {
        if (!playerSlotDeposit) return false;
        int selection = RTRequest.playerSlotSelection(slot.index, version);
        if (selection < 0) return false;
        send(RTAction.PUT_PLAYER_SLOT, selection);
        return true;
    }

    int filter(String search) {
        if (!search.equals(repo.getSearchString())) {
            repo.setSearchString(search);
            refreshView();
        }
        // Ignore synthetic pins for items from other networks.
        return repo.size() - repo.getPinnedEntries().size();
    }

    // Only build item previews as they scroll into view. A change to one stored
    // quantity must not copy the item components of every key on a large network.
    RTEntry entry(int index) {
        if (index < 0 || index >= repo.size()) return null;
        return previews.computeIfAbsent(index, position -> {
            var entry = repo.get(position);
            if (entry == null || entry.getSerial() <= 0 || entry.getWhat() == null || !entry.isMeaningful()) return null;
            return new RTEntry(Math.toIntExact(entry.getSerial()), entry.getWhat(), entry.getStoredAmount(),
                    entry.isCraftable());
        });
    }
}
