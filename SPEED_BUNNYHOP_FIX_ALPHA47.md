# Alpha.47 — Sprint-jump Speed false-positive correction

## Goal
Correct BaranAC's Speed check so ordinary sprint-jumping / bunny-hopping does not produce false positives, while keeping sustained abnormal horizontal movement detectable immediately after the take-off sample.

## Target
- Minecraft Java 1.21.4
- Fabric server-side BaranAC
- Java 21 / Gradle 8.12.1
- Branch: `polycode/speed-bunnyhop-fix-alpha47-20261227`
- Base: Alpha.46 branch

## Findings
The vector predictor compared the accepted take-off displacement against its pre-jump horizontal model. Vanilla sprint-jump applies a horizontal impulse at take-off; the predictor did not seed its next state from the server-computed post-move velocity. The separate jump grace counter was used for Spider but did not gate the Speed sample.

## Changes
1. Identify only a real take-off transition: previously grounded, now airborne, jump input held, and positive vertical displacement.
2. Exclude only that single take-off sample from Speed adjudication.
3. Re-seed predicted horizontal velocity from the server's post-move velocity at take-off.
4. Keep Speed evaluation active on subsequent airborne samples; no multi-tick blanket exemption.
5. Add policy tests for take-off exemption, immediate post-take-off detection, and disabled/unsupported samples.

## Acceptance criteria
- [x] Add server-side sprint-jump transition handling.
- [x] Keep subsequent airborne Speed samples eligible.
- [x] Add deterministic regression tests.
- [ ] Alpha.47 GitHub Actions build and JUnit results.
- [ ] Verify JAR metadata and archive integrity.
- [ ] Isolated live Minecraft 1.21.4 server test with normal sprint-jumping and controlled abnormal-speed scenarios.

## Safety and limitations
- No automatic ban behavior is introduced.
- Only the take-off sample is exempted; sustained excess remains eligible.
- CI tests cannot replace live server testing. Runtime false-positive rate is not yet established.
