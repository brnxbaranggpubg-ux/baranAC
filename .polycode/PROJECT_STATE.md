# BaranAC Alpha.44 Engineering Checkpoint

- Repository: brnxbaranggpubg-ux/baranAC
- Working branch: polycode/alpha43-build-20261226
- Base artifact: BaranAC-0.1.0-alpha.43.jar
- Base JAR SHA-256: 266e9cb6e4ab9225700a7d3392c74a1cc5116cf37c2ef7ae3335b60bca2fdb3e
- Base JAR size: 12,490,636 bytes
- Target: Minecraft Java 1.21.4 / Fabric Loader 0.16.10 / Java 21
- Build: Gradle 8.12.1
- New version: 0.1.0-alpha.44
- Delivery: private chat artifact only; no GitHub Release.

## Implemented locally
- Added MiningTimingPolicy and regression tests.
- Added FastBreakCheck with vanilla mining-speed estimate, packet-arrival timing, and repeated evidence threshold.
- Added NukerCheck with a separate accepted-break burst detector and a higher same-tick threshold.
- Refactored WorldMiningCheck into an event router.
- Added persistent config and /baranac fastbreak on|off, /baranac mining on|off controls.
- Bumped project version to Alpha.44 and added release notes.

## Completed verification
- Alpha.44 incremental patch generated from the delivered Alpha.43 source.
- Patch dry-run and application passed against a clean Alpha.43 source copy.
- Compressed patch pipeline passed.
- Pure MiningTimingPolicy javac smoke checks passed.

## Pending
- GitHub Actions Gradle clean build and full JUnit execution.
- Alpha.44 JAR metadata/integrity verification.
- Minecraft server runtime launch/gameplay test; not yet run.
- Retrieve and deliver the exact Alpha.44 JAR artifact.
