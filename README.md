# BaranAC

## Anti-cheat catalogue screening and hardening

- A catalogue/specification review of 26 projects is recorded in `AC_AUDIT_2026-12-08.md`. This was not a claim of installing 200 conflicting ACs; only verified 1.21.4 Fabric server components are packaged.
- The combat hook now records server-processed attacks, not raw pre-validation attack packets.
- No-op movement/look packets no longer inflate target-switch or rotation evidence.
- Spider movement is evaluated against gravity/drag consistency and common legitimate movement contexts.
- These local checks produce staff-review evidence. Live server validation is still required before enabling stronger punishments.


## KillAura / AutoClicker signal fusion (existing module)

- The existing `CombatRateCheck` now samples accepted server-side look/movement and attack packets.
- Its KillAura review signal combines rotation distribution (repeated deltas, entropy and acceleration), target-centre angular-error history, attack interval distribution, multi-target changes relative to look packets, and repeated high-angle hit samples.
- A decaying evidence accumulator requires multiple independent signal families across a rolling combat window. One high CPS sample, one fast target switch or one odd rotation is not enough.
- AutoClicker cadence is reviewed separately from KillAura. The detector sends operator-review evidence only; it does not cancel hits or auto-ban.
- The work updates the existing combat detector and packet hook; no new anti-cheat module or Java class was added.
- Source review: `SOURCES_REVIEW.md`. Supplied Bukkit/Paper source was not copied wholesale, the client-side Dimasik cheat archive was excluded, and no unlicensed third-party model weights were bundled.


## Anti-Xray (Minecraft 1.21.4)

- The chunk-section serializer now redirects only `PalettedContainer<BlockState>.writePacket`. It must not intercept the biome `ReadableContainer<RegistryEntry<Biome>>` serializer; doing so causes a runtime generic-type cast failure.


- Server-side chunk serialization masks concealed ores, chest/trapped-chest, barrels, shulker boxes and beds as stone before chunk data is sent to clients.
- The filter also covers individual block updates, multi-block chunk updates and block-entity update packets.
- A target is sent normally when an adjacent face becomes exposed to air or a non-opaque block. Breaking a neighbouring block sends the newly exposed target state (and its block-entity update) to that player.
- Chunk-edge targets are deliberately left visible rather than synchronously loading neighbouring chunks during packet encoding.
- `/baranac antixray on|off` toggles the feature. `config/baranac.properties` supports `antixray.enabled`, `antixray.ores`, `antixray.containers` and `antixray.beds`.
- This is server-side data obfuscation, not a guarantee against every X-ray technique. Test with the specific server modpack and client versions before public deployment.


## Fly / Spider / Speed / NoSlow ve operatör uyarıları

- Fly kontrolü, Fabric sunucu tiklerinde oyuncunun dikey hareketini vanilla yerçekimi tahminiyle karşılaştırır.
- Havada uzun süre sabit kalma veya art arda fiziksel olarak tutarsız yükselme örüntüleri Fly sinyali üretir.
- Tek zıplama, tek seferlik itiş/knockback, teleport ve normal balistik hareket tek başına ihlal sayılmaz.
- Creative, spectator, sunucu tarafından uçuş izni verilmiş oyuncular, Elytra, su, tırmanma, araç, levitation ve slow-falling durumları kontrol dışında tutulur.
- Fly sinyalleri diğer kontroller gibi operatörlere özel tıklanabilir inceleme bildirimi gönderir.
- Kontrol tespit/inceleme sinyali üretir; canlı sunucu testi yapılmadan otomatik setback veya ban uygulanmaz.

- Spider kontrolü, sıradan duvarla temas halindeyken tırmanılabilir blok olmadan art arda yukarı hareketi izler.
- Tek zıplama doğrudan ihlal sayılmaz; kontrol birkaç ardışık sunucu tikinde aynı hareket örüntüsünü arar.
- Yaratıcı/uçuş, spectator, su, merdiven/sarmaşık, araç ve levitation gibi meşru hareket durumları kontrol dışında tutulur.
- Spider sinyalleri operatörlere özel tıklanabilir inceleme bildirimi gönderir.

## Elytra + havai fişek ve Timer kontrolleri

- GrimAC, vanilla Elytra roket ivmesini fizik tabanlı tahmin eden **2.3.75-2771209** düzeltmesiyle paketlenir. Sabit ve yapay bir blok/s sınırı koyulmaz; normal 1.21.4 uçuşu, iniş ivmesi ve meşru havai fişek itişi korunur.
- Önceki 2.3.74 paketi, Elytra/havai fişek hareket tahminindeki bu düzeltmeyi içermiyordu.
- Timer denetimi GrimAC'in yerleşik **TimerA / TickTimer** kontrolleriyle yapılır. Gecikme telafisi varsayılan 120 ms olarak bırakılır; sadece paket sayısına göre sert bir 20 paket/s sınırı uygulanmaz.
- Timer ve Elytra/Simulation bayrakları BaranAC inceleme sayacına ve çevrimiçi operatörlere özel tıklanabilir uyarıya aktarılır.
- Upstream Elytra düzeltmesi: https://github.com/GrimAnticheat/Grim/commit/27712090a6fee4bb9a7411b46b4c28e3dff62854

## Speed / NoSlow ve operatör uyarıları

- Speed hilesi, GrimAC'in hareket tahmini / Simulation kontrolü tarafından değerlendirilir.
- NoSlow, GrimAC'in ayrı NoSlow hareket kontrolü tarafından değerlendirilir.
- BaranAC, başarılı GrimAC kontrol bayraklarını inceleme kaydına aktarır. GrimAC'in kontrol motorunu veya eşiklerini değiştirmez.
- Tespit oluştuğunda her çevrimiçi operatöre ayrı özel oyun içi mesaj gider; bu genel sohbet yayını değildir.
- Mesajdaki **Işınlan ve incele** bağlantısı /baranac inspect <oyuncu> komutunu çalıştırır, operatörü oyuncuya ışınlar ve inceleme panelini açar.
- /baranac status çıktısı hem GrimAC ana modülünün hem de 1.21.4 Fabric çalışma modülünün yüklü olup olmadığını gösterir.


BaranAC is a server-side Fabric anti-cheat distribution. The current alpha targets **Minecraft Java 1.21.4**, Java 21+, and Fabric Loader. It packages GrimAC, Fabric API and BaranAC-native checks into one installable JAR.

## Included engines

- **GrimAC Fabric 2.3.75-2771209**: movement simulation engine. The pinned Modrinth Fabric artifact includes vanilla Elytra rocket-boost prediction instead of the permissive uncertainty-box approximation. The build verifies the published SHA-512.
- **BaranAC-native interaction checks**: conservative BlockReach and Scaffold review signals built on Fabric's server-side block-use callback; no additional packet listener or Mixin is installed for these checks.
- Uploaded Matrix, Vulcan, Spartan, Axyron and BloodAC projects informed independent signal design (rotation/target history, interaction range, hit-angle and evidence-window concepts). Their Bukkit/Paper APIs, deobfuscated code and unlicensed assets are not copied into the Fabric JAR.
- **BaranAC telemetry**: supplementary attack-rate/timing and suspicious rapid-target-switch signals for KillAura and AutoClicker review. These are heuristic alerts, not proof of cheating.
- Fabric API is nested. Fabric Loader is still required on the server.

## Offline-mode / cracked-client compatibility

BaranAC can run on a Fabric server configured for either authenticated accounts (`online-mode=true`) or offline-mode clients (`online-mode=false`). Players do not need to install BaranAC on their own clients.

**Installing BaranAC does not automatically change the server's authentication setting.** BaranAC intentionally does not rewrite `server.properties` to disable account authentication without the server owner's explicit action.

To intentionally allow offline-mode clients, the server owner must:
1. Stop the server and make a backup of `server.properties`.
2. Open `server.properties` and set `online-mode=false`.
3. Start the server again.

This setting is read when the server starts, so a restart is required. With offline mode enabled, Minecraft account sessions are not authenticated by Mojang/Microsoft. A player may be able to join while claiming another player's username. Do not treat offline-mode usernames or UUIDs as verified identities. Protect operator access and use a suitable login/authentication system or an authenticated proxy setup. BaranAC is an anti-cheat, not an account-authentication or login plugin.

For public servers, keep `online-mode=true` unless you have deliberately configured a secure authentication arrangement for offline-mode access.

## Engine separation

GrimAC is the only bundled external anti-cheat engine. PandaAC was removed from the distribution because its network and movement Mixin surface overlaps with GrimAC's packet processing and BaranAC's own packet/Anti-Xray hooks. Its useful Reach/WallHit/HitAngle coverage is represented by separate native BaranAC review checks rather than a second full packet engine.

The native interaction checks use Fabric callbacks and never cancel a player's action, alter movement, or apply a punishment. Their purpose is to record repeated evidence for staff review. The build does **not** overwrite the server's Grim configuration automatically.

## Admin menu and commands

Use `/baranac menu` to open the server-side inventory menu. Operator-only menu actions include:

- Check whether GrimAC loaded and native BaranAC checks are registered.
- Create a player-shaped, stationary BaranAC fake-player test target.
- Preview the clickable operator alert without creating a real violation.
- Toggle the optional automatic-ban threshold.
- Inspect the most recently flagged player.

Commands:

- `/baranac status`, `/baranac reload`, `/baranac menu`
- `/baranac inspect <player>`: teleports the operator to an online player and opens the review menu.
- `/baranac punish <player> <reason>`, `/baranac unban <player>`
- `/baranac autoban on|off`
- `/baranac npc spawn`: create or reposition the `BaranAC_Test` fake-player target beside the operator.
- `/baranac npc remove`: remove the test target from the operator's current world.

### Practice target behavior

The practice target is a Fabric `FakePlayer` entity based on `ServerPlayerEntity`, so it uses the player entity model and the normal server-side player hit/damage path. It stays stationary, has a high health ceiling and full knockback resistance. After each accepted damage event, its health is restored immediately; this lets staff test repeated hit handling without the target being destroyed by a single hit.

This is an internal server-side fake-player entity, not a real authenticated client connection or a genuine account joining the network. It does not need a Minecraft account and does not add a real client session.

### Staff alerts

A flagged player produces an operator-only message with a persistent counter, for example:

`[BaranAC] player KillAura modülü şüphesi 1X — incelemek için tıkla`

The clickable text runs `/baranac inspect <player>`, which teleports the operator to that player and opens the review/ban panel. `/baranac menu` also includes a test-alert preview that does not increment violation counts or trigger punishment.

## Punishments

Manual ban and pardon commands use the server's native ban list. Automatic banning defaults to **off**. It can be enabled using `/baranac autoban on` or the management menu. The default threshold is 14 total recorded signals and can be changed in `config/baranac.properties`. Because heuristic detections can be false positives, review evidence before enabling automatic punishments.

## Configuration

`config/baranac.properties` is created on first start:

```properties
enabled=true
combat.max-attacks-per-second=28
alerts.cooldown-ms=5000
punishment.auto-ban=false
punishment.auto-ban-violations=14
antixray.enabled=true
antixray.ores=true
antixray.containers=true
antixray.beds=true
```

Violation totals and a timestamped review log are stored under `config/baranac/`.

## Version support

This artifact is compiled for a **1.21.4 Fabric server runtime**. ViaVersion/ViaFabric protocol translation does not convert the server mod's compiled Minecraft API to every other server version. Other server runtimes need corresponding builds and tests. Client protocol support is not the same as server-runtime compatibility.

## Build

Requires JDK 21 and Gradle 8.12.1:

```bash
gradle --no-daemon clean build
```

The build pins and verifies GrimAC 2.3.75-2771209 and creates `build/libs/BaranAC-0.1.0-alpha.25.jar`.

## Sources not repackaged

The uploaded `VulcanSRC.zip`, `Matrix Deobf By Rextro Retal Project.zip`, `Spartan AntiCheat Src By RetalProject.zip`, `bloodsacbyrextro.zip`, `axyronac-2.0.0_project.rar`, `LightSirius.rar` and `Ocean_project.rar` were reviewed. Vulcan Flight A-F, Matrix movement checks and Spartan Elytra logic are tied to Bukkit/Spigot/PacketEvents or their own internal player trackers; they cannot be copied as-is into a Fabric mod. BaranAC's FlyMotionCheck is a Fabric-native implementation of server-side gravity consistency checks, not a verbatim copy of those sources. BloodAC's archive does not provide a compatible server-side Fly movement check. Source code from third-party archives is not bundled wholesale; platform-specific APIs and redistribution terms are respected.

Fragments AntiCheat is an optional client-and-server mod whitelist system, not a server-only add-on; it requires players to install the client component. Defixus/PointZero and other ARR/proprietary modules are not repackaged.

## License and attribution

- BaranAC integration code: GPL-3.0-only.
- GrimAC: GPL-3.0; source and notices: https://github.com/GrimAnticheat/Grim
- Fabric API: Apache-2.0; source: https://github.com/FabricMC/fabric

No live dedicated-server runtime test has been claimed. GitHub Actions verifies compilation and packaging; an actual server interaction test is still required.


## Native interaction review checks

- BlockReach records repeated block-use hit points that exceed the player's server-side interaction range plus a conservative tolerance. It requires multiple samples in a rolling window.
- Scaffold review records repeated block placements while moving where the server-observed view direction is substantially misaligned with the reported block hit point. It requires a high ratio across several placements.
- These checks are review-only. They never cancel placement packets, roll back blocks, setback players or auto-ban. They are independently switchable in `config/baranac.properties` via `checks.block-reach.enabled` and `checks.scaffold.enabled`.
- One shared per-player staff-alert cooldown reduces duplicate BaranAC messages when different checks report close together.
