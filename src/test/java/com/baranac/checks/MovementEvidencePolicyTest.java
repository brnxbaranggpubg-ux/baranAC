package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementEvidencePolicyTest {
    @Test
    void speedRequiresSustainedContextAndRejectsImpulseAndCollisionSamples() {
        assertTrue(MovementEvidencePolicy.speedOutlier(
                0.72D, 0.31D, 0.40D, true, false, false, false));
        assertFalse(MovementEvidencePolicy.speedOutlier(
                0.72D, 0.31D, 0.40D, false, false, false, false));
        assertFalse(MovementEvidencePolicy.speedOutlier(
                0.72D, 0.31D, 0.40D, true, true, false, false));
        assertFalse(MovementEvidencePolicy.speedOutlier(
                0.72D, 0.31D, 0.40D, true, false, true, false));
    }

    @Test
    void spiderRequiresUnsupportedRiseWhileTouchingAWall() {
        assertTrue(MovementEvidencePolicy.unsupportedWallAscent(true, false, 0.20D, 0.09D));
        assertFalse(MovementEvidencePolicy.unsupportedWallAscent(false, false, 0.20D, 0.09D));
        assertFalse(MovementEvidencePolicy.unsupportedWallAscent(true, true, 0.20D, 0.09D));
        assertFalse(MovementEvidencePolicy.unsupportedWallAscent(true, false, -0.10D, 0.09D));
    }

    @Test
    void noWebRequiresMovementAfterCobwebEntryGrace() {
        assertFalse(MovementEvidencePolicy.noWebMovement(false, 8, 0.30D, 0.20D, false));
        assertFalse(MovementEvidencePolicy.noWebMovement(true, 2, 0.30D, 0.20D, false));
        assertFalse(MovementEvidencePolicy.noWebMovement(true, 4, 0.30D, 0.20D, true));
        assertTrue(MovementEvidencePolicy.noWebMovement(true, 3, 0.22D, 0.01D, false));
        assertTrue(MovementEvidencePolicy.noWebMovement(true, 3, 0.02D, 0.14D, false));
    }
}
