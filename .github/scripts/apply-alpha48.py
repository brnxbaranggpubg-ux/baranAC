from pathlib import Path

def replace_once(path: str, old: str, new: str) -> None:
    file = Path(path)
    source = file.read_text(encoding="utf-8")
    if new in source:
        print(f"Already applied: {path}")
        return
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one anchor in {path}, found {count}: {old[:90]!r}")
    file.write_text(source.replace(old, new, 1), encoding="utf-8")
    print(f"Applied Alpha.48 update: {path}")

# Cobweb policy: lower the one-packet transit allowance and estimate time to exit.
web_policy = Path("src/main/java/com/baranac/checks/NoWebEvidencePolicy.java")
source = web_policy.read_text(encoding="utf-8")
source = source.replace(
    "Math.max(0.0D, predictedHorizontalDistance) * 0.75D",
    "Math.max(0.0D, predictedHorizontalDistance) * 0.62D",
    1
)
if "static int estimateExitTicks(" not in source:
    pos = source.rfind("}")
    if pos < 0:
        raise SystemExit("NoWebEvidencePolicy class closing brace missing")
    helper = """
    /**
     * Estimates the remaining ticks to leave the currently intersected web
     * volume from the server-observed post-collision velocity.
     */
    static int estimateExitTicks(double distanceToExit, double serverSpeed) {
        if (!Double.isFinite(distanceToExit)) return 1200;
        double distance = Math.max(0.0D, distanceToExit);
        if (distance <= 1.0E-6D) return 1;
        double speed = Double.isFinite(serverSpeed) ? Math.max(0.0D, serverSpeed) : 0.0D;
        if (speed <= 1.0E-6D) return 1200;
        speed = Math.max(0.01D, speed);
        return Math.max(1, Math.min(1200, (int) Math.ceil(distance / speed)));
    }

"""
    source = source[:pos] + helper + source[pos:]
web_policy.write_text(source, encoding="utf-8")

engine_path = Path("src/main/java/com/baranac/checks/MovementPredictionEngine.java")
engine = engine_path.read_text(encoding="utf-8")

# Any actual swept cobweb contact belongs to the NoWeb model, not the
# general Speed model. This also covers a one-packet transit where neither
# endpoint remains inside the web.
inside_old = """            boolean insideCobweb = currentInsideCobweb || previousInsideCobweb
                    || (callbackCobwebContact && sweptAcrossCobweb)
                    || (sweptAcrossCobweb && extremeCobwebTraversal);"""
inside_new = """            boolean insideCobweb = currentInsideCobweb || previousInsideCobweb
                    || (callbackCobwebContact && sweptAcrossCobweb)
                    || sweptAcrossCobweb;"""
if inside_new not in engine:
    if engine.count(inside_old) != 1:
        raise SystemExit("Could not locate cobweb contact classification")
    engine = engine.replace(inside_old, inside_new, 1)

# Compute a geometric remaining distance while the player box overlaps web.
anchor = "            boolean noWebOutlier = NoWebEvidencePolicy.shouldFlag("
if "expectedCobwebExitTicks" not in engine:
    if engine.count(anchor) != 1:
        raise SystemExit("NoWeb policy call anchor missing")
    estimate = """            int expectedCobwebExitTicks = insideCobweb
                    ? NoWebEvidencePolicy.estimateExitTicks(
                            estimateCobwebExitDistance(world,
                                    currentInsideCobweb ? currentBox : previousBox,
                                    player, currentInput),
                            player.getVelocity().length())
                    : 0;
"""
    engine = engine.replace(anchor, estimate + anchor, 1)

wall_anchor = "            boolean wallContact = player.horizontalCollision"
if "estimated-exit-ticks=" not in engine:
    if engine.count(wall_anchor) != 1:
        raise SystemExit("NoWeb evidence insertion anchor missing")
    engine = engine.replace(
        wall_anchor,
        """            if (!noWebEvidence.isEmpty()) {
                noWebEvidence += "; estimated-exit-ticks=" + expectedCobwebExitTicks;
            }

""" + wall_anchor,
        1
    )

helper_anchor = "    private static void applySetback(ServerPlayerEntity player, Vec3d position) {"
if "private static double estimateCobwebExitDistance(" not in engine:
    helper = """    private static double estimateCobwebExitDistance(
            ServerWorld world, Box box, ServerPlayerEntity player, PlayerInput input) {
        Vec3d direction = player.getVelocity();
        if (direction.lengthSquared() < 1.0E-8D) {
            direction = MovementPhysicsModel.inputDirection(input, player.getYaw());
        }
        if (direction.lengthSquared() < 1.0E-8D) return Double.POSITIVE_INFINITY;
        direction = direction.normalize();

        double halfWidth = (box.maxX - box.minX) * 0.5D;
        double height = box.maxY - box.minY;
        Vec3d origin = new Vec3d((box.minX + box.maxX) * 0.5D, box.minY,
                (box.minZ + box.maxZ) * 0.5D);
        int minX = MathHelper.floor(box.minX + 1.0E-5D);
        int minY = MathHelper.floor(box.minY + 1.0E-5D);
        int minZ = MathHelper.floor(box.minZ + 1.0E-5D);
        int maxX = MathHelper.floor(box.maxX - 1.0E-5D);
        int maxY = MathHelper.floor(box.maxY - 1.0E-5D);
        int maxZ = MathHelper.floor(box.maxZ - 1.0E-5D);
        double farthestExit = 0.0D;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (!world.getBlockState(new BlockPos(x, y, z)).isOf(Blocks.COBWEB)) continue;
                    double blockMinX = x - halfWidth;
                    double blockMaxX = x + 1.0D + halfWidth;
                    double blockMinY = y - height;
                    double blockMaxY = y + 1.0D;
                    double blockMinZ = z - halfWidth;
                    double blockMaxZ = z + 1.0D + halfWidth;

                    double tx = direction.x > 1.0E-8D
                            ? (blockMaxX - origin.x) / direction.x
                            : direction.x < -1.0E-8D
                            ? (blockMinX - origin.x) / direction.x : Double.POSITIVE_INFINITY;
                    double ty = direction.y > 1.0E-8D
                            ? (blockMaxY - origin.y) / direction.y
                            : direction.y < -1.0E-8D
                            ? (blockMinY - origin.y) / direction.y : Double.POSITIVE_INFINITY;
                    double tz = direction.z > 1.0E-8D
                            ? (blockMaxZ - origin.z) / direction.z
                            : direction.z < -1.0E-8D
                            ? (blockMinZ - origin.z) / direction.z : Double.POSITIVE_INFINITY;
                    double exit = Math.min(tx, Math.min(ty, tz));
                    if (Double.isFinite(exit) && exit >= 0.0D) {
                        farthestExit = Math.max(farthestExit, exit);
                    }
                }
            }
        }
        return farthestExit;
    }

"""
    if engine.count(helper_anchor) != 1:
        raise SystemExit("Could not locate MovementPredictionEngine helper insertion point")
    engine = engine.replace(helper_anchor, helper + helper_anchor, 1)

engine_path.write_text(engine, encoding="utf-8")
print("Alpha.48 NoWeb crossing and exit-time changes applied.")

# Add packet-level release/restart correlation for NoSlow bypass modes.
mixin_path = Path("src/main/java/com/baranac/mixin/ServerPlayNetworkHandlerMixin.java")
mixin = mixin_path.read_text(encoding="utf-8")
if "baranac$recordNoSlowRelease" not in mixin:
    close = mixin.rfind("}")
    if close < 0:
        raise SystemExit("ServerPlayNetworkHandlerMixin closing brace missing")
    injections = """
    @org.spongepowered.asm.mixin.injection.Inject(
            method = "onPlayerAction", at = @org.spongepowered.asm.mixin.injection.At("HEAD"))
    private void baranac$recordNoSlowRelease(
            net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket packet,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (packet.getAction()
                == net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action.RELEASE_USE_ITEM) {
            com.baranac.checks.NoSlowPacketCheck.recordRelease(player);
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "onPlayerInteractItem", at = @org.spongepowered.asm.mixin.injection.At("TAIL"))
    private void baranac$recordNoSlowStart(
            net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket packet,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.baranac.checks.NoSlowPacketCheck.recordStart(player);
    }

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "onPlayerMove", at = @org.spongepowered.asm.mixin.injection.At("TAIL"))
    private void baranac$recordNoSlowMovement(
            net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket packet,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (packet.changesPosition()) {
            com.baranac.checks.NoSlowPacketCheck.recordMovement(player);
        }
    }
"""
    mixin = mixin[:close] + injections + mixin[close:]
    mixin_path.write_text(mixin, encoding="utf-8")

print("Alpha.48 NoSlow packet telemetry mixins applied.")

# Close the small positive vertical-drift band between hover and ascent.
# The residual is still compared with vanilla gravity, so a normal jump arc
# following its expected trajectory remains below the evidence threshold.
vertical_policy_path = Path("src/main/java/com/baranac/checks/VerticalMovementPolicy.java")
vertical_policy = vertical_policy_path.read_text(encoding="utf-8")
import re

def replace_vertical_method(source: str, name: str, replacement: str) -> str:
    pattern = re.compile(
        r"    static boolean " + re.escape(name)
        + r"\\s*\\([^)]*\\)\\s*\\{.*?^    \\}",
        re.MULTILINE | re.DOTALL
    )
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise SystemExit(f"Expected one VerticalMovementPolicy.{name} method, found {len(matches)}")
    return source[:matches[0].start()] + replacement + source[matches[0].end():]

hover_method = """    static boolean hover(int airTicks, double observedDelta, double previousDelta) {
        if (airTicks < 5) return false;
        if (observedDelta < -0.02D || observedDelta > 0.08D) return false;
        return Math.abs(observedDelta - predictedDelta(previousDelta)) >= 0.065D;
    }"""
ascent_method = """    static boolean ascent(int airTicks, double observedDelta, double previousDelta) {
        if (airTicks < 5) return false;
        if (observedDelta <= 0.025D || previousDelta <= 0.025D) return false;
        return Math.abs(observedDelta - predictedDelta(previousDelta)) >= 0.065D;
    }"""
if "observedDelta > 0.08D" not in vertical_policy:
    vertical_policy = replace_vertical_method(vertical_policy, "hover", hover_method)
if "observedDelta <= 0.025D" not in vertical_policy:
    vertical_policy = replace_vertical_method(vertical_policy, "ascent", ascent_method)
vertical_policy_path.write_text(vertical_policy, encoding="utf-8")
print("Alpha.48 Fly vertical-drift band closed.")
