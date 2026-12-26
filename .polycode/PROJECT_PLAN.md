# BaranAC Alpha.44 — Review and Engineering Plan

## Goal
Review the delivered Alpha.43 JAR and source, correct confirmed mining-detection weaknesses, add independently testable Anti-FastBreak and Nuker detectors, and deliver a privately downloadable Alpha.44 JAR.

## Compatibility and delivery constraints
- Minecraft Java 1.21.4; Fabric Loader 0.16.10; Java 21; Gradle 8.12.1.
- Mod id: baranac.
- No GitHub Release or public release asset; deliver the JAR in chat only.

## Confirmed Alpha.43 findings
- JAR integrity and Fabric metadata were readable; the artifact contains nested Fabric API and GrimAC JARs.
- FastBreak relied on a raw 14-break/1.5-second threshold without normalizing for block hardness, tool effectiveness, or mining effects.
- Nuker treated three distinct accepted breaks in one world tick as a burst; a lag-compressed tick could produce weak evidence.
- Mining timing and area-burst telemetry were coupled in one provider.

## Design
- Calculate vanilla mining progress with Minecraft 1.21.4 BlockState.calcBlockBreakingDelta, accounting for the player's current tool and active mining effects.
- Timestamp START/STOP packet arrival on the network thread; inspect Minecraft state only on the server thread. This prevents server tick backlog from compressing measured mining time.
- Require three repeated impossible-duration samples within 12 seconds before submitting FastBreak evidence.
- Split Nuker telemetry into its own detector and require five distinct accepted breaks in one world tick.
- Route evidence through the existing unified adjudication engine; detectors do not directly punish.

## Stages
1. Inspect Alpha.43 JAR metadata, contents, source, and mining event flow — Passed (static inspection).
2. Implement FastBreak timing policy, packet/session tracking, separate Nuker provider, config toggles, commands, and tests — Implemented locally; CI pending.
3. Generate an incremental patch on top of Alpha.43 and verify clean application — Passed locally.
4. Run Gradle clean build and JUnit tests; inspect Alpha.44 JAR — Pending CI.
5. Retrieve and deliver the exact Alpha.44 JAR — Pending.

## Verification gates
- JUnit: normal duration, impossible duration, fast-tool exclusion, timing boundary, invalid inputs.
- Gradle 8.12.1 / JDK 21 clean build with --rerun-tasks.
- JAR ZIP integrity, Fabric metadata, version, required classes, nested dependencies.
- Live Minecraft 1.21.4 Fabric server startup/gameplay test if a matching runtime is available.

## Risks
- Compile and archive checks do not prove live server behavior.
- FastBreak remains conservative, evidence-based, and does not directly ban.
- No changes are merged into main and no GitHub Release is created.
