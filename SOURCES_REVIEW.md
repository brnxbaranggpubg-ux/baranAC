# Uploaded source review and unified engine scope

## Decision

The alpha.26 design replaces separate final check/alert modules with one `UnifiedDetectionEngine`. Each detector is a signal provider. Only the unified engine may turn evidence into a stored BaranAC violation, staff alert or configured automatic-ban count.

The engine groups provider observations by five domains: Movement, Combat, Interaction, Protocol and World. A rolling evidence window, per-source cooldown and domain-specific score/family requirements prevent one noisy provider from dominating the output.

## What was learned from the uploaded projects

- **VulcanSRC.zip**: Bukkit/Paper + PacketEvents. Useful themes include horizontal friction, movement exemptions, timer context, attack timing, target switches and packet history.
- **Matrix Deobf**: Paper/Bukkit + ProtocolLib. Useful themes include multi-check movement prediction, combat packet sequence, target/rotation history, target switching, strafe/critical-state context and scaffold logic.
- **Spartan AntiCheat source**: Bukkit/Spigot. Useful themes include attack-relative look direction, rotation statistics, entropy, sensitivity-aware step analysis, reach and target tracking.
- **BloodAC**: Paper API. Useful themes include target-error windows, input/rotation features, line-of-sight/reach gating, sample-quality filters and decaying evidence windows. Its supplied training data is not treated as production model weights.
- **AxyronAC archive**: Bukkit/Paper/Folia-style source. Useful themes include duplicate-look/modulo-rotation analysis, reach/interaction, 1.21.4 block-effect context and movement prediction.
- **LightSirius.rar**: extracted Paper plugin source contains NoWeb only; it is a candidate movement context, but no second packet or movement module is loaded.
- **Ocean_project.rar**: administration/freeze/screenshare tooling, not a detection engine; excluded.
- **Dimasik-source-combined.zip**: client-side combat/aim module, not a server-side detector; excluded from runtime.

## Compatibility and licensing boundary

The uploaded anti-cheats are mainly Bukkit/Paper/Spigot/PacketEvents/ProtocolLib projects. Their APIs cannot be loaded directly into a 1.21.4 Fabric server mod. Some source archives are deobfuscated or lack a clear redistribution license. Their code, model assets and binaries were not repackaged wholesale. The alpha.26 calculations are independently implemented against Fabric/Minecraft server APIs.

## Unified provider architecture

| Provider / model | Observations sent to UnifiedDetectionEngine | Final domain |
|---|---|---|
| GrimAC bridge | Simulation, Speed, Timer, NoSlow, Elytra and other successful check alerts | Movement (or mapped domain) |
| Unified world-tick physics sampler | vertical gravity/drag, sustained wall ascent, horizontal friction/carry + movement envelope | Movement |
| CombatRateCheck | yaw/pitch entropy/repeats, target angular error, attack cadence, target-switch/look sequence, repeated high-angle hits | Combat |
| Accepted attack hook | target hitbox nearest-point range samples | Combat |
| WorldInteractionCheck | block reach and moving-placement/view geometry | Interaction |

All these providers call `PlayerViolationService.flag`, which only submits evidence. `PlayerViolationService.recordUnifiedFlag` is the sole persistence/alert/punishment path and is called only after the unified engine confirms a domain-level result.

## Shared evidence policy

- 18-second evidence window.
- 900 ms per-source ingestion cooldown.
- 12-second cooldown per emitted domain.
- Domain-specific evidence thresholds; either independent-family agreement or sustained repeated observations.
- Same-family signals do not count as separate evidence families.
- Unified counters use `Unified_*` keys only. Legacy alpha.25 counters stay available for historical display but do not influence the new automatic-ban threshold.
- Automatic ban defaults off.

## Movement calculations

1. **Horizontal friction/carry:** observed displacement compared with predicted carry from surface slipperiness, ground/air drag and player movement speed.
2. **Absolute movement envelope:** a second independent bound on movement distance with special-surface tolerance.
3. **Vertical physics:** observed vertical delta compared with `(previousDeltaY - 0.08) * 0.98`.
4. **Wall contact:** repeated vertical ascent while horizontally colliding, excluding climbable blocks and special movement states.

Horizontal speed requires the carry and absolute envelope to disagree together across repeated samples. Vertical and wall checks also need sustained history. Large teleports/corrections reset the prediction state.

This is not a verbatim port of Grim, Vulcan or Axyron and does not model every custom modded collision, piston/explosion, vehicle or block behavior. It remains a conservative staff-review sensor pending live testing.

## Combat calculations

CombatRateCheck is a sensor feeding the shared bus. It considers rotation distributions/entropy/acceleration, target angular-error history, attack timing regularity, target changes relative to look packets and repeated high-angle hit evidence. AutoClicker is distinct from KillAura. The accepted-attack hook measures nearest distance to the server-side target hitbox and submits repeated out-of-envelope attacks as entity-range evidence.

## Interaction calculations

BlockReach and Scaffold use Fabric server-side block-use context. They submit repeated range or placement-geometry observations. They do not cancel player actions, roll back blocks or create their own final punishment.

## Excluded duplicate runtime engines

- **PandaAC**: no longer included as a nested runtime JAR. Its packet/movement Mixin surface would add another layer of packet processing; useful reach/wall-hit/hit-angle categories are covered by native observations.
- **LightSirius NoWeb**: not loaded as a separate engine; the unified movement provider handles movement context and a dedicated fluid-contact family can receive signals when supported.
- **Ocean**: administration tooling, not a detector.
- Client-only modules and non-Fabric plugins are not installed on the server.

## Test requirements

CI compilation and archive validation establish build integrity, not detection accuracy. Dedicated-server tests remain necessary for vanilla sprint/jump, status effects, ice/slime/honey, collision, knockback, piston/explosion motion, Elytra, water, climbing, high ping, legitimate PvP, reach and placement patterns, chunk streaming and MSPT.
