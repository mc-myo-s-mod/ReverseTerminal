package me.myogoo.reverseterminal.server;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** A server tick's admission policy for new storage reads, shared by all open menus. */
record RTLoadBudget(long tick, int delayTicks, BooleanSupplier hasTime) {
    private static final int MIN_TICKS = 3;
    private static final int DEFAULT_TICKS = 6;
    private static final int MAX_TICKS = 10;
    private static final long MAX_WAIT_NANOS = TimeUnit.MILLISECONDS.toNanos(750);

    static RTLoadBudget forTick(long tick, float smoothedMs, float targetMs, BooleanSupplier hasTime) {
        int delay = DEFAULT_TICKS;
        if (Float.isFinite(smoothedMs) && smoothedMs > 0 && Float.isFinite(targetMs) && targetMs > 0) {
            // At 20 TPS, 15/30/50 ms of work gives a target of 3/6/10 ticks.
            delay = Math.max(MIN_TICKS, Math.min(MAX_TICKS, Math.round(MAX_TICKS * smoothedMs / targetMs)));
        }
        return new RTLoadBudget(tick, delay, hasTime);
    }

    boolean allowsStart(long requestedTick, long elapsedNanos) {
        long waited = tick - requestedTick;
        // Low TPS can stretch ten ticks well beyond the normal half second. Check both
        // deadlines before asking the loader whether this tick still has spare time.
        if (waited >= MAX_TICKS || elapsedNanos >= MAX_WAIT_NANOS) return true;
        return waited >= delayTicks && hasTime.getAsBoolean();
    }
}
