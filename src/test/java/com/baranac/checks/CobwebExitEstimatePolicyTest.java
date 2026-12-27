package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CobwebExitEstimatePolicyTest {
    @Test
    void exitEstimateUsesRemainingDistanceAndServerVelocity() {
        assertEquals(3, NoWebEvidencePolicy.estimateExitTicks(0.60D, 0.20D));
        assertEquals(60, NoWebEvidencePolicy.estimateExitTicks(0.60D, 0.01D));
    }

    @Test
    void stationaryPlayerGetsBoundedLongEstimate() {
        assertEquals(1200, NoWebEvidencePolicy.estimateExitTicks(2.0D, 0.0D));
    }

    @Test
    void invalidDistanceAndVelocityAreHandledConservatively() {
        assertEquals(1, NoWebEvidencePolicy.estimateExitTicks(-1.0D, 0.20D));
        assertEquals(1200, NoWebEvidencePolicy.estimateExitTicks(Double.POSITIVE_INFINITY, 0.20D));
    }
}
