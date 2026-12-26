# Alpha.46 — NevaWare coverage expansion plan

## Goal
Review NevaWare 1.7's 172 direct module subclasses individually, map server-observable behavior to BaranAC, and safely close high-value coverage gaps.

## Target
- Minecraft Java 1.21.4 / Fabric Loader 0.16.10
- Java 21 / Gradle 8.12.1
- Server-only BaranAC; all evidence enters UnifiedDetectionEngine.
- Automatic ban remains disabled by default.
- NevaWare input SHA-256: 58603ad303d9dc38a01daf22eae1df34d63420ad8e8307f8f6d3899355054c30

## Acceptance criteria
1. [x] Inventory all 172 direct Module subclasses and inspect bytecode signatures/call references.
2. [x] Separate server-observable, partially observable, and client-only behavior.
3. [x] Add accepted item-use telemetry for the observable item-use families.
4. [x] Route new evidence into the unified adjudication engine with conservative weights.
5. [x] Add deterministic policy tests for rolling-window boundaries.
6. [x] Run Alpha.46 CI and resolve build issues.
7. [x] Inspect JAR metadata, mixin registration, required class entries, tests and checksum.
8. [x] Complete module-by-module disposition report.
9. [ ] Complete isolated Minecraft 1.21.4 server runtime/false-positive test.

## Implementation
- `ItemUseTelemetryMixin` captures the held stack before and after vanilla item interaction.
- `ItemUseTelemetryCheck` records only server-side stack consumption/transformation; packet attempts alone are ignored.
- Per-action rolling windows use conservative thresholds and cooldowns.
- Signals are classified into distinct evidence families and passed through PlayerViolationService → UnifiedDetectionEngine.
- No direct cancel, kick, ban, or automatic punishment was added.
- Pure rolling-window policy is unit-tested independently.

## Verification result
- GitHub Actions run: https://github.com/brnxbaranggpubg-ux/baranAC/actions/runs/51998263340
- Run conclusion: success.
- JUnit: 15 suites, 88 tests, 0 failures, 0 errors, 0 skipped.
- JAR: `BaranAC-0.1.0-alpha.46.jar`
- SHA-256: `7cae09503b87bfde424dc7b2d46b4c8c157e3cd935cb97c46dbe625517e5dd38`
- Runtime server test and false-positive measurement remain outstanding.

## Known limits
- A high cadence can still be legitimate in unusual gameplay; item-use evidence is supporting evidence, not proof.
- Inventory slot automation remains difficult to distinguish from legitimate vanilla actions.
- Client-only render modules are not server-detectable.
- Static review and CI do not replace a live runtime/false-positive test.

## Branch
`polycode/neva-audit-alpha46-20261226`
