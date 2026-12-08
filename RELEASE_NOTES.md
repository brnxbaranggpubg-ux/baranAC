## BaranAC 0.1.0-alpha.9

Fabric 1.21.4 distribution build.

- Embeds the official GrimAC Fabric 2.3.74 artifact as a nested mod after SHA-512 verification.
- Embeds Fabric API so the server admin only installs one BaranAC JAR (Fabric Loader remains required).
- Adds operator commands: `/baranac status` and `/baranac reload`.
- Adds conservative, alert-only combat-rate telemetry.
- Sets Mixin compatibility metadata to Java 21.

This is an alpha build. The Gradle build and artifact packaging passed in GitHub Actions, but the mod has not yet been validated in a live dedicated-server session. Review all alerts manually; no automatic punishments are performed.
