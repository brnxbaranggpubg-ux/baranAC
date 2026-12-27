# BaranAC Alpha.47 Sprint-jump Speed Fix Checkpoint

- Repository: brnxbaranggpubg-ux/baranAC
- Branch: polycode/speed-bunnyhop-fix-alpha47-20261227
- Source commit built: f5036a40065304458ae59710761501a3146e744dddf4cbbd49293cb957452c33
- Base: Alpha.46 NevaWare audit branch
- Target: Minecraft Java 1.21.4 / Fabric Loader >=0.16.10 / Java >=21
- Build: Gradle 8.12.1
- Version: 0.1.0-alpha.47

## Sprint-jump Speed correction
- Root cause: the Speed predictor compared the accepted sprint-jump take-off displacement against the pre-jump horizontal model; it did not account for vanilla's take-off impulse.
- Added a one-sample exemption only for a grounded-to-airborne transition with jump input and positive vertical displacement.
- Re-seeded the predictor from the server-computed post-move horizontal velocity.
- Subsequent airborne samples remain eligible for Speed detection; no blanket jump grace was added to Speed.
- Added regression tests for take-off exemption, immediate post-take-off detection, and disabled/unsupported samples.

## Verification
- GitHub Actions: https://github.com/brnxbaranggpubg-ux/baranAC/actions/runs/52038031572
- Status: completed / success.
- JUnit: 15 suites, 91 tests, 0 failures, 0 errors, 0 skipped.
- JAR integrity and metadata checks: passed.
- Artifact: `BaranAC-0.1.0-alpha.47.jar`, 12,509,645 bytes.
- SHA-256: 76c18238b7aac22448ab6c8caab6bacc10a15dcfeff779749db15faf416ee9ea
- Runtime Minecraft server test: not run.
- Automatic ban: remains disabled.
- Main branch and GitHub Releases: unchanged.

## Next
- Validate on an isolated Minecraft 1.21.4 Fabric server with normal sprint-jump baselines and controlled abnormal-speed scenarios.
