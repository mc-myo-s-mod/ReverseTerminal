package me.myogoo.reverseterminal.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import appeng.menu.me.common.GridInventoryEntry;
import net.minecraft.core.RegistryAccess;

final class RTWirePageTest {
    @Test
    void pagesKeepEveryRowInOrderAndOnlyTheLastFrameEndsTheSnapshot() {
        var rows = new ArrayList<GridInventoryEntry>();
        for (int i = 1; i <= 60_000; i++) {
            rows.add(new GridInventoryEntry(i, null, 37L * i, 0, i % 2 == 0));
        }

        int start = 0;
        int pages = 0;
        while (start < rows.size()) {
            var packets = new ArrayList<byte[]>();
            int next = RTWire.writePage(RegistryAccess.EMPTY, rows, start, packets::add);
            assertTrue(next > start);
            assertTrue(next - start <= RTWire.PAGE_ROWS);
            assertEquals(1, packets.size());
            assertTrue(packets.get(0).length <= RTWire.PAGE_BYTES);
            var frame = RTWire.read(RegistryAccess.EMPTY, packets.get(0));
            assertTrue(frame.complete());
            assertEquals(next == rows.size(), frame.last());
            assertEquals(next - start, frame.entries().size());
            for (var entry : frame.entries()) {
                int expected = ++start;
                assertEquals(expected, entry.getSerial());
                assertEquals(37L * expected, entry.getStoredAmount());
                assertEquals(expected % 2 == 0, entry.isCraftable());
            }
            pages++;
        }
        assertTrue(pages > 1);
    }

    @Test
    void emptySnapshotStillSendsOneCompletionFrame() {
        var packets = new ArrayList<byte[]>();
        assertEquals(0, RTWire.writePage(RegistryAccess.EMPTY, List.of(), 0, packets::add));
        assertEquals(1, packets.size());
        var frame = RTWire.read(RegistryAccess.EMPTY, packets.get(0));
        assertTrue(frame.last());
        assertTrue(frame.complete());
        assertTrue(frame.entries().isEmpty());
    }

    @Test
    void skippedRowsStillAdvanceTheCursorAndFinishTheSnapshot() {
        List<GridInventoryEntry> rows = Collections.nCopies(RTWire.PAGE_ROWS + 1, null);
        var packets = new ArrayList<byte[]>();

        int next = RTWire.writePage(RegistryAccess.EMPTY, rows, 0, packets::add);
        assertEquals(RTWire.PAGE_ROWS, next);
        assertEquals(1, packets.size());
        var first = RTWire.read(RegistryAccess.EMPTY, packets.get(0));
        assertFalse(first.last());
        assertTrue(first.entries().isEmpty());

        next = RTWire.writePage(RegistryAccess.EMPTY, rows, next, packets::add);
        assertEquals(rows.size(), next);
        assertEquals(2, packets.size());
        var last = RTWire.read(RegistryAccess.EMPTY, packets.get(1));
        assertTrue(last.last());
        assertTrue(last.entries().isEmpty());
    }
}
