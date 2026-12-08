## BaranAC 0.1.0-alpha.15

- Replaces the fragile ArmorStand marker with a player-shaped Fabric FakePlayer practice target.
- Routes hits through the normal ServerPlayerEntity damage path, then restores health after accepted hits so repeated testing does not destroy the target.
- Gives the target a 1,024 health ceiling and full knockback resistance without equipping armor.
- Adds `/baranac npc remove`; repeated `/baranac npc spawn` calls reposition and heal the existing target.
- Updates the management menu and README with the new fake-player behavior and its server-side-only nature.

Alpha status: GitHub Actions verifies compilation and packaging. A live dedicated-server runtime test is still required. The practice target is an internal server-side fake-player entity, not a real authenticated client connection.
