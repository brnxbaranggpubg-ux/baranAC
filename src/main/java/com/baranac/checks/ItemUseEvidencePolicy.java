package com.baranac.checks;

/** Pure rolling-window policy for accepted item-use telemetry. */
public final class ItemUseEvidencePolicy {
    private ItemUseEvidencePolicy() {}

    public static int countWithinWindow(long[] timestamps, long nowNanos, long windowNanos) {
        if (timestamps == null || windowNanos <= 0L) return 0;
        int count = 0;
        for (long timestamp : timestamps) {
            long age = nowNanos - timestamp;
            if (age >= 0L && age <= windowNanos) count++;
        }
        return count;
    }

    public static boolean shouldSignal(long[] timestamps, long nowNanos,
                                       long windowNanos, int threshold) {
        return threshold > 0
                && countWithinWindow(timestamps, nowNanos, windowNanos) >= threshold;
    }
}
