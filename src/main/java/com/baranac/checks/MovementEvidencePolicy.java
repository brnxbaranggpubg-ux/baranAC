package com.baranac.checks;

/** Deterministic gates for server-authoritative movement evidence. */
final class MovementEvidencePolicy {
    private MovementEvidencePolicy() {}

    static boolean speedOutlier(double observed, double absoluteEnvelope,
                                boolean enoughContext, boolean possibleImpulse,
                                boolean horizontalCollision) {
        // Sustained excess over the vanilla envelope must be sufficient on its
        // own; a constant-speed bypass otherwise makes carry residual negative.
        double requiredExcess = Math.max(0.52D, absoluteEnvelope + 0.12D);
        return enoughContext && !possibleImpulse && !horizontalCollision
                && observed > requiredExcess;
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
