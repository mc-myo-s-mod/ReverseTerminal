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
import me.myogoo.reverseterminal.RTStatus;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;

final class RTWireTest {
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
    void openingNativeScreensOnlySendsTheSessionAndSelection() {
        for (var action : RTAction.values()) {
            var request = new RTRequest(31, 42L, action, 5);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.encode(buffer);
                assertEquals(11, buffer.readableBytes());
                assertEquals(request, RTRequest.decode(buffer));
                assertFalse(buffer.isReadable());
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    void playerSlotDepositUsesTheOriginalRequestLayout() {
        int signature = -281_096_444;
        int selection = RTRequest.playerSlotSelection(35, signature);
        assertEquals(-1, RTRequest.playerSlotSelection(-1, signature));
        assertEquals(-1, RTRequest.playerSlotSelection(4096, signature));
        assertEquals(9, RTAction.OPEN_CRAFTING_STATUS.ordinal());
        assertEquals(10, RTAction.PUT_PLAYER_SLOT.ordinal());
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RTRequest(31, 42L, RTAction.PUT_PLAYER_SLOT, selection).encode(buffer);
            var request = RTRequest.decode(buffer);
            assertEquals(35, request.playerSlot());
            assertTrue(request.matchesPlayerSlot(signature));
            assertFalse(request.matchesPlayerSlot(signature + 1));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
        assertEquals(-1, new RTRequest(31, 42L, RTAction.PUT_PLAYER_SLOT, -1).playerSlot());
        assertEquals(-1, new RTRequest(31, 42L, RTAction.PUT_ALL, selection).playerSlot());
    }

    @Test
    void depositCapabilityRequiresAnOpenOrResumeAnnouncement() {
        byte[] supported = { RTUpdate.FEATURE_PUT_PLAYER_SLOT };
        assertFalse(new RTUpdate(1, 42L, RTUpdate.Kind.OPEN, RTStatus.NONE, new byte[0]).supportsPlayerSlotDeposit());
        assertTrue(new RTUpdate(1, 42L, RTUpdate.Kind.OPEN, RTStatus.NONE, supported).supportsPlayerSlotDeposit());
        assertTrue(new RTUpdate(1, 42L, RTUpdate.Kind.RESUME, RTStatus.NONE, supported).supportsPlayerSlotDeposit());
        assertFalse(new RTUpdate(1, 42L, RTUpdate.Kind.DELTA, RTStatus.NONE, supported).supportsPlayerSlotDeposit());
    }
}
