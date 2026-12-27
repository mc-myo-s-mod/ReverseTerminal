package me.myogoo.reverseterminal.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import appeng.menu.me.common.GridInventoryEntry;
import me.myogoo.reverseterminal.network.RTUpdate;
import me.myogoo.reverseterminal.network.RTWire;
import net.minecraft.core.RegistryAccess;

class RTViewStreamTest {
    private final RTViewStream stream = new RTViewStream();
    private final List<RTWire.Frame> frames = new ArrayList<>();

    private static GridInventoryEntry row(int serial, int count) {
        return new GridInventoryEntry(serial, null, count, 0, false);
    }

    private static List<GridInventoryEntry> largeSnapshot() {
        return IntStream.rangeClosed(1, 1200).mapToObj(i -> row(i, 1)).toList();
    }

    private void send(List<GridInventoryEntry> changes) {
        stream.sendPage(RegistryAccess.EMPTY, changes,
                bytes -> frames.add(RTWire.read(RegistryAccess.EMPTY, bytes)));
    }

    private static RTLoadBudget at(long tick, float mspt, boolean spareTime) {
        return RTLoadBudget.forTick(tick, mspt, 50.0f, () -> spareTime);
    }

    @Test
    void delayTracksTheShareOfAvailableTickTime() {
        assertEquals(3, at(0, 1, true).delayTicks());
        assertEquals(3, at(0, 15, true).delayTicks());
        assertEquals(6, at(0, 30, true).delayTicks());
        assertEquals(9, at(0, 45, true).delayTicks());
        assertEquals(10, at(0, 80, true).delayTicks());
        assertEquals(6, RTLoadBudget.forTick(0, 15, 25, () -> true).delayTicks());
        assertEquals(6, RTLoadBudget.forTick(0, 60, 100, () -> true).delayTicks());
    }

    @Test
    void missingTimingSamplesUseTheNormalDelay() {
        for (float bad : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY}) {
            assertEquals(6, at(0, bad, true).delayTicks());
            assertEquals(6, RTLoadBudget.forTick(0, 10, bad, () -> true).delayTicks());
        }
    }

    @Test
    void reactToLoadChangesWithoutRestartingTheWait() {
        assertFalse(stream.due(at(1000, 5, true), 1_000_000_000L));
        assertTrue(stream.setView(1, 1000, 0));
        assertFalse(stream.due(at(1002, 5, true), 100_000_000L));
        assertFalse(stream.setView(1, 1002, 100_000_000L));
        assertFalse(stream.setView(-1, 1003, 150_000_000L));
        assertFalse(stream.due(at(1003, 45, true), 150_000_000L));
        assertFalse(stream.due(at(1004, 5, false), 200_000_000L));
        assertTrue(stream.due(at(1005, 5, true), 250_000_000L));
    }

    @Test
    void saturationAndLowTpsCannotPostponeAViewIndefinitely() {
        stream.setView(1, 100, 10);
        assertFalse(stream.due(at(109, 60, false), 540_000_010L));
        assertTrue(stream.due(at(110, 60, false), 600_000_010L));
        assertFalse(stream.due(at(102, 400, false), 750_000_009L));
        assertTrue(stream.due(at(102, 400, false), 750_000_010L));
    }

    @Test
    void budgetChecksRemainingTimeAtAdmissionAndFoldingResetsBothClocks() {
        var spare = new java.util.concurrent.atomic.AtomicBoolean(true);
        var budget = RTLoadBudget.forTick(6, 30, 50, spare::get);
        stream.setView(1, 0, 0);
        assertFalse(stream.due(at(5, 30, true), 250_000_000L));
        assertTrue(stream.due(budget, 300_000_000L));
        spare.set(false);
        assertFalse(stream.due(budget, 300_000_001L));
        assertTrue(stream.setView(0, 6, 300_000_002L));
        assertFalse(stream.due(at(40, 1, true), 2_000_000_000L));
        assertTrue(stream.setView(2, 40, 2_000_000_000L));
        assertFalse(stream.due(at(42, 1, true), 2_100_000_000L));
        assertTrue(stream.due(at(43, 1, true), 2_150_000_000L));
        assertEquals(2, stream.viewId());
    }

    @Test
    void reopeningCannotFinishAnAbandonedSnapshot() {
        stream.setView(1, 10, 0);
        send(largeSnapshot());
        send(List.of(row(10, 900)));
        assertFalse(stream.loaded());
        assertFalse(frames.get(0).last());
        assertTrue(stream.setView(0, 17, 0));
        stream.setView(2, 20, 0);
        send(List.of(row(22, 13)));
        send(List.of());
        assertEquals(3, frames.size());
        assertTrue(stream.loaded());
        var fresh = frames.get(2);
        assertTrue(fresh.last());
        assertEquals(1, fresh.entries().size());
        assertEquals(22, fresh.entries().get(0).getSerial());
        assertEquals(13, fresh.entries().get(0).getStoredAmount());
    }

    @Test
    void sharedGridChangesSurvivePagedSnapshotAndUseLatestCounts() {
        stream.setView(1, 1, 0);
        send(largeSnapshot());
        send(List.of(row(3, 8), row(1, 50)));
        send(List.of(row(3, 18), row(1, 0)));
        assertTrue(stream.loaded());
        assertTrue(frames.get(2).last());
        assertEquals(1200, frames.stream().mapToInt(f -> f.entries().size()).sum());
        send(List.of(row(3, 24)));
        send(List.of());
        assertEquals(4, frames.size());
        var delta = frames.get(3);
        assertTrue(delta.last());
        assertEquals(2, delta.entries().size());
        assertEquals(3, delta.entries().get(0).getSerial());
        assertEquals(24, delta.entries().get(0).getStoredAmount());
        assertEquals(1, delta.entries().get(1).getSerial());
        assertFalse(delta.entries().get(1).isMeaningful());
    }

    @Test
    void emptySnapshotFinishesOnceAndOrdinaryIdleTicksSendNothing() {
        stream.setView(77, 10, 0);
        send(List.of());
        send(List.of());
        assertEquals(1, frames.size());
        assertTrue(stream.loaded());
        assertTrue(frames.get(0).last());
        assertTrue(frames.get(0).entries().isEmpty());
        stream.setView(0, 22, 0);
        assertFalse(stream.loaded());
    }

    @Test
    void oldRowClicksCannotReuseNewSerialNumbers() {
        stream.setView(1, 1, 0);
        assertFalse(stream.acceptsRow(1));
        send(List.of(row(1, 9)));
        assertTrue(stream.acceptsRow(1));
        stream.setView(0, 10, 0);
        assertFalse(stream.acceptsRow(1));
        stream.setView(2, 12, 0);
        send(List.of(row(1, 42)));
        assertFalse(stream.acceptsRow(1));
        assertTrue(stream.acceptsRow(2));
    }

    @Test
    void onlySnapshotStartCanCarryAViewId() {
        var begin = RTUpdate.snapshotBegin(12, 458L, 405);
        assertEquals(405, begin.viewId());
        assertEquals(0, new RTUpdate(12, 458L, RTUpdate.Kind.DELTA, begin.data()).viewId());
        assertEquals(0, new RTUpdate(12, 458L, RTUpdate.Kind.SNAPSHOT_BEGIN, new byte[1]).viewId());
    }
}
