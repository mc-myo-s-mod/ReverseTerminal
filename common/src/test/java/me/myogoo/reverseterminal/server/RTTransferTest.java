package me.myogoo.reverseterminal.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

final class RTTransferTest {
    @Test
    void nonPositiveLimitDoesNotTouchEitherSide() {
        assertEquals(0, RTTransfer.move(0, RTTransferTest::unexpected, RTTransferTest::unexpected,
                RTTransferTest::unexpectedRefund));
        assertEquals(0, RTTransfer.move(-1, RTTransferTest::unexpected, RTTransferTest::unexpected,
                RTTransferTest::unexpectedRefund));
    }

    @Test
    void emptySourceDoesNotInspectDestination() {
        assertEquals(0, RTTransfer.move(1000, (amount, simulate) -> {
            assertTrue(simulate);
            return 0;
        }, RTTransferTest::unexpected, RTTransferTest::unexpectedRefund));
    }

    @Test
    void fullDestinationPreventsSourceMutation() {
        assertEquals(0, RTTransfer.move(1000, (amount, simulate) -> {
            assertTrue(simulate);
            return 300;
        }, (amount, simulate) -> {
            assertTrue(simulate);
            assertEquals(300, amount);
            return 0;
        }, RTTransferTest::unexpectedRefund));
    }

    @Test
    void destinationRoomAndLimitBoundTheCommittedTransfer() {
        var source = new Store(1700, 2000);
        var destination = new Store(750, 1600);

        long moved = RTTransfer.move(1000, (amount, simulate) -> {
            assertEquals(simulate ? 1000 : 850, amount);
            return source.extract(amount, simulate);
        }, (amount, simulate) -> {
            assertEquals(simulate ? 1000 : 850, amount);
            return destination.insert(amount, simulate);
        }, RTTransferTest::unexpectedRefund);

        assertEquals(850, moved);
        assertEquals(850, source.contents);
        assertEquals(1600, destination.contents);
    }

    @Test
    void smallerExtractionOnlyOffersTheReceivedAmountToDestination() {
        var destination = new Store(0, 1000);
        long moved = RTTransfer.move(1000, (amount, simulate) -> simulate ? amount : 345,
                (amount, simulate) -> {
                    assertEquals(simulate ? 1000 : 345, amount);
                    return destination.insert(amount, simulate);
                }, RTTransferTest::unexpectedRefund);

        assertEquals(345, moved);
        assertEquals(345, destination.contents);
    }

    @Test
    void sourceThatEmptiesBeforeCommitDoesNotMutateDestination() {
        long moved = RTTransfer.move(1000, (amount, simulate) -> simulate ? amount : 0,
                (amount, simulate) -> {
                    assertTrue(simulate);
                    return amount;
                }, RTTransferTest::unexpectedRefund);

        assertEquals(0, moved);
    }

    @Test
    void destinationThatShrinksBeforeCommitRefundsTheUnacceptedAmount() {
        var source = new Store(1000, 1000);
        var destination = new Store(0, 250);

        long moved = RTTransfer.move(1000, source::extract,
                (amount, simulate) -> simulate ? amount : destination.insert(amount, false),
                amount -> {
                    assertEquals(750, amount);
                    return source.insert(amount, false);
                });

        assertEquals(250, moved);
        assertEquals(750, source.contents);
        assertEquals(250, destination.contents);
        assertEquals(1000, source.contents + destination.contents);
    }

    @Test
    void incompleteRefundSurfacesFailure() {
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(1000, (amount, simulate) -> amount,
                (amount, simulate) -> simulate ? amount : 500, amount -> {
                    assertEquals(500, amount);
                    return 250;
                }));
    }

    @Test
    void destinationCannotClaimMoreThanTheExtractedAmount() {
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(1000, (amount, simulate) -> amount,
                (amount, simulate) -> simulate ? amount : amount + 1, RTTransferTest::unexpectedRefund));
    }

    private static long unexpected(long amount, boolean simulate) {
        return fail("Unexpected transfer of " + amount + " (simulate=" + simulate + ")");
    }

    private static long unexpectedRefund(long amount) {
        return fail("Unexpected refund of " + amount);
    }

    private static final class Store {
        private long contents;
        private final long capacity;

        private Store(long contents, long capacity) {
            this.contents = contents;
            this.capacity = capacity;
        }

        private long extract(long amount, boolean simulate) {
            long moved = Math.min(amount, contents);
            if (!simulate) {
                contents -= moved;
            }
            return moved;
        }

        private long insert(long amount, boolean simulate) {
            assertTrue(amount >= 0);
            long moved = Math.min(amount, capacity - contents);
            if (!simulate) {
                contents += moved;
            }
            return moved;
        }
    }
}
