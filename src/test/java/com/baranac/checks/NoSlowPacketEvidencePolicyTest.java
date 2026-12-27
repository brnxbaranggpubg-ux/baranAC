package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NoSlowPacketEvidencePolicyTest {
    @Test
    void isolatedUseOrShieldTapsDoNotSignal() {
        assertFalse(NoSlowPacketEvidencePolicy.shouldSignal(1, 10, 0.30D));
        assertFalse(NoSlowPacketEvidencePolicy.shouldSignal(3, 10, 0.30D));
        assertFalse(NoSlowPacketEvidencePolicy.shouldSignal(4, 4, 0.30D));
    }

    @Test
    void repeatedReleaseRestartCyclesNeedSustainedMovement() {
        assertTrue(NoSlowPacketEvidencePolicy.shouldSignal(4, 5, 0.13D));
        assertFalse(NoSlowPacketEvidencePolicy.shouldSignal(4, 5, 0.12D));
    }
}
