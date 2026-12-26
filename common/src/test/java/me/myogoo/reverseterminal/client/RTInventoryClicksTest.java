package me.myogoo.reverseterminal.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RTInventoryClicksTest {
    @Test
    void dragMaskClaimsEachPlayerSlotAtMostOnceAndRejectsOutOfRange() {
        long mask = 0L;
        for (int slot = 0; slot < 36; slot++) {
            long next = RTInventoryClicks.claimSlot(mask, slot);
            assertNotEquals(0L, next);
            assertEquals(0L, RTInventoryClicks.claimSlot(next, slot));
            mask = next;
        }
        assertEquals(0L, RTInventoryClicks.claimSlot(mask, -1));
        assertEquals(0L, RTInventoryClicks.claimSlot(mask, 64));
    }
}
