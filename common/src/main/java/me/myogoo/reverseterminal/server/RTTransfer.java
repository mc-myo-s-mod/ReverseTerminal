package me.myogoo.reverseterminal.server;

import java.util.function.LongUnaryOperator;

/** Two-sided transfer of one AE key. Simulations are upper bounds, never receipts. */
final class RTTransfer {
    interface Operation {
        long apply(long amount, boolean simulate);
    }

    /** A reliable balance or a conservative upper bound on a write whose result is unknown. */
    interface Balance {
        long measure(boolean verify);
    }

    static final class Receipt implements Balance {
        private long charged;

        long forward(long amount, LongUnaryOperator insert) {
            // If the delegate throws, only the part it never received is safe to return.
            charged = amount;
            long confirmed = insert.applyAsLong(amount);
            if (confirmed < 0 || confirmed > amount) throw new IllegalStateException("Invalid ME insertion receipt");
            charged = confirmed;
            return confirmed;
        }

        @Override
        public long measure(boolean verify) {
            return verify ? charged : 0;
        }
    }

    private RTTransfer() {}

    static long move(long limit, Operation extract, Operation insert, LongUnaryOperator refund, Balance destination) {
        if (limit <= 0) return 0;
        long available = Math.min(limit, extract.apply(limit, true));
        if (available <= 0) return 0;
        long room = Math.min(available, insert.apply(available, true));
        if (room <= 0) return 0;
        long taken = extract.apply(room, false);
        if (taken <= 0) return 0;

        // A network can include the source inventory. Observe after reserving the item.
        long before;
        try {
            before = destination.measure(false);
        } catch (RuntimeException failure) {
            // The insert has not even been attempted yet.
            compensate(refund, taken, failure);
            throw failure;
        }

        long accepted;
        try {
            accepted = insert.apply(taken, false);
            if (accepted < 0 || accepted > taken) throw new IllegalStateException("Invalid insertion result");
        } catch (RuntimeException failure) {
            // A provider may throw after accepting part (or all) of the stack. Don't
            // duplicate that part by blindly returning everything we reserved.
            try {
                long after = destination.measure(true);
                if (before < 0 || after < before || after == Long.MAX_VALUE || after - before > taken) {
                    throw new IllegalStateException("Uncertain insertion: reserved " + taken
                            + ", observed destination " + before + " -> " + after);
                }
                compensate(refund, taken - (after - before), failure);
            } catch (RuntimeException uncertain) {
                if (uncertain != failure) failure.addSuppressed(uncertain);
            }
            throw failure;
        }
        restore(refund, taken - accepted);
        return accepted;
    }

    private static void compensate(LongUnaryOperator refund, long amount, RuntimeException failure) {
        try {
            restore(refund, amount);
        } catch (RuntimeException recovery) {
            if (recovery != failure) failure.addSuppressed(recovery);
        }
    }

    private static void restore(LongUnaryOperator refund, long amount) {
        if (amount <= 0) return;
        long restored = refund.applyAsLong(amount);
        if (restored != amount) {
            throw new IllegalStateException("Transfer returned " + restored + " of " + amount + " unaccepted units");
        }
    }
}
