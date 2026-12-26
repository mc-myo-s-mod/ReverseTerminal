package me.myogoo.reverseterminal.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import me.myogoo.reverseterminal.network.RTUpdate;

final class RTGridSelectionTest {
    private static final int CARD = RTUpdate.FIRST_WIRELESS;
    private final Object[] selected = new Object[CARD + 2];
    private final Object first = new Object();
    private final Object second = new Object();

    @Test
    void attachedPartWinsAndOtherGridsRemainAvailable() {
        assertTrue(RTGridSelection.accepts(first, null, selected, 1));
        selected[1] = first;
        assertFalse(RTGridSelection.accepts(first, null, selected, 5));
        assertFalse(RTGridSelection.accepts(first, null, selected, CARD));
        assertTrue(RTGridSelection.accepts(second, null, selected, CARD + 1));
        selected[1] = null;
        assertTrue(RTGridSelection.accepts(first, null, selected, CARD));
    }

    @Test
    void storageMenuSuppressesItsOwnWirelessGridOnly() {
        assertFalse(RTGridSelection.accepts(first, first, selected, CARD));
        assertTrue(RTGridSelection.accepts(first, first, selected, 3));
        assertTrue(RTGridSelection.accepts(second, first, selected, CARD));
        assertFalse(RTGridSelection.accepts(null, first, selected, CARD));
    }

    @Test
    void twoCardsOnOneGridCannotSubscribeTwice() {
        selected[CARD] = first;
        assertFalse(RTGridSelection.accepts(first, null, selected, CARD + 1));
        assertTrue(RTGridSelection.accepts(second, null, selected, CARD + 1));
    }

    @Test
    void gridIdentityDoesNotDependOnNameOrEquality() {
        String equalA = new String("same");
        String equalB = new String("same");
        selected[0] = equalA;
        assertTrue(RTGridSelection.accepts(equalB, equalA, selected, CARD));
    }
}
