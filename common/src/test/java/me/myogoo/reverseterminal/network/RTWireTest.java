package me.myogoo.reverseterminal.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import appeng.menu.me.common.GridInventoryEntry;
import io.netty.buffer.Unpooled;
import me.myogoo.reverseterminal.RTAction;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;

final class RTWireTest {
    @Test
    void takeOrCraftRequiresAnExplicitFeatureInTheOpening() {
        for (long previous : new long[]{0, 47}) {
            var opening = RTUpdate.opening(9, 42, 6, 0x123456, true, false, previous, true);
            assertTrue(opening.supportsTakeOrCraft());
            assertEquals(previous == 0 ? 5 : 13, opening.data().length);
            // Protocol 6 prior to on-demand extraction used only the low five bits.
            var legacy = opening.data().clone();
            legacy[0] &= 0x1f;
            var oldServer = new RTUpdate(9, 42, opening.kind(), legacy);
            assertFalse(oldServer.supportsTakeOrCraft());
            assertEquals(opening.side(), oldServer.side());
            assertEquals(opening.previousSession(), oldServer.previousSession());
            assertTrue(oldServer.supportsPlayerSlotDeposit());
            assertFalse(new RTUpdate(9, 42, RTUpdate.Kind.DELTA, opening.data()).supportsTakeOrCraft());
            assertFalse(new RTUpdate(9, 42, opening.kind(), new byte[]{32}).supportsTakeOrCraft());
        }
    }

    @Test
    void wirelessRoutesAreDistinctFromFacesAndRequireAnExplicitFlag() {
        for (int route : new int[]{ RTUpdate.FIRST_WIRELESS, RTUpdate.FIRST_WIRELESS + 1, RTUpdate.MAX_ROUTE }) {
            var update = RTUpdate.opening(42, 6, route, 0x905acf, false, true, 99L);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                update.encode(buffer);
                var restored = RTUpdate.decode(buffer);
                assertEquals(route, restored.side());
                assertTrue(restored.minimized());
                assertEquals(99, restored.previousSession());
                restored.data()[1] = (byte) Direction.EAST.ordinal();
                assertEquals(-1, restored.side());
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    void largeDeltaKeepsItsOrderAndOneEndMarker() {
        var rows = new ArrayList<GridInventoryEntry>();
        for (int i = 1; i <= 60_000; i++) {
            rows.add(new GridInventoryEntry(i, null, Long.MAX_VALUE - i, 0, i % 2 == 0));
        }
        var packets = new ArrayList<byte[]>();
        assertTrue(RTWire.write(RegistryAccess.EMPTY, rows, packets::add));
        assertTrue(packets.size() >= 2);
        int count = 0;
        for (int n = 0; n < packets.size(); n++) {
            var data = packets.get(n);
            assertTrue(data.length <= RTUpdate.MAX_BYTES);
            var frame = RTWire.read(RegistryAccess.EMPTY, data);
            assertTrue(frame.complete());
            assertEquals(n == packets.size() - 1, frame.last());
            for (var entry : frame.entries()) {
                ++count;
                assertEquals(count, entry.getSerial());
                assertEquals(Long.MAX_VALUE - count, entry.getStoredAmount());
                assertEquals(count % 2 == 0, entry.isCraftable());
            }
        }
        assertEquals(rows.size(), count);
    }

    @Test
    void oneBadRowDoesNotConsumeTheNextRow() {
        var packets = new ArrayList<byte[]>();
        var rows = List.of(new GridInventoryEntry(1, null, 32, 0, false),
                new GridInventoryEntry(2, null, 0, 0, true));
        assertTrue(RTWire.write(RegistryAccess.EMPTY, rows, packets::add));
        var data = packets.get(0);
        data[1 + Integer.BYTES] = 0; // reserved serial in the first row
        var frame = RTWire.read(RegistryAccess.EMPTY, data);
        assertFalse(frame.complete());
        assertEquals(1, frame.entries().size());
        assertEquals(2, frame.entries().get(0).getSerial());
        assertTrue(frame.entries().get(0).isCraftable());
        assertFalse(RTWire.read(RegistryAccess.EMPTY, Arrays.copyOf(data, data.length - 1)).complete());
    }

    @Test
    void hammerCountsDoNotIncludeAnyJobOrItemPayload() {
        var status = new RTCraftingStatus(120, 79);
        assertEquals(8, status.encode().length);
        assertEquals(status, RTCraftingStatus.decode(status.encode()));
        assertEquals(RTCraftingStatus.EMPTY, RTCraftingStatus.decode(RTCraftingStatus.EMPTY.encode()));
    }

    @Test
    void invalidCountsAreIgnored() {
        for (var data : List.of(new byte[0], new byte[7], new byte[9], new RTCraftingStatus(1, 2).encode(),
                new RTCraftingStatus(1, -1).encode(), new RTCraftingStatus(-1, 0).encode())) {
            assertEquals(RTCraftingStatus.EMPTY, RTCraftingStatus.decode(data));
        }
    }

    @Test
    void requestsCarryMenuSessionViewAndSelection() {
        for (var action : RTAction.values()) {
            var request = new RTRequest(31, 42L, 3, action, 5);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.encode(buffer);
                assertEquals(12, buffer.readableBytes());
                assertEquals(request, RTRequest.decode(buffer));
                assertFalse(buffer.isReadable());
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    void playerSlotDepositRequiresAnIssuedVersion() {
        int version = 281_096;
        assertEquals(-1, RTRequest.playerSlotSelection(0, 0));
        assertEquals(-1, RTRequest.playerSlotSelection(0, RTRequest.MAX_SLOT_VERSION + 1));
        int selection = RTRequest.playerSlotSelection(35, version);
        assertEquals(-1, RTRequest.playerSlotSelection(-1, version));
        assertEquals(-1, RTRequest.playerSlotSelection(4096, version));
        assertEquals(9, RTAction.OPEN_CRAFTING_STATUS.ordinal());
        assertEquals(10, RTAction.PUT_PLAYER_SLOT.ordinal());
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RTRequest(31, 42L, 3, RTAction.PUT_PLAYER_SLOT, selection).encode(buffer);
            var request = RTRequest.decode(buffer);
            assertEquals(35, request.playerSlot());
            assertTrue(request.matchesPlayerSlot(version));
            assertFalse(request.matchesPlayerSlot(version + 1));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
        assertEquals(-1, new RTRequest(31, 42L, 3, RTAction.PUT_PLAYER_SLOT, -1).playerSlot());
        assertEquals(-1, new RTRequest(31, 42L, 3, RTAction.PUT_ALL, selection).playerSlot());
    }

    @Test
    void depositCapabilityRequiresAnOpenOrResumeAnnouncement() {
        byte[] supported = { RTUpdate.FEATURE_PUT_PLAYER_SLOT };
        assertFalse(new RTUpdate(1, 42L, RTUpdate.Kind.OPEN, new byte[0]).supportsPlayerSlotDeposit());
        assertTrue(new RTUpdate(1, 42L, RTUpdate.Kind.OPEN, supported).supportsPlayerSlotDeposit());
        assertTrue(new RTUpdate(1, 42L, RTUpdate.Kind.RESUME, supported).supportsPlayerSlotDeposit());
        assertFalse(new RTUpdate(1, 42L, RTUpdate.Kind.DELTA, supported).supportsPlayerSlotDeposit());
    }
    @Test
    void onlyAnInitialOpenMayRequestSearchInitialization() {
        var first = RTUpdate.opening(4, 101, 6, 0, true, false, 0, true);
        var reconnect = RTUpdate.opening(4, 102, 6, 0, true, false, 0, false);
        var returning = RTUpdate.opening(5, 103, 6, 0, true, false, 102, true);
        assertTrue(first.initialPanel());
        assertFalse(reconnect.initialPanel());
        assertFalse(returning.initialPanel());
        assertFalse(new RTUpdate(4, 104, RTUpdate.Kind.OPEN, new byte[]{16}).initialPanel());
        assertEquals(first.data().length, reconnect.data().length);
    }

    @Test
    void terminalAnnouncementsCarryIndependentSidesAndCraftingContinuations() {
        var first = RTUpdate.opening(7, 152, Direction.EAST, 0x31a465, true, false, 0);
        var second = RTUpdate.opening(7, 153, Direction.WEST, 0x3356ba, false, true, -226);

        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            first.encode(buffer);
            second.encode(buffer);
            var opened = RTUpdate.decode(buffer);
            var resumed = RTUpdate.decode(buffer);

            assertEquals(RTUpdate.Kind.OPEN, opened.kind());
            assertEquals(RTUpdate.Kind.RESUME, resumed.kind());
            assertEquals(7, opened.menuId());
            assertEquals(7, resumed.menuId());
            assertEquals(152L, opened.session());
            assertEquals(153L, resumed.session());
            assertEquals(Direction.EAST.ordinal(), opened.side());
            assertEquals(Direction.WEST.ordinal(), resumed.side());
            assertEquals(0x31a465, opened.cableColor());
            assertEquals(0x3356ba, resumed.cableColor());
            assertTrue(opened.primary());
            assertFalse(resumed.primary());
            assertFalse(opened.minimized());
            assertTrue(resumed.minimized());
            assertEquals(0L, opened.previousSession());
            assertEquals(-226L, resumed.previousSession());
            assertTrue(opened.supportsPlayerSlotDeposit());
            assertTrue(resumed.supportsPlayerSlotDeposit());
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void colorChangeAndMalformedAnnouncementsCannotClaimAPanel() {
        byte[] color = RTUpdate.colorData(0x1234ff);
        var repaint = new RTUpdate(9, 820, RTUpdate.Kind.COLOR, color);
        assertEquals(0x1234ff, repaint.cableColor());
        assertEquals(-1, repaint.side());
        assertFalse(repaint.primary());
        assertFalse(repaint.minimized());

        var open = RTUpdate.opening(9, 820, Direction.NORTH, 0x1234ff, true, true, 0);
        for (int size = 0; size < open.data().length; size++) {
            var truncated = new RTUpdate(open.menuId(), open.session(), open.kind(),
                    Arrays.copyOf(open.data(), size));
            assertEquals(-1, truncated.side());
            assertFalse(truncated.primary());
            assertFalse(truncated.minimized());
            assertEquals(0L, truncated.previousSession());
        }

        var outOfBounds = open.data().clone();
        outOfBounds[1] = 6;
        assertEquals(-1, new RTUpdate(9, 820, RTUpdate.Kind.OPEN, outOfBounds).side());
    }
}
