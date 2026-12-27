from pathlib import Path

def replace_once(path: str, old: str, new: str) -> None:
    file = Path(path)
    source = file.read_text(encoding="utf-8")
    if new in source:
        print(f"Alpha.47 already applied to {path}")
        return
    if source.count(old) != 1:
        raise SystemExit(f"Expected exactly one Alpha.47 insertion anchor in {path}; found {source.count(old)}")
    file.write_text(source.replace(old, new, 1), encoding="utf-8")
    print(f"Applied Alpha.47 sprint-jump correction to {path}")

engine_path = "src/main/java/com/baranac/checks/MovementPredictionEngine.java"
speed_old = """            boolean speedOutlier = BaranConfig.isSpeedCheckEnabled()
                    && speedModeSupported
                    && state.warmupTicks == 0
                    && state.attributeGraceTicks == 0
                    && state.movementGraceTicks == 0
                    && state.impulseGraceTicks == 0
                    && horizontalDistance > predictedLimit;"""
speed_new = """            // Sprint-jump adds a vanilla horizontal impulse on the take-off tick.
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
                    speedEligible, jumpImpulseSample, horizontalDistance, predictedLimit);"""
replace_once(engine_path, speed_old, speed_new)

velocity_old = """                } else {
                    state.predictedVelocity = prediction.endingVelocity();
                }"""
velocity_new = """                } else if (jumpImpulseSample) {
                    // Vanilla sprint-jump modifies horizontal velocity at take-off.
                    // Trust the server-computed post-move velocity as the next
                    // prediction seed, not the pre-jump acceleration model.
                    state.predictedVelocity = MovementPhysicsModel.horizontal(player.getVelocity());
                } else {
                    state.predictedVelocity = prediction.endingVelocity();
                }"""
replace_once(engine_path, velocity_old, velocity_new)

policy_path = "src/main/java/com/baranac/checks/MovementEvidencePolicy.java"
policy_old = """    static boolean speedOutlier(double observed, double absoluteEnvelope,
                                boolean enoughContext) {"""
policy_new = """    /**
     * A legitimate jump take-off has a one-tick vanilla horizontal impulse.
     * Ignore that sample only; normal airborne samples remain eligible.
     */
    static boolean shouldEvaluateSpeed(boolean eligible, boolean jumpImpulseSample,
                                       double observed, double predictedLimit) {
        return eligible && !jumpImpulseSample && observed > predictedLimit;
    }

    static boolean speedOutlier(double observed, double absoluteEnvelope,
                                boolean enoughContext) {"""
replace_once(policy_path, policy_old, policy_new)

test_path = "src/test/java/com/baranac/checks/MovementEvidencePolicyTest.java"
test_old = """    @Test
    void spiderRequiresUnsupportedRiseWhileTouchingAWall() {"""
test_new = """    @Test
    void sprintJumpTakeoffImpulseIsNotSpeedEvidence() {
        assertFalse(MovementEvidencePolicy.shouldEvaluateSpeed(
                true, true, 0.48D, 0.32D));
    }

    @Test
    void speedDetectionRemainsActiveImmediatelyAfterJumpTakeoff() {
        assertTrue(MovementEvidencePolicy.shouldEvaluateSpeed(
                true, false, 0.48D, 0.32D));
    }

    @Test
    void disabledOrUnsupportedSpeedSamplesCannotFlag() {
        assertFalse(MovementEvidencePolicy.shouldEvaluateSpeed(
                false, false, 0.90D, 0.32D));
    }

    @Test
    void spiderRequiresUnsupportedRiseWhileTouchingAWall() {"""
replace_once(test_path, test_old, test_new)
