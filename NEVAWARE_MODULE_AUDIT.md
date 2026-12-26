# NevaWare 1.7 — BaranAC defensive module audit

## Scope and method

- Input: `NevaWare.jar`, SHA-256 `58603ad303d9dc38a01daf22eae1df34d63420ad8e8307f8f6d3899355054c30`.
- Fabric metadata: mod id `nevaware`, version `1.7`, client-only environment, Java 21+, Minecraft `~1.21`.
- Archive inventory: 1,728 entries / 1,243 class files. The `features.modules` package contains 449 class files; 172 top-level classes directly extend the module base class. Nested/helper classes are excluded from the 172 count.
- This is a static class-hierarchy and targeted bytecode audit, not a live client/server test. A class name alone does not prove a feature is functional.

## Complete top-level module inventory

- **Base (1):** PlaceModule
- **Client (17):** AntiCrash, AntiPacketException, AntiServerAdd, AntiServerRP, ClickGui, ClientSettings, ClientSpoof, FastLatency, HudEditor, Media, NevaWareGui, Notifications, OptifineCapes, Rotations, SoundFX, UnHook, WayPoints
- **Combat (34):** AimAssist, AnchorMacro, AntiBot, AttackAura, AutoAnchor, AutoCrystal, AutoExp, AutoGApple, AutoHitCrystal, AutoPotion, AutoShield, AutoTotem, AutoWTap, Breaker, Burrow, Criticals, HitBox, HitWeb, HoleFill, HoverTotem, LegitCrystal, LegitTrap, LegitWeb, MaceSwap, PearlCatch, PistonAura, PlayerCatch, Reach, SafeAnchor, SelfBow, ShieldBreak, StunSlam, TargetStrafe, TriggerBot
- **Misc (20):** AutoGear, AutoRelog, ChatUtils, ChestStealer, ConfigEditor, ExtraTab, FakePlayer, ItemScroller, ItemSwapFix, KillMessage, MiddleClick, NameProtect, NoCommentExploit, Nuker, Optimizer, PingSpoof, ServerHelper, TotemPopCounter, Tracker, VisualRange
- **Movement (28):** AntiWeb, AuraClicker, AutoSprint, Blink, BoatFly, ElytraMotion, ElytraPlus, ElytraRecast, ElytraTarget, EntityControl, Flight, GuiMove, Jesus, NoFall, NoPush, NoSlow, NoWaterCollision, Phase, SafeWalk, Scaffold, Speed, Step, Strafe, SuperFirework, Timer, TridentBoost, Velocity, WaterSpeed
- **Player (16):** AirStuck, AntiAFK, AntiBallPlace, AutoArmor, AutoRespawn, AutoTool, ElytraHelper, ElytraSwap, FastUse, HandNoClip, InventoryCleaner, NoEntityTrace, NoInteract, PortalInventory, SpeedMine, ViewLock
- **Render (56):** AmethystESP, Animations, AspectRatio, BlockESP, BlockOutline, Cape, Chams, ChatAnimationModule, ChatKiller, ChunkAnim, CustomCrosshair, CustomFog, CustomSkin, CustomSky, ESP, FOV, Footsteps, FreeCam, FreeLook, Fullbright, HandOutline, Hands, HitBubbles, HitColor, InventoryAnimation, ItemESP, ItemPhysics, JumpCircle, KelpESP, Models, MotionBlur, NameTags, NoBob, NoCameraClip, NoRender, Particles, PlayerVisuals, PopGhost, RotatedDeepslateESP, Scoreboard, Shaders, SoundESP, StorageEsp, TabList, TargetESP, TimeChanger, Tooltips, TotemAnimation, Tracers, Trails, Vibrance, VietNamHat, ViewModel, Wings, WorldTweaks, XRay

## Defensive coverage matrix

| NevaWare family | BaranAC provider(s) | Assessment |
|---|---|---|
| Speed, Strafe, AutoSprint, NoSlow, GuiMove, AntiWeb | MovementPredictionEngine, InputConsistencyPolicy, GrimAC | Active movement physics, item slowdown, sprint-direction, inventory movement and web slowdown checks. Alpha.45 addresses long-gap/large-displacement reset behavior. |
| Flight, NoFall, Jesus, Step, Phase, NoWaterCollision | UnifiedDetectionEngine, VerticalMovementPolicy, GrimAC | Active server-side physics/collision coverage. Server-issued teleports are separated from accepted player movement. |
| ElytraMotion/Plus/Recast, ElytraTarget, SuperFirework, WaterSpeed, TridentBoost | SpeedEnvelopeCheck, GrimAC, movement physics | Partial-to-active by movement context. Elytra and swimming envelopes are explicit; riptide and unusual modpack mechanics still need live testing. |
| BoatFly, EntityControl | VehicleMovementCheck, GrimAC | Active vehicle movement telemetry; validate against the server's actual vehicle/plugin mechanics. |
| Velocity, NoPush | VelocityResponseCheck, GrimAC | Repeated knockback-response analysis; not a single-hit punishment. |
| Timer, Blink, FastLatency, PingSpoof | UnifiedDetectionEngine timer cadence, LatencyIntegrityCheck, CombatBypassCheck | Active cadence/latency integrity signals; bursts and network jitter are supporting evidence. |
| AttackAura, AimAssist, TriggerBot, AuraClicker, AutoWTap | CombatRateCheck, CombatBypassCheck | Multi-signal combat telemetry: rotations, attack cadence, target changes, hit angles, packet ordering and target consistency. |
| Reach, HitBox, wall-hit variants | UnifiedDetectionEngine.recordAttack, CombatBypassCheck | Accepted-hit hitbox distance, repeated marginal reach, wall occlusion and repeated view-ray misses. |
| Criticals, MaceSwap | PacketCritPolicy, CombatBypassCheck | Packet-critical and fall-distance spoof evidence; mace-specific mechanics need live validation. |
| AutoCrystal, AutoAnchor, AutoHitCrystal, AutoTrap, PistonAura, HoleFill, Burrow, Surround, LegitTrap, LegitCrystal, AutoShield, AutoTotem, AutoGApple, AutoExp, AutoPotion | CombatRateCheck, CombatBypassCheck, WorldInteractionCheck, WorldMiningCheck | Partial behavioral coverage through accepted attacks, reach, placement geometry/cadence and mining events. The server cannot reliably infer automation intent from every individually legal action. |
| Scaffold, Breaker, SpeedMine, Nuker | WorldInteractionCheck, WorldMiningCheck, Alpha.44 FastBreak/Nuker checks | Placement geometry/cadence and accepted block-break telemetry. Thresholds need server-specific tuning. |
| XRay, block discovery | AntiXray, XrayMiningCheck | Chunk-data obfuscation plus server-side mining evidence; not a guarantee against every client-side inference technique. |
| FastUse, AutoArmor, AutoTool, InventoryCleaner, ChestStealer, ItemScroller, ItemSwapFix, PortalInventory | No dedicated intent detector in this audit | Limited/uncovered. Legitimate vanilla inventory actions overlap heavily; raw click rate alone is not reliable proof. Requires accepted server-side inventory transaction telemetry and validated per-screen/item rules. |
| HandNoClip, NoInteract, NoEntityTrace | WorldInteractionCheck, combat/block ray validation | Partial: server-side reach and line-of-sight checks cover relevant accepted interactions, not client-only selection/rendering behavior. |
| AntiBot, FakePlayer, VisualRange, FreeCam, FreeLook, ViewLock, HUD/render modules | Server-authoritative checks only when an action is emitted | Client-only visuals and local target selection are not directly observable. |
| Render modules (ESP, Chams, Fullbright, capes, wings, shaders, particles, etc.) | Not applicable as a server detector | Rendering-only behavior does not alter authoritative server state. XRay is relevant only when it causes hidden-data mining/interaction patterns. |

## Alpha.45 movement finding and repair

The previous movement predictor discarded some evidence by resetting when accepted displacement exceeded four blocks or a movement packet window exceeded three server ticks. A separate sampler also treated large displacement as a teleport without an explicit server teleport event.

Alpha.45 changes that trust boundary:

1. The server network handler's explicit teleport request is marked as a reset boundary. The 1.21.4 Yarn mapping documents `requestTeleport(DDDFF)V`: https://maven.fabricmc.net/docs/yarn-1.21.4%2Bbuild.1/net/minecraft/server/network/ServerPlayNetworkHandler.html
2. Large accepted displacement alone no longer resets the predictor.
3. Normal multi-tick windows are evaluated. Stable input uses a closed-form vector model; windows with input/yaw/ground transitions use the more permissive ground/air scalar movement bound.
4. A suspect observed velocity is not reused as trusted predictor state.
5. Swept cobweb scanning is bounded to avoid an extreme movement sample causing a huge block-volume iteration.

## Explicit limitations

- Static inventory does not prove each module is functional.
- A server cannot reliably detect purely visual modules or infer intent from every legal inventory/combat action.
- Unit tests and CI do not replace a live 1.21.4 server test with normal clients, the audited client, realistic ping/jitter, effects, ice, slime, honey, liquids, vehicles, Elytra and plugin teleports.
- Automatic punishment should remain disabled until live false-positive measurements are collected.


## Alpha.46 follow-up — accepted item-use coverage

The module-by-module disposition is recorded in [`NEVAWARE_MODULE_DISPOSITION.md`](NEVAWARE_MODULE_DISPOSITION.md). Alpha.46 adds low-confidence telemetry for server-accepted crystal placement, respawn-anchor charging, firework use, XP bottle use, splash/lingering potion use, ender pearls and wind charges. The signal is emitted only after vanilla processing changes/consumes the authoritative held stack. It enters the unified engine as a supporting evidence family and does not directly cancel, kick or ban.

This addition partially improves coverage for AutoCrystal, AutoHitCrystal, LegitCrystal, AnchorMacro, AutoAnchor, SafeAnchor, AutoExp, AutoPotion, SuperFirework, PearlCatch and related item-use behavior. It does not claim to detect intent in legal inventory clicks, long-duration food use, or client-only rendering. Alpha.46 CI completed successfully: 15 suites / 88 tests / 0 failures. The verified JAR includes the telemetry classes and registered mixin. Live runtime/false-positive verification remains outstanding.
