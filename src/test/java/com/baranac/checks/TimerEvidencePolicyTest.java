package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimerEvidencePolicyTest {
    @Test
    void ordinaryTwentyTickPerSecondTrafficIsNotSuspicious() {
        long[] times = new long[31];
        for (int i = 0; i < times.length; i++) times[i] = i * 50_000_000L;
        assertFalse(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void sustainedTwentyFourPacketsPerSecondIsFlagged() {
        long[] times = new long[37];
        for (int i = 0; i < times.length; i++) times[i] = i * 41_500_000L;
        assertTrue(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void shortPacketBurstIsNotEnough() {
        long[] times = new long[36];
        for (int i = 0; i < times.length; i++) times[i] = i * 10_000_000L;
        assertFalse(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void jitteredBurstsAreNotTreatedAsSteadyTimer() {
        long[] times = new long[37];
        long elapsed = 0L;
        for (int i = 0; i < times.length; i++) {
            times[i] = elapsed;
            elapsed += i % 2 == 0 ? 20_000_000L : 60_000_000L;
        }
        assertFalse(TimerEvidencePolicy.evaluate(times).suspicious());
    }
}
