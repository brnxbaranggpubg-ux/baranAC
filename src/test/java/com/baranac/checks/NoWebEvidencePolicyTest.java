package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NoWebEvidencePolicyTest {
    @Test
    void firstEntrySampleIsGracefulButSecondInWebSampleIsChecked() {
        assertFalse(NoWebEvidencePolicy.shouldFlag(
                false, true, false, true, 1, 0.80D, 0.30D, 0.02D, false));
        assertTrue(NoWebEvidencePolicy.shouldFlag(
                false, true, true, true, 2, 0.80D, 0.30D, 0.02D, false));
    }

    @Test
    void veryLargeAcceptedMoveAcrossCobwebIsNeverRebasedAsSafe() {
        assertTrue(NoWebEvidencePolicy.shouldFlag(
                true, false, false, true, 1, 5.20D, 0.30D, 0.03D, false));
    }

    @Test
    void singlePacketTransitThroughWebUsesSweptPathEvidence() {
        assertTrue(NoWebEvidencePolicy.shouldFlag(
                false, false, false, true, 1, 0.60D, 0.30D, 0.02D, false));
        assertFalse(NoWebEvidencePolicy.shouldFlag(
                false, false, false, true, 1, 0.20D, 0.30D, 0.02D, false));
    }

    @Test
    void impulseGraceAddsOnlyABoundedAllowance() {
        assertTrue(NoWebEvidencePolicy.shouldFlag(
                false, true, true, true, 2, 0.90D, 0.30D, 0.02D, true));
    }

    @Test
    void networkAllowanceIsIncludedWithoutDisablingTheCheck() {
        assertFalse(NoWebEvidencePolicy.shouldFlag(
                false, true, true, true, 2, 0.12D, 0.30D, 0.05D, false));
        assertTrue(NoWebEvidencePolicy.shouldFlag(
                false, true, true, true, 2, 0.25D, 0.30D, 0.05D, false));
    }
}
