## BaranAC 0.1.0-alpha.19

- Adds a Fabric-native FlyMotionCheck for survival flight patterns.
- Compares consecutive server-observed vertical movement samples against vanilla airborne gravity and drag.
- Detects sustained unsupported hovering and repeated upward movement inconsistent with ordinary gravity.
- Exempts creative/spectator/authorized flight, Elytra, water, climbing, vehicles, levitation and slow falling.
- Resets movement history after ground contact, large position corrections and disconnects.
- Reviewed the uploaded Vulcan, Matrix, Spartan and BloodAC archives; plugin-specific source was not copied wholesale. Their movement-check concepts were adapted to the Fabric server API.
- Keeps the existing GrimAC 2.3.75-2771209 firework/Elytra prediction and Timer checks.

Validation: GitHub Actions compilation and packaging are required. Live 1.21.4 server tests are still needed for hover, vertical flight, jump/knockback, Elytra, water and false-positive behavior.
