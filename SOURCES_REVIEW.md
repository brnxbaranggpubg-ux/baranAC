# Source review and integration scope

## Consolidated combat signals

The existing `CombatRateCheck` and `ServerPlayNetworkHandlerMixin` were strengthened in-place; no additional check module or Java class was added.

The implementation combines conservative, server-observable evidence families inspired by the uploaded material:
- Rotation history: wrapped yaw/pitch deltas, repeated-value ratios, entropy and acceleration distribution (Matrix, Vulcan, Spartan, Axyron and MLSAC rotation-analysis concepts).
- Target tracking: look-to-target angular error across a rolling combat window, rather than judging a single attack orientation (BloodAC and Spartan tracking concepts).
- Attack cadence: interval mean/variance and repeated timing distribution over a sufficiently large sample, kept separate from KillAura evidence (Vulcan and BloodAC concepts).
- Packet/target sequence: target changes relative to intervening look packets and attack history, instead of treating one multi-target hit as proof (Matrix and Vulcan concepts).
- Evidence fusion: decaying CUSUM-style score and distinct-family confirmation before a KillAura staff-review signal (Matrix combined-check and BloodAC evidence-accumulation concepts).

No single feature is enough to flag KillAura. The detector only creates review signals; it does not cancel hits, setback, or ban players. Automatic bans remain opt-in in the existing configuration.

## Uploaded archives reviewed

- **VulcanSRC.zip**: Bukkit/Paper + PacketEvents. Relevant themes include KillAura post-movement timing, target switches, attack cadence and rotation tracking. Source is platform-specific and its supplied archive has no clear redistribution license.
- **Matrix Deobf**: Paper/Bukkit + ProtocolLib. Relevant themes include combat packet sequences, target/rotation analysis, target switching, strafe/critical-state context and combined-check logic. Deobfuscated class material; no clear redistribution license.
- **Spartan source**: Bukkit/Spigot. Relevant themes include attack-relative look direction, rotation statistics, entropy, sensitivity-aware step analysis and target tracking. No redistribution license was included.
- **BloodAC**: Paper API. Relevant themes include target-error windows, input/rotation features, line-of-sight/reach gating, sample-quality filters and decaying evidence. Its archive's training data is not treated as a production model: it is small and label-imbalanced, and no trained deployable weight set was supplied.
- **AxyronAC archive**: Bukkit/Paper-style source listing includes duplicate-look and modulo-rotation checks plus reach/interaction checks. RAR extraction tooling was unavailable in this environment, so review was limited to archive metadata and class inventory; no source was copied.
- **MLSAC-2.1.14-java21.jar**: compiled Paper binary rather than source. Class inventory shows rotation-GCD, sensitivity-estimation, attack-history and combat-probe families; it was not decompiled or repackaged.
- **LightSirius.rar**: archive inventory showed a movement/NoWeb check, not a KillAura analysis engine.
- **Ocean_project.rar**: archive inventory identified a freeze/screenshare administration project, not a combat detection engine.
- **Dimasik-source-combined.zip**: client-side combat/aim modules and a client model asset, not a server-side anti-cheat. It was excluded from the detector integration.

## Compatibility and licensing boundary

The supplied source projects are primarily Bukkit/Paper/Spigot/PacketEvents/ProtocolLib based and are not directly compatible with a Minecraft 1.21.4 Fabric server. Their code was not copied wholesale. The implementation in BaranAC is an independent Fabric-side fusion of general defensive signal categories; third-party source files and model assets are not bundled.

## Existing server engines

- GrimAC remains the main movement/simulation engine.
- Panda Anti-Exploit remains the supplementary interaction/combat engine.
- The existing BaranAC combat telemetry is for staff review and is not proof of cheating.


## External catalogue screening

A listing/specification-level review of 26 current Modrinth/GitHub projects is documented in [AC_AUDIT_2026-12-08.md](AC_AUDIT_2026-12-08.md). That review distinguishes Fabric server-side candidates from client-and-server mod-integrity tools and Bukkit/Paper plugins. It does not claim 200 projects were installed or source-audited. Only the pinned and hash-verified GrimAC and Panda artifacts remain nested in the 1.21.4 Fabric distribution.
