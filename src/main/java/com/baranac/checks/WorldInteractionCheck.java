package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabric-native, review-only block interaction checks.
 *
 * The callback does not cancel placement or mutate packets. It samples block-use
 * context and reports only repeated anomalies to staff.
 */
public final class WorldInteractionCheck {
    private static final long WINDOW_NANOS = 5_000_000_000L;
    private static final long FLAG_COOLDOWN_NANOS = 10_000_000_000L;
    private static final long FAST_PLACE_WINDOW_NANOS = 1_500_000_000L;
    private static final long FAST_PLACE_COOLDOWN_NANOS = 2_500_000_000L;
    private static final double REACH_TOLERANCE = 0.75D;
    private static final double SCAFFOLD_ANGLE_DEGREES = 52.0D;
    private static final double MIN_HORIZONTAL_SPEED = 0.12D;

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private WorldInteractionCheck() {}

    public static void register() {
        UseBlockCallback.EVENT.register(WorldInteractionCheck::onUseBlock);
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand,
                                           BlockHitResult hitResult) {
        if (!(world instanceof ServerWorld)
                || !(player instanceof ServerPlayerEntity serverPlayer)
                || !isEligible(player)
                || (!BaranConfig.isBlockReachCheckEnabled() && !BaranConfig.isScaffoldCheckEnabled()
                && !BaranConfig.isFastPlaceCheckEnabled())) {
            return ActionResult.PASS;
        }

        ItemStack held = player.getStackInHand(hand);
        if (!(held.getItem() instanceof BlockItem)) return ActionResult.PASS;

        Vec3d eye = player.getEyePos();
        Vec3d hit = hitResult.getPos();
        double distance = eye.distanceTo(hit);
        double permittedReach = player.getBlockInteractionRange();
        Vec3d velocity = player.getVelocity();
        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);

        Vec3d toHit = hit.subtract(eye);
        double angleError = 0.0D;
        if (toHit.lengthSquared() > 1.0E-8D) {
            double dot = player.getRotationVec(1.0F).normalize().dotProduct(toHit.normalize());
            angleError = Math.toDegrees(Math.acos(Math.max(-1.0D, Math.min(1.0D, dot))));
        }

        long now = System.nanoTime();
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
        boolean blockReachFlag = false;
        boolean scaffoldFlag = false;
        boolean fastPlaceFlag = false;
        String reachEvidence = "";
        String scaffoldEvidence = "";
        String fastPlaceEvidence = "";

        synchronized (state) {
            if (BaranConfig.isBlockReachCheckEnabled()) {
                state.reachSamples.addLast(new Sample(now, distance > permittedReach + REACH_TOLERANCE));
                trim(state.reachSamples, now, 5);
                long overRange = state.reachSamples.stream().filter(Sample::anomalous).count();
                if (state.reachSamples.size() >= 5 && overRange >= 3
                        && now - state.lastReachFlagAt >= FLAG_COOLDOWN_NANOS) {
                    blockReachFlag = true;
                    state.lastReachFlagAt = now;
                    state.reachSamples.clear();
                    reachEvidence = String.format(java.util.Locale.ROOT,
                            "block-use range: %.2f > allowed %.2f (+%.2f buffer); repeated samples=%d",
                            distance, permittedReach, REACH_TOLERANCE, overRange);
                }
            }

            if (BaranConfig.isFastPlaceCheckEnabled()) {
                state.placementTimes.addLast(now);
                while (!state.placementTimes.isEmpty()
                        && now - state.placementTimes.peekFirst() > FAST_PLACE_WINDOW_NANOS) {
                    state.placementTimes.removeFirst();
                }
                if (state.placementTimes.size() >= 18
                        && now - state.lastFastPlaceFlagAt >= FAST_PLACE_COOLDOWN_NANOS) {
                    state.lastFastPlaceFlagAt = now;
                    fastPlaceFlag = true;
                    fastPlaceEvidence = String.format(java.util.Locale.ROOT,
                            "accepted block-item use cadence=%d/1500ms; staff-review threshold=18",
                            state.placementTimes.size());
                }
            }

            if (BaranConfig.isScaffoldCheckEnabled() && horizontalSpeed >= MIN_HORIZONTAL_SPEED) {
                boolean offAngle = angleError >= SCAFFOLD_ANGLE_DEGREES;
                state.placementSamples.addLast(new Sample(now, offAngle));
                trim(state.placementSamples, now, 10);
                long offAnglePlacements = state.placementSamples.stream().filter(Sample::anomalous).count();
                if (state.placementSamples.size() >= 8 && offAnglePlacements >= 6
                        && now - state.lastScaffoldFlagAt >= FLAG_COOLDOWN_NANOS) {
                    scaffoldFlag = true;
                    state.lastScaffoldFlagAt = now;
                    state.placementSamples.clear();
                    scaffoldEvidence = String.format(java.util.Locale.ROOT,
                            "moving block placements: off-view-angle=%d/%d, last-angle=%.1f°, speed=%.3f",
                            offAnglePlacements, 8, angleError, horizontalSpeed);
                }
            }
        }

        if (blockReachFlag) {
            PlayerViolationService.flag(serverPlayer, "BlockReach", reachEvidence);
        }
        if (scaffoldFlag) {
            PlayerViolationService.flag(serverPlayer, "Scaffold", scaffoldEvidence);
        }
        if (fastPlaceFlag) {
            PlayerViolationService.flag(serverPlayer, "FastPlace", fastPlaceEvidence);
        }
        return ActionResult.PASS;
    }

    private static boolean isEligible(PlayerEntity player) {
        return BaranConfig.isEnabled()
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.hasVehicle()
                && !player.isSleeping();
    }

    private static void trim(ArrayDeque<Sample> samples, long now, int maxSamples) {
        while (!samples.isEmpty()
                && (now - samples.peekFirst().time > WINDOW_NANOS || samples.size() > maxSamples)) {
            samples.removeFirst();
        }
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private record Sample(long time, boolean anomalous) {}

    private static final class State {
        private final ArrayDeque<Sample> reachSamples = new ArrayDeque<>();
        private final ArrayDeque<Sample> placementSamples = new ArrayDeque<>();
        private final ArrayDeque<Long> placementTimes = new ArrayDeque<>();
        private long lastReachFlagAt;
        private long lastScaffoldFlagAt;
        private long lastFastPlaceFlagAt;
    }
}
