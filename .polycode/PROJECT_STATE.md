# BaranAC Alpha.49 Timer / movement checkpoint

- Repository: brnxbaranggpubg-ux/baranAC
- Branch: polycode/movement-antixray-alpha48-20261227
- Base branch: polycode/speed-bunnyhop-fix-alpha47-20261227
- Target: Minecraft 1.21.4 / Fabric / Java 21
- Build: Gradle 8.12.1
- Planned version: 0.1.0-alpha.49
- Current feature commit: 44c2422645235c1875defd4a242ae65b1e7640c823d088235d56327824edfa4b
- Alpha.48 baseline CI run: 52039759128 (success; 99 tests passed before Timer changes)
- Alpha.48 artifact: baranac-alpha48-jar (12,493,605 bytes; SHA-256 digest recorded by GitHub Actions)
- Live server testing: not run
- Auto-ban: disabled
- Main branch and GitHub Releases: unchanged

## Alpha.49 Timer changes
- Timer mean packet interval ceiling widened from 43.5 ms to 47.0 ms; interval CV ceiling widened from 0.30 to 0.65 to tolerate sustained fast packet streams with moderate network jitter.
- Position-bearing movement packets only; look-only packets excluded.
- Timer classification evidence weight raised to 1.35 so two independent sustained windows can pass the unified movement repeat threshold.
- Timer regression tests cover vanilla 20 TPS, sustained 22+ packets/s, jittered fast traffic, ordinary-rate jitter, and short bursts.
- Script: .github/scripts/apply-alpha49.py
- Workflow: .github/workflows/alpha43-build.yml (Alpha.49 build and test).

## Next
- Confirm the final branch head and Alpha.49 workflow result.
- Inspect test reports and retrieve the actual Alpha.49 JAR only after successful CI.
- Review package contents and record remaining live-server test limitations.
