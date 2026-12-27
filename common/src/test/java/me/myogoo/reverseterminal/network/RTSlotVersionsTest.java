package me.myogoo.reverseterminal.network;

import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;

import me.myogoo.reverseterminal.RTAction;

import static org.junit.jupiter.api.Assertions.*;

class RTSlotVersionsTest {
    private final RTSlotVersions server = new RTSlotVersions();
    private final RTSlotVersions client = new RTSlotVersions();

    @Test
    void invalidatesOnlyTheChangedPlayerSlotsEvenWhenTheItemTypeAndCountStayTheSame() {
        client.accept(server.advance(RTSlotVersions.ALL));
        var old = new RTRequest(3, 42L, 3, RTAction.PUT_PLAYER_SLOT, RTRequest.playerSlotSelection(53, client.get(35)));
        assertTrue(old.matchesPlayerSlot(server.get(35)));
        var change = server.advance((1L << 35) | 1L);
        assertEquals(12, change.length);
        assertFalse(old.matchesPlayerSlot(server.get(35)));
        assertEquals(client.get(34), server.get(34));
        client.accept(change);
        assertEquals(server.get(35), client.get(35));
        assertEquals(server.get(0), client.get(0));
        assertNotEquals(client.get(34), client.get(35));
    }

    @Test
    void newMenuRequiresAnInitialSnapshotAndGridChangeRefreshesEverySlot() {
        var initial = server.advance(RTSlotVersions.ALL);
        client.accept(initial);
        client.clear();
        client.accept(server.advance(1L));
        assertEquals(0, client.get(0));
        assertEquals(0, client.get(35));
        client.accept(server.advance(RTSlotVersions.ALL));
        for (int i = 0; i < 36; i++) assertEquals(server.get(i), client.get(i));
        assertEquals(0, client.get(-1));
        assertEquals(0, client.get(36));
    }

    @Test
    void malformedOrOutOfOrderDeltasCannotAuthorizeAnOldClick() {
        client.accept(server.advance(RTSlotVersions.ALL));
        var delta = server.advance(1L);
        client.accept(delta);
        client.accept(server.advance(1L));
        client.accept(delta);
        client.accept(new byte[11]);
        client.accept(ByteBuffer.allocate(12).putInt(0).putLong(RTSlotVersions.ALL).array());
        client.accept(ByteBuffer.allocate(12).putInt(4).putLong(-1L).array());
        assertEquals(server.get(0), client.get(0));
        assertEquals(server.get(35), client.get(35));
        assertThrows(IllegalArgumentException.class, () -> server.advance(1L << 36));
    }
}
