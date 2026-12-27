package me.myogoo.reverseterminal.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

final class RTTransferTest {
    private static long move(long limit, RTTransfer.Operation extract, RTTransfer.Operation insert,
            java.util.function.LongUnaryOperator refund) {
        // These callbacks do not provide a balance. An impossible receipt cannot
        // be treated as proof of zero accepted units.
        return RTTransfer.move(limit, extract, insert, refund, verify -> -1);
    }

    @Test
    void destinationThrowsBeforeOrAfterMutation() {
        for (int committed : new int[]{0, 5, 17}) {
            var source = new Store(17, 17);
            var destination = new Store(43, 100);
            var failure = new IllegalStateException("synthetic provider failure");
            var thrown = assertThrows(IllegalStateException.class, () ->
                    RTTransfer.move(17, source::extract, (amount, simulate) -> {
                        if (simulate) return amount;
                        destination.insert(committed, false);
                        throw failure;
                    }, amount -> source.insert(amount, false), verify -> destination.contents));
            assertEquals(failure, thrown);
            assertEquals(17 - committed, source.contents);
            assertEquals(43 + committed, destination.contents);
            assertEquals(60, source.contents + destination.contents);
        }
    }

    @Test
    void inconclusiveReadbackNeverCreatesASecondCopy() {
        var failure = assertThrows(IllegalStateException.class, () ->
                RTTransfer.move(17, (n, sim) -> n, (n, sim) -> {
                    if (sim) return n;
                    throw new IllegalStateException("unknown result");
                }, RTTransferTest::unexpectedRefund, verify -> verify ? -1 : 0));
        assertEquals(1, failure.getSuppressed().length);
    }

    @Test
    void failedInitialBalanceProbeReturnsTheWholeReservation() {
        var source = new Store(17, 17);
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(17, source::extract, (n, sim) -> {
            assertTrue(sim);
            return n;
        }, n -> source.insert(n, false), verify -> { throw new IllegalStateException("probe failed"); }));
        assertEquals(17, source.contents);
    }

    @Test
    void failsBeforeNetworkWriteAndRestoresEntireReservation() {
        var source = new Store(17, 17);
        var receipt = new RTTransfer.Receipt();
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(17, source::extract, (n, sim) -> {
            if (sim) return n;
            throw new IllegalStateException("Power provider failed before writing");
        }, n -> source.insert(n, false), receipt));
        assertEquals(17, source.contents);
    }

    @Test
    void confirmedPartialWriteSurvivesFailureAfterTheReceipt() {
        var source = new Store(17, 17);
        var receipt = new RTTransfer.Receipt();
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(17, source::extract, (n, sim) -> {
            if (sim) return n;
            receipt.forward(n, offered -> 5);
            throw new IllegalStateException("Statistics failed after writing");
        }, n -> source.insert(n, false), receipt));
        assertEquals(12, source.contents);
    }

    @Test
    void hiddenProviderCanCommitAndThrowWithoutDuplicatingTheStack() {
        var source = new Store(17, 17);
        var hidden = new Store(0, 17);
        var receipt = new RTTransfer.Receipt();
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(17, source::extract,
                (n, sim) -> sim ? n : receipt.forward(12, amount -> {
                    hidden.insert(amount, false);
                    throw new IllegalStateException("Write-only storage did not acknowledge");
                }), n -> source.insert(n, false), receipt));
        assertEquals(12, hidden.contents);
        assertEquals(5, source.contents);
    }

    @Test
    void unusedContainerIsReservedDuringReturnAndRestoredOnlyOnRejection() {
        for (int accepted : new int[]{0, 1}) {
            var cursor = new Store(1, 1);
            var receipt = new RTTransfer.Receipt();
            long moved = RTTransfer.move(1, cursor::extract, (n, sim) -> {
                if (sim) return n;
                assertEquals(0, cursor.contents);
                return receipt.forward(n, offered -> accepted);
            }, n -> cursor.insert(n, false), receipt);
            assertEquals(accepted, moved);
            assertEquals(1 - accepted, cursor.contents);
        }
    }

    @Test
    void unusedContainerDoesNotStayOnCursorAfterAnUnacknowledgedReturn() {
        var cursor = new Store(1, 1);
        var storage = new Store(2, 3);
        var receipt = new RTTransfer.Receipt();
        assertThrows(IllegalStateException.class, () -> RTTransfer.move(1, cursor::extract,
                (n, sim) -> sim ? n : receipt.forward(n, offered -> {
                    assertEquals(0, cursor.contents);
                    storage.insert(offered, false);
                    throw new IllegalStateException("Missing return receipt");
                }), n -> cursor.insert(n, false), receipt));
        assertEquals(3, storage.contents);
        assertEquals(0, cursor.contents);
    }

    @Test
    void nonPositiveLimitDoesNotTouchEitherSide() {
        assertEquals(0, move(0, RTTransferTest::unexpected, RTTransferTest::unexpected,
                RTTransferTest::unexpectedRefund));
        assertEquals(0, move(-1, RTTransferTest::unexpected, RTTransferTest::unexpected,
                RTTransferTest::unexpectedRefund));
    }

    @Test
    void emptySourceDoesNotInspectDestination() {
        assertEquals(0, move(1000, (amount, simulate) -> {
            assertTrue(simulate);
            return 0;
        }, RTTransferTest::unexpected, RTTransferTest::unexpectedRefund));
    }

    @Test
    void fullDestinationPreventsSourceMutation() {
        assertEquals(0, move(1000, (amount, simulate) -> {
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

        long moved = move(1000, (amount, simulate) -> {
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
        long moved = move(1000, (amount, simulate) -> simulate ? amount : 345,
                (amount, simulate) -> {
                    assertEquals(simulate ? 1000 : 345, amount);
                    return destination.insert(amount, simulate);
                }, RTTransferTest::unexpectedRefund);

        assertEquals(345, moved);
        assertEquals(345, destination.contents);
    }

    @Test
    void sourceThatEmptiesBeforeCommitDoesNotMutateDestination() {
        long moved = move(1000, (amount, simulate) -> simulate ? amount : 0,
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

        long moved = move(1000, source::extract,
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
        assertThrows(IllegalStateException.class, () -> move(1000, (amount, simulate) -> amount,
                (amount, simulate) -> simulate ? amount : 500, amount -> {
                    assertEquals(500, amount);
                    return 250;
                }));
    }

    @Test
    void destinationCannotClaimMoreThanTheExtractedAmount() {
        assertThrows(IllegalStateException.class, () -> move(1000, (amount, simulate) -> amount,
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
