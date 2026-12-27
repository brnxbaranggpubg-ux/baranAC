# Alpha.51 — Tick-window Speed measurement

## Goal
Replace one-sample Speed adjudication with a five-sample rolling median of server-accepted horizontal movement, compared against the existing vanilla-aware vector prediction. Filter isolated 7–9 BPS jump peaks without weakening detection of sustained abnormal movement.

## Target
- Minecraft Java 1.21.4 / Fabric server
- Java 21 / Gradle 8.12.1
- Base: Alpha.50 branch `polycode/module-toggle-commands-alpha50-20261227`
- Working branch: `polycode/speed-window-alpha51-20261227`

## Findings
- Alpha.50 compares each accepted horizontal displacement against the predicted displacement plus a latency allowance.
- The speed confirmation counter requires two consecutive raw outliers, but it does not smooth isolated one-tick peaks.
- Alpha.47 already identifies the sprint-jump take-off impulse and reseeds predicted velocity from the server's post-move velocity. Its generic ground-transition grace currently overlaps that one-sample exception.
- The deep-research report supports tick-based XZ displacement and multi-tick smoothing; it does not justify a universal fixed BPS threshold.

## Design
- Keep the server-side, potion/block/friction-aware vector predictor and its adaptive per-sample allowance.
- Feed observed and predicted horizontal distance normalized per elapsed tick into a five-sample rolling median.
- Require the median observed movement to exceed the median predicted allowance, then retain the existing two-window confirmation.
- Exclude the identified sprint-jump take-off sample and retain the existing two-tick ground-transition protection; reset the median window on unsupported samples, rebases, and resets.
- Do not use a fixed 6/7/9 BPS cutoff. This avoids treating a momentary HUD peak as sustained movement and preserves environment-aware prediction.

## Implementation stages
1. [x] Inspect Alpha.50 source, Alpha.47 jump patch, movement model, tests, and CI patch pipeline.
2. [ ] Add a deterministic five-sample rolling-median policy and regression tests.
3. [ ] Integrate the policy into the Speed predictor and tighten take-off-only grace handling.
4. [ ] Extend the Alpha.51 CI workflow/version checks and build the JAR.
5. [ ] Review the final diff, test results, JAR metadata/integrity, and deliver the artifact.

## Acceptance criteria
- A single 7–9 BPS-equivalent sample among ordinary movement samples does not flag.
- Sustained 7–9 BPS-equivalent samples above the vanilla prediction are flagged after the rolling window and confirmation gates.
- Predicted allowance remains adaptive to player attributes, potions, surfaces, friction, and ping.
- Sprint-jump take-off is excluded once; after the existing ground-transition protection expires, airborne samples enter the rolling window.
- Reset/rebase/unsupported states cannot leak stale samples into a new window.
- Java 21 / Gradle 8.12.1 build and all JUnit tests pass.
- JAR integrity, Alpha.51 metadata, and required class entries are verified.

## Risks and verification limits
- A five-sample median adds a short detection delay (roughly 200–300 ms at normal movement packet cadence); it is intentional to reject isolated peaks.
- CI tests model deterministic samples; they do not replace a live 1.21.4 server test with normal sprint-jumping, effects, ice, latency, and controlled abnormal movement.
- No fixed BPS threshold or automatic ban behavior is introduced.

## Delivery
- Alpha.51 JAR from the successful GitHub Actions artifact.
- Record workflow URL, test counts, artifact size, and SHA-256 after retrieval.
