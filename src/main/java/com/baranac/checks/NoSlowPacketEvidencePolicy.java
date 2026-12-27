package com.baranac.checks;

/** Conservative evidence gate for packet-based item-use release/restart NoSlow modes. */
final class NoSlowPacketEvidencePolicy {
    private NoSlowPacketEvidencePolicy() {}

    static boolean shouldSignal(int completedUseCycles, int movingSamples,
                                double averageAcceptedHorizontalDelta) {
        return completedUseCycles >= 4
                && movingSamples >= 5
                && averageAcceptedHorizontalDelta > 0.12D;
    }
}
