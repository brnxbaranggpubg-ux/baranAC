from pathlib import Path

def replace_once(path: str, old: str, new: str) -> None:
    file = Path(path)
    source = file.read_text(encoding="utf-8")
    if new in source:
        print(f"Alpha.51 already applied to {path}")
        return
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one Alpha.51 anchor in {path}, found {count}: {old[:120]!r}")
    file.write_text(source.replace(old, new, 1), encoding="utf-8")
    print(f"Applied Alpha.51 update: {path}")

engine_path = "src/main/java/com/baranac/checks/MovementPredictionEngine.java"

# Identify take-off before transition grace is assigned. Only the exact
# server-observed jump impulse sample is exempt; later airborne samples remain
# eligible for the rolling movement window.
replace_once(
    engine_path,
    """            boolean wasOnGround = state.lastOnGround;
            boolean groundedForModel = onGround || wasOnGround;""",
    """            boolean wasOnGround = state.lastOnGround;
            boolean groundedForModel = onGround || wasOnGround;"""
)
replace_once(
    engine_path,
    """            PlayerInput currentInput = state.input;

            BlockPos supportPos = BlockPos.ofFloored(""",
    """            PlayerInput currentInput = state.input;
            boolean jumpImpulseSample = wasOnGround && !onGround
                    && currentInput != null && currentInput.jump()
                    && verticalDelta > 0.10D;

            BlockPos supportPos = BlockPos.ofFloored("""
)
replace_once(
    engine_path,
    """            if (movementAttributeChanged) {
                // Attribute changes affect newly applied ground acceleration, not
                // the horizontal velocity already carried by the player.
                state.attributeGraceTicks = 2;
                state.speedSamples = 0;
            }""",
    """            if (movementAttributeChanged) {
                // Attribute changes affect newly applied ground acceleration, not
                // the horizontal velocity already carried by the player.
                state.attributeGraceTicks = 2;
                state.speedSamples = 0;
                state.speedWindow.reset();
            }"""
)
replace_once(
    engine_path,
    """            if (onGround != wasOnGround) {
                state.movementGraceTicks = Math.max(state.movementGraceTicks, 2);
            } else {""",
    """            if (onGround != wasOnGround) {
                // The jump impulse itself is excluded below. Do not add a second
                // blanket grace period to the first ordinary airborne samples.
                if (jumpImpulseSample) state.movementGraceTicks = 0;
                else state.movementGraceTicks = Math.max(state.movementGraceTicks, 2);
                state.speedWindow.reset();
                state.speedSamples = 0;
            } else {"""
)
replace_once(
    engine_path,
    """            // Sprint-jump adds a vanilla horizontal impulse on the take-off tick.
            // Exclude only that single sample, then seed the predictor from the
            // server's resulting velocity so subsequent airborne ticks stay checked.
            boolean jumpImpulseSample = wasOnGround && !onGround
                    && currentInput != null && currentInput.jump()
                    && verticalDelta > 0.10D;
            boolean speedEligible = BaranConfig.isSpeedCheckEnabled()
                    && speedModeSupported
                    && state.warmupTicks == 0
                    && state.attributeGraceTicks == 0
                    && state.movementGraceTicks == 0
                    && state.impulseGraceTicks == 0;
            boolean speedOutlier = MovementEvidencePolicy.shouldEvaluateSpeed(
                    speedEligible, jumpImpulseSample, horizontalDistance, predictedLimit);

            state.speedSamples = speedOutlier
                    ? Math.min(32, state.speedSamples + 1)
                    : Math.max(0, state.speedSamples - 1);""",
    """            // Sprint-jump adds a vanilla horizontal impulse on take-off. The
            // take-off sample is excluded once; subsequent airborne samples use
            // the same server-side physics envelope and a five-sample median.
            boolean speedEligible = BaranConfig.isSpeedCheckEnabled()
                    && speedModeSupported
                    && state.warmupTicks == 0
                    && state.attributeGraceTicks == 0
                    && state.movementGraceTicks == 0
                    && state.impulseGraceTicks == 0;
            boolean speedSampleEligible = MovementEvidencePolicy.isSpeedSampleEligible(
                    speedEligible, jumpImpulseSample);
            if (speedSampleEligible) {
                state.speedWindow.add(horizontalDistance / elapsedTicks, predictedLimit / elapsedTicks);
            } else {
                state.speedWindow.reset();
                state.speedSamples = 0;
            }
            boolean speedOutlier = speedSampleEligible && state.speedWindow.isOutlier();

            state.speedSamples = speedOutlier
                    ? Math.min(32, state.speedSamples + 1)
                    : Math.max(0, state.speedSamples - 1);"""
)
replace_once(
    engine_path,
    """                        "vector-prediction speed excess; observed=%.4f; predicted-vector=%.4f; " +
                        "allowed=%.4f; attribute=%.4f/base=%.4f multiplier=%.3f; speed-effect=%d; " +
                        "slowness-effect=%d; sprint=%s; sneak=%s; input-vector=(%.3f,%.3f); " +
                        "friction=%.3f; drag=%.3f; ping=%dms; samples=%d",
                        horizontalDistance, predictedDistance, predictedLimit,
                        movementAttribute, baseMovementAttribute, attributeMultiplier,
                        speedAmplifier, slownessAmplifier, player.isSprinting(), sneaking,
                        inputDirection.x, inputDirection.z, slipperiness, drag,
                        latencyMillis, state.speedSamples);""",
    """                        "vector-prediction speed excess; observed=%.4f; predicted-vector=%.4f; " +
                        "allowed=%.4f; median-observed=%.4f; median-allowed=%.4f; window=5; " +
                        "attribute=%.4f/base=%.4f multiplier=%.3f; speed-effect=%d; " +
                        "slowness-effect=%d; sprint=%s; sneak=%s; input-vector=(%.3f,%.3f); " +
                        "friction=%.3f; drag=%.3f; ping=%dms; samples=%d",
                        horizontalDistance, predictedDistance, predictedLimit,
                        state.speedWindow.medianObserved(), state.speedWindow.medianAllowed(),
                        movementAttribute, baseMovementAttribute, attributeMultiplier,
                        speedAmplifier, slownessAmplifier, player.isSprinting(), sneaking,
                        inputDirection.x, inputDirection.z, slipperiness, drag,
                        latencyMillis, state.speedSamples);"""
)
replace_once(
    engine_path,
    """                state.speedSamples = 0;
            }

            state.webTicks = insideCobweb""",
    """                state.speedSamples = 0;
                state.speedWindow.reset();
            }

            state.webTicks = insideCobweb"""
)
replace_once(
    engine_path,
    """        private int speedSamples;
        private int spiderSamples;""",
    """        private int speedSamples;
        private final MovementSpeedWindow speedWindow = new MovementSpeedWindow();
        private int spiderSamples;"""
)
replace_once(
    engine_path,
    """            warmupTicks = 3;
            attributeGraceTicks = 0;
            movementGraceTicks = 2;
            speedSamples = 0;
            spiderSamples = 0;""",
    """            warmupTicks = 3;
            attributeGraceTicks = 0;
            movementGraceTicks = 2;
            speedSamples = 0;
            speedWindow.reset();
            spiderSamples = 0;"""
)
replace_once(
    engine_path,
    """            warmupTicks = 2;
            attributeGraceTicks = 0;
            movementGraceTicks = 0;
            speedSamples = 0;
            spiderSamples = 0;""",
    """            warmupTicks = 2;
            attributeGraceTicks = 0;
            movementGraceTicks = 0;
            speedSamples = 0;
            speedWindow.reset();
            spiderSamples = 0;"""
)

policy_path = "src/main/java/com/baranac/checks/MovementEvidencePolicy.java"
replace_once(
    policy_path,
    """    static boolean shouldEvaluateSpeed(boolean eligible, boolean jumpImpulseSample,
                                       double observed, double predictedLimit) {
        return eligible && !jumpImpulseSample && observed > predictedLimit;
    }""",
    """    static boolean isSpeedSampleEligible(boolean eligible, boolean jumpImpulseSample) {
        return eligible && !jumpImpulseSample;
    }

    static boolean shouldEvaluateSpeed(boolean eligible, boolean jumpImpulseSample,
                                       double observed, double predictedLimit) {
        return isSpeedSampleEligible(eligible, jumpImpulseSample) && observed > predictedLimit;
    }"""
)

window_source = """package com.baranac.checks;

import java.util.Arrays;

/**
 * Five-sample rolling median for server-accepted horizontal movement.
 * Values are normalized to blocks per server tick and compared with the
 * matching vanilla-aware predicted allowance, not a fixed BPS threshold.
 */
final class MovementSpeedWindow {
    static final int SPEED_WINDOW_SAMPLES = 5;

    private final double[] observed = new double[SPEED_WINDOW_SAMPLES];
    private final double[] allowed = new double[SPEED_WINDOW_SAMPLES];
    private int next;
    private int size;

    void add(double observedPerTick, double allowedPerTick) {
        if (!Double.isFinite(observedPerTick) || !Double.isFinite(allowedPerTick)
                || observedPerTick < 0.0D || allowedPerTick < 0.0D) {
            reset();
            return;
        }
        observed[next] = observedPerTick;
        allowed[next] = allowedPerTick;
        next = (next + 1) % SPEED_WINDOW_SAMPLES;
        size = Math.min(SPEED_WINDOW_SAMPLES, size + 1);
    }

    boolean isOutlier() {
        return size == SPEED_WINDOW_SAMPLES
                && median(observed) > median(allowed);
    }

    double medianObserved() {
        return size == 0 ? 0.0D : median(Arrays.copyOf(observed, size));
    }

    double medianAllowed() {
        return size == 0 ? 0.0D : median(Arrays.copyOf(allowed, size));
    }

    int size() {
        return size;
    }

    void reset() {
        Arrays.fill(observed, 0.0D);
        Arrays.fill(allowed, 0.0D);
        next = 0;
        size = 0;
    }

    private static double median(double[] values) {
        double[] sorted = Arrays.copyOf(values, values.length);
        Arrays.sort(sorted);
        int middle = sorted.length / 2;
        return sorted.length % 2 == 0
                ? (sorted[middle - 1] + sorted[middle]) * 0.5D
                : sorted[middle];
    }
}
"""
Path("src/main/java/com/baranac/checks/MovementSpeedWindow.java").write_text(window_source, encoding="utf-8")

test_source = """package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementSpeedWindowTest {
    @Test
    void oneSevenToNineBpsPeakAmongOrdinarySamplesDoesNotFlag() {
        MovementSpeedWindow window = new MovementSpeedWindow();
        double ordinary = 5.5D / 20.0D;
        double predicted = 5.8D / 20.0D;

        window.add(ordinary, predicted);
        window.add(ordinary, predicted);
        window.add(8.5D / 20.0D, predicted);
        window.add(ordinary, predicted);

        assertFalse(window.isOutlier());
        window.add(ordinary, predicted);
        assertFalse(window.isOutlier());
        assertEquals(ordinary, window.medianObserved(), 1.0E-9D);
    }

    @Test
    void sustainedSevenToNineBpsAbovePredictionFlagsAfterFiveSamples() {
        MovementSpeedWindow window = new MovementSpeedWindow();
        double observed = 8.0D / 20.0D;
        double predicted = 5.8D / 20.0D;

        for (int i = 0; i < 4; i++) {
            window.add(observed, predicted);
            assertFalse(window.isOutlier());
        }
        window.add(observed, predicted);
        assertTrue(window.isOutlier());
    }

    @Test
    void rollingWindowRecoversAfterPeakLeavesIt() {
        MovementSpeedWindow window = new MovementSpeedWindow();
        double ordinary = 5.5D / 20.0D;
        double predicted = 5.8D / 20.0D;

        window.add(8.5D / 20.0D, predicted);
        for (int i = 0; i < 4; i++) window.add(ordinary, predicted);
        assertFalse(window.isOutlier());
        for (int i = 0; i < 5; i++) window.add(ordinary, predicted);
        assertFalse(window.isOutlier());
    }

    @Test
    void predictedAllowanceRemainsAdaptiveInsteadOfUsingFixedBpsCutoff() {
        MovementSpeedWindow window = new MovementSpeedWindow();
        double observed = 7.0D / 20.0D;
        double effectAdjustedPrediction = 7.2D / 20.0D;

        for (int i = 0; i < 5; i++) window.add(observed, effectAdjustedPrediction);
        assertFalse(window.isOutlier());
    }

    @Test
    void resetClearsSamplesAndRequiresAFullWindowAgain() {
        MovementSpeedWindow window = new MovementSpeedWindow();
        for (int i = 0; i < 5; i++) window.add(8.0D / 20.0D, 5.8D / 20.0D);
        assertTrue(window.isOutlier());

        window.reset();
        assertEquals(0, window.size());
        assertFalse(window.isOutlier());
        for (int i = 0; i < 4; i++) window.add(8.0D / 20.0D, 5.8D / 20.0D);
        assertFalse(window.isOutlier());
    }
}
"""
Path("src/test/java/com/baranac/checks/MovementSpeedWindowTest.java").write_text(test_source, encoding="utf-8")
print("Generated MovementSpeedWindow.java and regression tests.")
