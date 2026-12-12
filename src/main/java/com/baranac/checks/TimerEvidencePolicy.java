package com.baranac.checks;

import java.util.ArrayList;
import java.util.List;

/** Conservative sustained movement-packet-rate evidence; short bursts are ignored. */
final class TimerEvidencePolicy {
    private static final int MIN_PACKETS = 36;
    private static final double MAX_MEAN_INTERVAL_MILLIS = 43.5D;
    private static final double MAX_INTERVAL_CV = 0.30D;

    private TimerEvidencePolicy() {}

    static Result evaluate(long[] timestampsNanos) {
        if (timestampsNanos == null || timestampsNanos.length < MIN_PACKETS) {
            return Result.NOT_SUSPICIOUS;
        }

        List<Double> intervals = new ArrayList<>(timestampsNanos.length - 1);
        for (int i = 1; i < timestampsNanos.length; i++) {
            long delta = timestampsNanos[i] - timestampsNanos[i - 1];
            if (delta <= 0L) return Result.NOT_SUSPICIOUS;
            intervals.add(delta / 1_000_000.0D);
        }

        double sum = 0.0D;
        for (double interval : intervals) sum += interval;
        double mean = sum / intervals.size();
        double squares = 0.0D;
        for (double interval : intervals) {
            double difference = interval - mean;
            squares += difference * difference;
        }
        double deviation = Math.sqrt(squares / intervals.size());
        double cv = mean <= 0.0D ? Double.MAX_VALUE : deviation / mean;
        double spanMillis = (timestampsNanos[timestampsNanos.length - 1]
                - timestampsNanos[0]) / 1_000_000.0D;

        boolean sustainedFastRate = spanMillis >= 1_350.0D
                && mean <= MAX_MEAN_INTERVAL_MILLIS
                && cv <= MAX_INTERVAL_CV;
        return new Result(sustainedFastRate, timestampsNanos.length, mean, cv, spanMillis);
    }

    record Result(boolean suspicious, int packets, double meanIntervalMillis,
                  double coefficientOfVariation, double spanMillis) {
        private static final Result NOT_SUSPICIOUS =
                new Result(false, 0, 0.0D, 1.0D, 0.0D);
    }
}
