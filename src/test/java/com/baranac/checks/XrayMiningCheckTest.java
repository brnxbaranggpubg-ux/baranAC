package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XrayMiningCheckTest {
    @Test
    void requiresTheMinimumMiningWindow() {
        assertFalse(XrayMiningCheck.isOreMiningPattern(47, 20));
        assertFalse(XrayMiningCheck.isOreMiningPattern(48, 9));
    }

    @Test
    void acceptsOnlyHighOreShareWindows() {
        assertTrue(XrayMiningCheck.isOreMiningPattern(48, 10));
        assertTrue(XrayMiningCheck.isOreMiningPattern(100, 20));
        assertFalse(XrayMiningCheck.isOreMiningPattern(100, 19));
    }

    @Test
    void rejectsImpossibleOreCounts() {
        assertFalse(XrayMiningCheck.isOreMiningPattern(48, 49));
        assertFalse(XrayMiningCheck.isOreMiningPattern(0, 0));
        assertFalse(XrayMiningCheck.isOreMiningPattern(-1, -1));
    }
}
