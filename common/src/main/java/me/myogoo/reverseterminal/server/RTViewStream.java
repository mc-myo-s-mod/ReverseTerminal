package me.myogoo.reverseterminal.server;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import appeng.menu.me.common.GridInventoryEntry;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import me.myogoo.reverseterminal.network.RTWire;
import net.minecraft.core.RegistryAccess;

/** One player's view of a shared inventory. No live AE2 iterator survives a server tick. */
final class RTViewStream {
    private int viewId;
    private long requestedTick;
    private long requestedNanos;
    private List<GridInventoryEntry> batch;
    private int cursor;
    private Long2ObjectLinkedOpenHashMap<GridInventoryEntry> deferred;
    private boolean loaded;

    int viewId() { return viewId; }
    boolean loaded() { return loaded; }

    // Releasing the last subscription may reset AE2 serials. A delayed click for a
    // numbered row from the previous expansion must never resolve against the new map.
    boolean acceptsRow(int requestedView) {
        return loaded && viewId != 0 && requestedView == viewId;
    }

    boolean setView(int id, long tick, long nowNanos) {
        if (id < 0 || id == viewId) return false;
        viewId = id;
        requestedTick = tick;
        requestedNanos = nowNanos;
        batch = null;
        deferred = null;
        cursor = 0;
        loaded = false;
        return true;
    }

    boolean due(RTLoadBudget budget, long nowNanos) {
        return viewId > 0 && budget.allowsStart(requestedTick, nowNanos - requestedNanos);
    }

    /** Retain only the latest absolute quantity for each serial while a previous batch is in flight. */
    private void defer(List<GridInventoryEntry> changes) {
        if (changes.isEmpty()) return;
        if (deferred == null) deferred = new Long2ObjectLinkedOpenHashMap<>();
        for (var change : changes) {
            long serial = change.getSerial();
            var prior = deferred.get(serial);
            if (prior != null && prior.getWhat() != null && change.getWhat() == null) {
                if (!change.isMeaningful()) {
                    // This item appeared and disappeared before its first key was sent.
                    deferred.remove(serial);
                    continue;
                }
                change = new GridInventoryEntry(serial, prior.getWhat(), change.getStoredAmount(),
                        change.getRequestableAmount(), change.isCraftable());
            }
            deferred.put(serial, change);
        }
    }

    /** Send at most one page. The first batch replaces the repo even if the network is empty. */
    void sendPage(RegistryAccess registries, List<GridInventoryEntry> changes, Consumer<byte[]> sink) {
        if (batch != null || deferred != null) {
            defer(changes);
            if (batch == null) {
                batch = new ArrayList<>(deferred.values());
                deferred = null;
            }
        } else {
            batch = changes;
        }
        if (loaded && batch.isEmpty()) {
            batch = null;
            return;
        }
        var sending = batch;
        int next = RTWire.writePage(registries, sending, cursor, sink);
        if (batch != sending) return; // A callback closed or replaced the view.
        if (next == sending.size()) {
            batch = null;
            cursor = 0;
            loaded = true;
        } else {
            cursor = next;
        }
    }
}
