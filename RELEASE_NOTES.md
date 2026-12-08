## BaranAC 0.1.0-alpha.20

- Keeps the Fabric-native FlyMotionCheck for survival flight patterns.
- Uses one Gradle version property for the mod metadata and all archive names.
- Adds a build-time release verification that checks both the remapped JAR filename and the embedded fabric.mod.json version; a mismatch fails the build.
- Retains vanilla-gravity prediction, sustained-hover and unsupported-ascent checks with movement exemptions.
- Retains GrimAC 2.3.75-2771209 firework/Elytra prediction and Timer checks.

Validation: GitHub Actions must pass the new release-version verification. Live Minecraft 1.21.4 server tests are still required for Fly false positives and movement edge cases.
