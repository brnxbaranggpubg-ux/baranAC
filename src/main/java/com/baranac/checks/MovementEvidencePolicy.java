package com.baranac.checks;

/**
 * Small, deterministic gates for server-authoritative movement evidence.
 * These rules are intentionally fed accepted server positions, not client module
 * state or client-provided labels.
 */
public final class MovementEvidencePolicy {
    private MovementEvidencePolicy() {}

    static boolean speedOutlier(double observed, double predictedResidual, double absoluteEnvelope,
                                boolean enoughContext, boolean possibleImpulse,
                                boolean horizontalCollision, boolean specialSurface) {
        double residualLimit = specialSurface ? 0.12D : 0.065D;
        return enoughContext
                && !possibleImpulse
                && !horizontalCollision
                && observed > 0.34D
                && observed > absoluteEnvelope
                && predictedResidual > residualLimit;
    }

    static boolean unsupportedWallAscent(boolean wallContact, boolean climbing,
                                         double verticalDelta, double gravityResidual) {
        return wallContact
                && !climbing
                && verticalDelta >= 0.08D
                && verticalDelta <= 0.75D
                && gravityResidual >= 0.045D;
    }

    static boolean noWebMovement(boolean insideCobweb, int consecutiveWebTicks,
                                 double horizontalDelta, double verticalDelta,
                                 boolean possibleImpulse) {
        if (!insideCobweb || consecutiveWebTicks < 3 || possibleImpulse) return false;
        return horizontalDelta > 0.16D || Math.abs(verticalDelta) > 0.10D;
    }
}
