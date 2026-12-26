# NevaWare 1.7 — 172 modülün tek tek sunucu tespit değerlendirmesi

- Kaynak JAR SHA-256: `58603ad303d9dc38a01daf22eae1df34d63420ad8e8307f8f6d3899355054c30`
- İncelenenler: `features.modules` altındaki 172 doğrudan `Module` alt sınıfı. 449 modül paketi class dosyası, alt sınıflar/yardımcılar dahil ayrıca sınıf referanslarıyla tarandı.
- Yöntem: class hiyerarşisi, alan/metot imzaları, sabit havuzu ve `javap -c -p` bytecode çağrı izleri. Bu, statik bytecode incelemesidir; NevaWare kaynak kodu veya canlı oyun oturumu değildir.
- **Active**: ilgili sunucu davranışına doğrudan bir kontrol var.
- **Partial**: yalnızca dolaylı/bağlamsal sinyal var; modülün kullanıldığını tek başına kanıtlamaz.
- **Not server-detectable / limited**: davranış istemci içi veya vanilla ile ayırt edilemez.

| Kategori | Modül | Durum | İnceleme sonucu |
|---|---|---|---|
| Base | PlaceModule | Partial | Temel yerleştirme yardımcı sınıfı; etkisi blok etkileşim telemetrisiyle dolaylı görülür. |
| Client | AntiCrash | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | AntiPacketException | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | AntiServerAdd | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | AntiServerRP | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | ClickGui | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | ClientSettings | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | ClientSpoof | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Client | FastLatency | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Client | HudEditor | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | Media | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | NevaWareGui | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | Notifications | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | OptifineCapes | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | Rotations | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Client | SoundFX | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | UnHook | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Client | WayPoints | Not server-detectable / limited | İstemci tarafı özellik; sunucuya yansıyan etkisi varsa yalnızca o etki ölçülebilir. |
| Combat | AimAssist | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | AnchorMacro | Partial | Alpha.46 çapa etkileşimi kadansı; destekleyici kanıt. |
| Combat | AntiBot | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | AttackAura | Active | Kabul edilen saldırılar, rotasyon ve hedef dizisi sinyalleri. |
| Combat | AutoAnchor | Partial | Alpha.46 çapa etkileşimi kadansı + blok etkileşim sinyalleri; destekleyici kanıt. |
| Combat | AutoCrystal | Partial | Alpha.46 kabul edilmiş kristal tüketim kadansı + combat sinyalleri; destekleyici kanıt. |
| Combat | AutoExp | Partial | Alpha.46 XP şişesi tüketim kadansı; destekleyici kanıt. |
| Combat | AutoGApple | Not server-detectable / limited | Mevcut sunucu sinyalleri bu modülün niyetini kesin olarak ayırmıyor. |
| Combat | AutoHitCrystal | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | AutoPotion | Partial | Alpha.46 sıçrama/kalıcılık iksiri tüketim kadansı; destekleyici kanıt. |
| Combat | AutoShield | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | AutoTotem | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | AutoWTap | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | Breaker | Active | Sunucu tarafından kabul edilen kazı eylemleri. |
| Combat | Burrow | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | Criticals | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | HitBox | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | HitWeb | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | HoleFill | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | HoverTotem | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | LegitCrystal | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | LegitTrap | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | LegitWeb | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | MaceSwap | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | PearlCatch | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | PistonAura | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | PlayerCatch | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | Reach | Active | Kabul edilen saldırı/etkileşim hitbox mesafesi kontrolleri. |
| Combat | SafeAnchor | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | SelfBow | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | ShieldBreak | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | StunSlam | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | TargetStrafe | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Combat | TriggerBot | Active | Saldırı kadansı ve hedef/rotasyon korelasyonu. |
| Misc | AutoGear | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | AutoRelog | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | ChatUtils | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | ChestStealer | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | ConfigEditor | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | ExtraTab | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | FakePlayer | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | ItemScroller | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | ItemSwapFix | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | KillMessage | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | MiddleClick | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | NameProtect | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | NoCommentExploit | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Misc | Nuker | Active | Kabul edilen blok kırma hızı ve aynı-tick alan örüntüsü. |
| Misc | Optimizer | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | PingSpoof | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Misc | ServerHelper | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | TotemPopCounter | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | Tracker | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Misc | VisualRange | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Movement | AntiWeb | Active | Sunucu hareket fiziği ve cobweb swept-volume kontrolü. |
| Movement | AuraClicker | Active | Doğrudan sunucu tarafı davranış sinyali mevcut. |
| Movement | AutoSprint | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | Blink | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | BoatFly | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | ElytraMotion | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | ElytraPlus | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | ElytraRecast | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | ElytraTarget | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | EntityControl | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | Flight | Active | GrimAC ve yerel hareket fiziği. |
| Movement | GuiMove | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | Jesus | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | NoFall | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | NoPush | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | NoSlow | Active | GrimAC ve hareket yavaşlama fiziği. |
| Movement | NoWaterCollision | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | Phase | Active | GrimAC ve blok çarpışma/penetrasyon kontrolleri. |
| Movement | SafeWalk | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | Scaffold | Active | Blok yerleştirme geometrisi ve kadansı. |
| Movement | Speed | Active | GrimAC ve yerel hareket tahmini. |
| Movement | Step | Active | Doğrudan sunucu tarafı davranış sinyali mevcut. |
| Movement | Strafe | Active | Doğrudan sunucu tarafı davranış sinyali mevcut. |
| Movement | SuperFirework | Partial | Alpha.46 havai fişek tüketim kadansı; destekleyici kanıt. |
| Movement | Timer | Active | Hareket paketi kadansı ve GrimAC. |
| Movement | TridentBoost | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Movement | Velocity | Active | Knockback yanıtı ve GrimAC. |
| Movement | WaterSpeed | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | AirStuck | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | AntiAFK | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Player | AntiBallPlace | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | AutoArmor | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Player | AutoRespawn | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Player | AutoTool | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Player | ElytraHelper | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | ElytraSwap | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | FastUse | Partial | Alpha.46 anlık tüketilen eşya türlerinde kısmi kapsama; yiyecek kullanım süresi niyeti doğrudan ölçülmez. |
| Player | HandNoClip | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | InventoryCleaner | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Player | NoEntityTrace | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | NoInteract | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | PortalInventory | Partial | Dolaylı/bağlamsal sinyal mevcut; tek başına modül kullanımı kanıtı değil. |
| Player | SpeedMine | Active | Kabul edilen kazı telemetrisi; modül niyetini tek başına kanıtlamaz. |
| Player | ViewLock | Not server-detectable / limited | Yasal vanilla eylemlerle çakışan envanter/istemci otomasyonu; eylem niyeti güvenilir biçimde ayrılamaz. |
| Render | AmethystESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Animations | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | AspectRatio | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | BlockESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | BlockOutline | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Cape | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Chams | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ChatAnimationModule | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ChatKiller | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ChunkAnim | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | CustomCrosshair | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | CustomFog | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | CustomSkin | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | CustomSky | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | FOV | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Footsteps | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | FreeCam | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | FreeLook | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Fullbright | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | HandOutline | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Hands | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | HitBubbles | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | HitColor | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | InventoryAnimation | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ItemESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ItemPhysics | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | JumpCircle | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | KelpESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Models | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | MotionBlur | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | NameTags | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | NoBob | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | NoCameraClip | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | NoRender | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Particles | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | PlayerVisuals | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | PopGhost | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | RotatedDeepslateESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Scoreboard | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Shaders | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | SoundESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | StorageEsp | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | TabList | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | TargetESP | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | TimeChanger | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Tooltips | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | TotemAnimation | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Tracers | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Trails | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Vibrance | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | VietNamHat | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | ViewModel | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | Wings | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | WorldTweaks | Not server-detectable / limited | İstemci tarafı görüntü/arayüz özelliği; sunucu otoritatif verisinden doğrudan çıkarılamaz. |
| Render | XRay | Partial | Anti-Xray veri maskeleme ve görünmeyen cevher kazı kanıtı; tüm istemci içi görsel bilgiye erişim tespit edilemez. |

## Alpha.46 eklemesi
Alpha.46, yalnızca sunucu işlediği işlemden sonra eldeki eşya yığını gerçekten azalmış/değişmişse kristal, çapa şarjı, havai fişek, XP şişesi, iksir ve mermi türü eşya kullanımlarını sayar. Yüksek kadans sinyalleri birleşik kanıt motoruna düşük güvenli destek olarak gönderilir; tek başına otomatik ceza değildir.

## Açıkça tespit edilemeyenler
- ESP, Chams, Fullbright, FreeCam'in yerel kamera kısmı, shader, cape, wings, HUD ve diğer salt render/arayüz özellikleri sunucuya davranış göndermedikçe doğrudan tespit edilemez.
- AutoArmor, AutoTool, ChestStealer, ItemScroller, InventoryCleaner ve benzeri yasal slot işlemlerinden otomasyon niyeti güvenilir biçimde çıkarılamaz. Ham tıklama hızı ban kanıtı yapılmamalıdır.
- AutoGApple ve yiyecek tüketimi gibi uzun süreli kullanım akışları Alpha.46 anlık eşya tüketim telemetrisinin kapsamına girmez.
- Bu rapor bir modülün tüm ayar kombinasyonlarını canlı olarak çalıştırdığını kanıtlamaz. Her tespit türü için normal oyuncu ve NevaWare ile gerçek 1.21.4 sunucu testi gerekir.
