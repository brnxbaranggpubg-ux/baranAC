package com.baranac.checks;

/** Single-sample cobweb evidence gate with a short entry grace. */
final class NoWebEvidencePolicy {
    private NoWebEvidencePolicy() {}

    static boolean shouldFlag(boolean extremeCobwebTraversal,
                              boolean currentInsideCobweb,
                              boolean previousInsideCobweb,
                              boolean sweptAcrossCobweb,
                              int webTicks,
                              double observedHorizontalDistance,
                              double predictedHorizontalDistance,
                              double networkAllowance,
                              boolean impulseGrace) {
        if (extremeCobwebTraversal) return true;

        double impulseAllowance = impulseGrace
                ? Math.min(0.15D, Math.max(0.0D, predictedHorizontalDistance) * 0.50D)
                : 0.0D;

        if (currentInsideCobweb || previousInsideCobweb) {
            if (webTicks < 2) return false;
            double vanillaWebLimit = Math.max(0.0D, predictedHorizontalDistance) * 0.25D
                    + Math.max(0.0D, networkAllowance) + 0.02D + impulseAllowance;
            return observedHorizontalDistance > vanillaWebLimit;
        }

        if (!sweptAcrossCobweb) return false;
        double singlePacketCrossingLimit = Math.max(0.0D, predictedHorizontalDistance) * 0.75D
                + Math.max(0.0D, networkAllowance);
        return observedHorizontalDistance > singlePacketCrossingLimit;
    }
}
