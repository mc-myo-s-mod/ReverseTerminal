package me.myogoo.reverseterminal.server;

import java.util.function.LongUnaryOperator;

/** Two-sided transfer of one AE key. Simulations are upper bounds, never receipts. */
final class RTTransfer {
    interface Operation {
        long apply(long amount, boolean simulate);
    }

    private RTTransfer() {}

    static long move(long limit, Operation extract, Operation insert, LongUnaryOperator refund) {
        if (limit <= 0) return 0;
        long available = Math.min(limit, extract.apply(limit, true));
        if (available <= 0) return 0;
        long room = Math.min(available, insert.apply(available, true));
        if (room <= 0) return 0;
        long taken = extract.apply(room, false);
        if (taken <= 0) return 0;
        long accepted = insert.apply(taken, false);
        if (accepted < 0 || accepted > taken) throw new IllegalStateException("Invalid container transfer result");
        long remainder = taken - accepted;
        if (remainder > 0 && refund.applyAsLong(remainder) != remainder) {
            throw new IllegalStateException("Container changed after simulation and refused to restore its contents");
        }
        return accepted;
    }
}
