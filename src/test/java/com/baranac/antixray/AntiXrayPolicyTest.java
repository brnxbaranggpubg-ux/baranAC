package com.baranac.antixray;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AntiXrayPolicyTest {
    @Test
    void unloadedNeighbourDoesNotExposeBoundaryOre() {
        assertTrue(AntiXrayPolicy.neighbourAllowsObfuscation(false, false, false));
    }

    @Test
    void opaqueAndMaskedNeighboursPermitObfuscation() {
        assertTrue(AntiXrayPolicy.neighbourAllowsObfuscation(true, true, false));
        assertTrue(AntiXrayPolicy.neighbourAllowsObfuscation(true, false, true));
    }

    @Test
    void loadedTransparentNonTargetNeighbourKeepsVisibleOreVisible() {
        assertFalse(AntiXrayPolicy.neighbourAllowsObfuscation(true, false, false));
    }
}
