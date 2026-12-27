package com.baranac.checks;

/** Deterministic gates for server-authoritative movement evidence. */
final class MovementEvidencePolicy {
    private MovementEvidencePolicy() {}

    /**
     * A legitimate jump take-off has a one-tick vanilla horizontal impulse.
     * Ignore that sample only; normal airborne samples remain eligible.
     */
    static boolean shouldEvaluateSpeed(boolean eligible, boolean jumpImpulseSample,
                                       double observed, double predictedLimit) {
        return eligible && !jumpImpulseSample && observed > predictedLimit;
    }

    static boolean speedOutlier(double observed, double absoluteEnvelope,
                                boolean enoughContext) {
        // Sustained excess over the vanilla envelope must be sufficient on its
        // own; direction changes and wall contact must not suppress the check.
        double requiredExcess = Math.max(0.52D, absoluteEnvelope + 0.12D);
        return enoughContext && observed > requiredExcess;
    }

    static boolean unsupportedWallAscent(boolean wallContact, boolean climbing,
                                         double verticalDelta, double gravityResidual) {
        return wallContact && !climbing && verticalDelta >= 0.08D
                && verticalDelta <= 0.75D && gravityResidual >= 0.045D;
    }

    static boolean noWebMovement(boolean insideCobweb, int consecutiveWebTicks,
                                 double horizontalDelta, double verticalDelta,
                                 boolean possibleImpulse) {
        if (!insideCobweb || consecutiveWebTicks < 3 || possibleImpulse) return false;
        return horizontalDelta > 0.16D || Math.abs(verticalDelta) > 0.10D;
    }
}
