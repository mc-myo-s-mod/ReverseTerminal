package me.myogoo.reverseterminal.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.menu.me.common.GridInventoryEntry;
import appeng.menu.me.common.IncrementalUpdateHelper;
import me.myogoo.reverseterminal.network.RTCraftingStatus;

/** Shared by the active RT viewers of one grid. All access is on the server thread. */
final class RTInventory {
    private static final int REFRESH_INTERVAL = 5;
    private final IncrementalUpdateHelper serials = new IncrementalUpdateHelper();
    private final Map<AEKey, Row> rows = new HashMap<>();
    private List<GridInventoryEntry> changes = List.of();
    private List<GridInventoryEntry> fullSnapshot;
    private long lastPoll = Long.MIN_VALUE;
    private long updateTick = Long.MIN_VALUE;
    private boolean dirty = true;
    private boolean failed;
    private int viewers;
    private int generation;
    private long nextCpuPoll;
    private RTCraftingStatus status = RTCraftingStatus.EMPTY;

    RTCraftingStatus craftingStatus(IGrid grid, long tick) {
        if (tick < nextCpuPoll) return status;
        nextCpuPoll = tick + 10;
        var cpus = grid.getCraftingService().getCpus();
        int busy = 0;
        for (var cpu : cpus) {
            if (cpu.isBusy()) ++busy;
        }
        return status = new RTCraftingStatus(cpus.size(), busy);
    }

    RTInventory retain() {
        viewers++;
        return this;
    }

    boolean release() {
        return --viewers == 0;
    }

    void markDirty() {
        dirty = true;
    }

    AEKey resolve(int id) {
        return id > 0 ? serials.getBySerial(id) : null;
    }

    List<GridInventoryEntry> update(IGrid grid, long tick, boolean full, boolean loading) {
        if (failed) return null;
        // Every viewer in this server tick reads the same sample. A later mutation
        // in the same tick leaves the dirty flag set for the next sample.
        if (updateTick != tick) {
            updateTick = tick;
            changes = List.of();
            // During a lone initial upload, keep the baseline stable. Still claim this
            // tick so a later subscriber cannot produce changes the sender would miss.
            boolean deferPoll = loading && !full && viewers == 1;
            if (!deferPoll && (dirty || lastPoll <= tick - REFRESH_INTERVAL)) {
                dirty = false;
                try {
                    boolean empty = rows.isEmpty();
                    changes = refresh(grid);
                    // A cold cache already produced every row with its full key. Reuse that
                    // immutable batch rather than building and retaining a second copy.
                    if (empty) fullSnapshot = changes;
                    else if (!changes.isEmpty()) fullSnapshot = null;
                    lastPoll = tick;
                } catch (RuntimeException e) {
                    // A provider can throw after some rows changed. Drop this
                    // snapshot for every viewer so none can miss a delta.
                    failed = true;
                    throw e;
                }
            }
        }
        if (!full) return changes;

        // A late joiner needs key data for every row, including rows that did not
        // change this tick. Build that list only when a viewer actually joins.
        if (fullSnapshot == null) {
            var entries = new ArrayList<GridInventoryEntry>(rows.size());
            rows.forEach((key, row) ->
                    entries.add(new GridInventoryEntry(row.serial, key, row.amount, 0, row.craftable)));
            fullSnapshot = entries;
        }
        return fullSnapshot;
    }

    private List<GridInventoryEntry> refresh(IGrid grid) {
        var stock = grid.getStorageService().getCachedInventory();
        Set<AEKey> craftables = grid.getCraftingService().getCraftables(key -> true);
        var updated = new ArrayList<GridInventoryEntry>();
        generation++;
        for (var entry : stock) {
            if (entry.getLongValue() > 0) {
                visit(updated, entry.getKey(), entry.getLongValue(), craftables.contains(entry.getKey()));
            }
        }
        for (var key : craftables) {
            if (stock.get(key) <= 0) visit(updated, key, 0, true);
        }
        var it = rows.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var row = entry.getValue();
            if (row.seen != generation) {
                updated.add(new GridInventoryEntry(row.serial, null, 0, 0, false));
                serials.removeSerial(entry.getKey());
                it.remove();
            }
        }
        return updated;
    }

    private void visit(List<GridInventoryEntry> changes, AEKey key, long amount, boolean craftable) {
        var row = rows.get(key);
        boolean first = row == null;
        if (first) {
            row = new Row(serials.getOrAssignSerial(key));
            rows.put(key, row);
        }
        row.seen = generation;
        if (first || row.amount != amount || row.craftable != craftable) {
            row.amount = amount;
            row.craftable = craftable;
            changes.add(new GridInventoryEntry(row.serial, first ? key : null, amount, 0, craftable));
        }
    }

    private static final class Row {
        final long serial;
        long amount;
        boolean craftable;
        int seen;

        Row(long serial) {
            this.serial = serial;
        }
    }
}
