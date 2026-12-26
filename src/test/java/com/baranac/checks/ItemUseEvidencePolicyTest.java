package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemUseEvidencePolicyTest {
    @Test
    void countsEventsAtInclusiveWindowBoundary() {
        long[] times = {700L, 800L, 900L, 1_000L};
        assertEquals(3, ItemUseEvidencePolicy.countWithinWindow(times, 1_000L, 200L));
    }

    @Test
    void ignoresEventsOlderThanWindowAndEventsFromTheFuture() {
        long[] times = {100L, 700L, 900L, 1_001L};
        assertEquals(2, ItemUseEvidencePolicy.countWithinWindow(times, 1_000L, 300L));
    }

    @Test
    void requiresTheConfiguredThreshold() {
        long[] times = {900L, 950L, 1_000L};
        assertTrue(ItemUseEvidencePolicy.shouldSignal(times, 1_000L, 200L, 3));
        assertFalse(ItemUseEvidencePolicy.shouldSignal(times, 1_000L, 200L, 4));
    }

    @Test
    void rejectsInvalidWindowsAndNullInput() {
        assertEquals(0, ItemUseEvidencePolicy.countWithinWindow(null, 1_000L, 100L));
        assertEquals(0, ItemUseEvidencePolicy.countWithinWindow(new long[]{1_000L}, 1_000L, 0L));
        assertFalse(ItemUseEvidencePolicy.shouldSignal(new long[]{1_000L}, 1_000L, 0L, 1));
    }
}
