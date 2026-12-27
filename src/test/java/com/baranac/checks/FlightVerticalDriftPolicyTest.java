package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlightVerticalDriftPolicyTest {
    @Test
    void lowPositiveHoverDriftBetweenOldHoverAndAscentBandsIsDetected() {
        assertTrue(VerticalMovementPolicy.hover(6, 0.05D, 0.05D));
        assertTrue(VerticalMovementPolicy.ascent(6, 0.05D, 0.05D));
    }

    @Test
    void normalJumpArcFollowingGravityIsNotMisclassifiedAsFlight() {
        assertFalse(VerticalMovementPolicy.ascent(6, 0.05D, 0.12D));
        assertFalse(VerticalMovementPolicy.hover(6, 0.05D, 0.12D));
    }

    @Test
    void shortAirborneWindowsDoNotFlag() {
        assertFalse(VerticalMovementPolicy.hover(4, 0.05D, 0.05D));
        assertFalse(VerticalMovementPolicy.ascent(4, 0.05D, 0.05D));
    }
}
