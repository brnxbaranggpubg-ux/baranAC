# BaranAC Alpha.43 Build Checkpoint

- Repository: brnxbaranggpubg-ux/baranAC
- Base branch: main (left unchanged)
- Working branch: polycode/alpha43-build-20261226
- Target: Minecraft Java 1.21.4, Fabric Loader 0.16.10, Java 21
- Expected version: 0.1.0-alpha.43
- Expected JAR: build/libs/BaranAC-0.1.0-alpha.43.jar
- Build tool: Gradle 8.12.1 (README specifies this version; no wrapper is present on main)
- User delivery: download the verified JAR only; do not create a GitHub Release or publish a release asset.

## Plan

1. Stage the user-provided Alpha.43 patch on an isolated branch — In progress.
2. Run git apply --check and apply the patch — Pending CI.
3. Run Gradle clean build with JDK 21 / Gradle 8.12.1 — Pending CI.
4. Diagnose and repair actionable failures without weakening checks — Pending.
5. Inspect test reports and verify the JAR archive, metadata, version and required contents — Pending.
6. Retrieve the actual workflow artifact and deliver it privately in chat — Pending.

## Acceptance criteria

- The patch applies cleanly to the selected Alpha.42 baseline.
- Gradle build and configured JUnit tests complete successfully.
- The output is the Alpha.43 JAR for Minecraft 1.21.4 / Fabric, not an older artifact.
- JAR integrity and metadata checks pass.
- No GitHub Release is created and no release is published.

## Current evidence

- Repository permissions confirm push access.
- Main branch gradle.properties reports 0.1.0-alpha.42.
- README specifies JDK 21 and Gradle 8.12.1.
- The repository does not contain a Gradle wrapper at gradle/wrapper/gradle-wrapper.properties.
- User-supplied patch is staged as .polycode/incoming-alpha43.patch.
