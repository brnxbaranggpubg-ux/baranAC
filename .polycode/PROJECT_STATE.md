# BaranAC Alpha.46 NevaWare Audit Checkpoint

- Repository: brnxbaranggpubg-ux/baranAC
- Branch: polycode/neva-audit-alpha46-20261226
- Base: Alpha.43 source + Alpha.44 and Alpha.45 patch chain
- Target: Minecraft Java 1.21.4 / Fabric Loader 0.16.10 / Java 21
- Build: Gradle 8.12.1
- Target version: 0.1.0-alpha.46
- NevaWare JAR SHA-256: 58603ad303d9dc38a01daf22eae1df34d63420ad8e8307f8f6d3899355054c30

## Completed
- Static inventory and bytecode scan of all 172 direct Module subclasses (449 class files in module package).
- Added per-module disposition report: `NEVAWARE_MODULE_DISPOSITION.md`.
- Added accepted item-use telemetry:
  - Crystal placement item consumption
  - Glowstone consumption on respawn anchors
  - Firework rocket, XP bottle, splash/lingering potion, ender pearl and wind charge consumption
- Telemetry is sampled after vanilla packet handling and only counted when the server-side held stack changes/consumes.
- Added distinct unified evidence families with conservative weights.
- Added `ItemUseEvidencePolicy` and four JUnit boundary/threshold tests.
- Added `ItemUseTelemetryMixin` to mixin config.
- Added CI checks for source presence, policy use, JAR classes and mixin registration.

## Verification
- Passed: NevaWare JAR integrity and SHA-256.
- Passed: 172 module class hierarchy enumeration.
- Passed: `javap -c -p` dump generated for all 172 top-level module classes.
- Pending: Alpha.46 GitHub Actions build and JUnit results.
- Pending: Alpha.46 JAR retrieval and metadata/integrity inspection.
- Not run: live Minecraft 1.21.4 server test and false-positive measurement.

## Safety and scope
- New item-use telemetry is low-confidence supporting evidence only.
- No direct packet cancellation, kick, ban, or auto-ban threshold change.
- Auto-ban remains off by default.
- Pure render/UI modules remain unobservable server-side.
- Inventory automation intent is not claimed to be reliably detected.

## Next
1. Follow the Alpha.46 workflow to terminal state.
2. Fix any actionable compile/test/build errors and rerun.
3. Inspect the built JAR and download the actual artifact.
4. Review the final diff and reconcile this checkpoint.
