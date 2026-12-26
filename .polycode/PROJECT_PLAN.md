# Alpha.46 — NevaWare coverage expansion plan

## Goal
Review NevaWare 1.7's 172 direct module subclasses individually, map server-observable behavior to BaranAC, and safely close high-value coverage gaps.

## Target and constraints
- Minecraft Java 1.21.4
- Fabric Loader 0.16.10
- Java 21 / Gradle 8.12.1
- BaranAC server-only; all evidence enters UnifiedDetectionEngine.
- Automatic ban remains disabled by default.
- NevaWare input SHA-256: 58603ad303d9dc38a01daf22eae1df34d63420ad8e8307f8f6d3899355054c30

## Acceptance criteria
1. [x] Inventory all 172 direct Module subclasses and inspect bytecode signatures/call references.
2. [x] Separate server-observable, partially observable, and client-only behavior.
3. [x] Add accepted item-use telemetry for crystal, anchor charge, firework, XP bottle, potion, pearl and wind-charge actions.
4. [x] Route new evidence into the existing unified adjudication engine with conservative weights.
5. [x] Add deterministic policy tests for rolling-window boundaries.
6. [ ] Run Alpha.46 CI, diagnose failures, and rerun until green.
7. [ ] Inspect JAR metadata, mixin registration, class entries, tests and checksum.
8. [ ] Complete independent review and update module-by-module report.
9. [ ] Complete an isolated Minecraft 1.21.4 server runtime/false-positive test if the environment supports it.

## Design
- `ItemUseTelemetryMixin` captures the held stack before and after vanilla item interaction.
- `ItemUseTelemetryCheck` records only server-side stack consumption/transformation; packet attempts alone are ignored.
- Per-action rolling windows use conservative thresholds and cooldowns.
- Signals are classified into distinct evidence families and passed through PlayerViolationService → UnifiedDetectionEngine.
- No direct cancel, kick, ban, or automatic punishment is added.
- Pure rolling-window policy is unit-tested independently.

## Risks and limits
- A high cadence can still be legitimate in unusual gameplay; item-use evidence is supporting evidence, not proof.
- Inventory slot automation remains difficult to distinguish from legitimate vanilla actions.
- Client-only render modules are not server-detectable.
- Static review and CI do not replace a live runtime/false-positive test.

## Branch
`polycode/neva-audit-alpha46-20261226`
