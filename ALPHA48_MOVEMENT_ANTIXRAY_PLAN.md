# Alpha.49 Timer and movement hardening plan

## Goal
Harden the movement paths demonstrated in the NevaWare clip and improve Anti-Xray without introducing broad exemptions or automatic punishment.

## Confirmed project findings
- Alpha.47 is the current successful baseline (15 suites / 91 tests / 0 failures).
- The built JAR contains dedicated NoSlow, NoWeb, vertical movement, packet prediction, and Anti-Xray components.
- NoSlow currently uses active server item-use state; packet release/restart sequences are not separately measured.
- NoWeb uses a swept bounding box, but some multi-tick rebase paths can discard a cobweb-crossing sample.
- Anti-Xray deliberately fails open when an adjacent chunk is unloaded; this can expose ore at chunk borders.
- The clip shows the NevaWare movement menu including Flight, Phase, Speed, NoSlow, and Xray. It does not prove which module was enabled during the movement sequence.

## Implementation milestones
1. Add server-side NoSlow release/restart telemetry; require repeated cycles plus sustained accepted movement before emitting review evidence.
2. Preserve NoWeb crossing samples across long-but-bounded packet gaps, and tighten single-packet transit evidence with regression tests.
3. Make Anti-Xray treat unloaded neighbouring chunks conservatively without loading them; add pure policy tests.
4. Review the existing Fly/Phase vertical and collision paths; retain server teleport exemptions and avoid relying on a client-supplied module label.
5. Update CI to build Alpha.48, run all tests, verify the server-only Fabric JAR and upload the artifact.
6. Review the diff and report live-server testing as not run unless an actual 1.21.4 test server is available.

## Acceptance criteria
- Normal item use, ordinary shield taps, normal cobweb entry/exit, legitimate flight permissions, and server teleports do not generate NoSlow/NoWeb/Fly false positives in policy tests.
- Repeated release/restart use sequences combined with sustained movement can produce a low-confidence NoSlow review signal; it is not an automatic ban or setback.
- Cobweb crossings are not silently discarded by the predictor's packet-gap rebase.
- Unknown adjacent chunk state does not reveal a target ore in Anti-Xray masking.
- Gradle build, tests, JAR integrity, metadata, and mixin registration all pass.

## Risks / limitations
- Packet telemetry cannot prove client intent on its own; NoSlow evidence requires repeated movement correlation and remains review-only.
- Anti-Xray chunk masking cannot hide ores already exposed to air/caves; that is expected behavior for this masking strategy.
- Live NevaWare testing and server performance/false-positive testing are still required.


## Alpha.49 Timer hardening addendum
- Existing Timer sampling used a 43.5 ms mean interval and a strict 0.30 coefficient-of-variation cap. That rejected sustained fast movement packets when network batching introduced moderate jitter.
- Timer evidence now uses a 47.0 ms mean interval and 0.65 CV ceiling over the existing sustained 36-packet / 1.35-second window. A 20 TPS baseline remains below threshold; regression tests cover 22+ packet/s, jittered fast traffic, ordinary-rate jitter, and short bursts.
- Look-only movement packets are excluded so camera movement cannot create Timer evidence.
- Timer classification weight is raised to 1.35 so two independent sustained windows can satisfy the unified movement evidence threshold.
- This is detection evidence only; no Timer-specific auto-ban or setback was added.
