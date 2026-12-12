package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Packet-driven, server-authoritative movement prediction for Minecraft 1.21.4.
 *
 * It consumes the server's processed PlayerInput and accepted player positions.
 * Client input is treated as intent only; movement is judged against the server's
 * live attributes, effects, block friction, collision state and world tick count.
 */
public final class MovementPredictionEngine {
    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();

    private static final int SPEED_SAMPLES_REQUIRED = 5;
    private static final int SPIDER_SAMPLES_REQUIRED = 4;
    private static final int NOWEB_SAMPLES_REQUIRED = 3;
    private static final long REPORT_COOLDOWN_NANOS = 1_200_000_000L;

    private MovementPredictionEngine() {}

    public static void recordInput(ServerPlayerEntity player, PlayerInput input) {
        if (player == null || input == null) return;
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());
        synchronized (state) {
            state.input = input;
            state.lastInputTick = player.getServerWorld().getTime();
        }
    }

    /** Called from the TAIL of the vanilla onPlayerMove handler, after validation. */
    public static void recordAcceptedMove(ServerPlayerEntity player) {
        if (player == null || !BaranConfig.isEnabled()) return;

        ServerWorld world = player.getServerWorld();
        Vec3d position = player.getPos();
        long tick = world.getTime();
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());

        boolean speedFlag = false;
        boolean spiderFlag = false;
        boolean noWebFlag = false;
        boolean setback = false;
        Vec3d setbackPosition = null;
        String speedEvidence = "";
        String spiderEvidence = "";
        String noWebEvidence = "";

        synchronized (state) {
            if (state.lastPosition == null || state.lastWorld != world) {
                state.reset(position, world, tick, player.getPlayerInput());
                return;
            }

            long tickDeltaLong = tick - state.lastTick;
            if (tickDeltaLong <= 0L) {
                // Multiple position packets can arrive during one server tick.
                // Keep the latest accepted position; evaluate their aggregate
                // displacement once the next world tick is reached.
                state.latestPosition = position;
                return;
            }

            if (tickDeltaLong > 20L || state.lastPosition.squaredDistanceTo(position) > 16.0D) {
                state.reset(position, world, tick, player.getPlayerInput());
                return;
            }

            int elapsedTicks = (int) tickDeltaLong;
            Vec3d delta = position.subtract(state.lastPosition);
            double horizontalDistance = Math.hypot(delta.x, delta.z);
            double verticalDelta = delta.y;

            state.lastPosition = position;
            state.latestPosition = position;
            state.lastTick = tick;

            if (!movementEligible(player)) {
                state.resetMotion(position, world, tick);
                return;
            }

            PlayerInput input = player.getPlayerInput();
            if (input != null) state.input = input;
            if (state.input == null) state.input = player.getPlayerInput();
            PlayerInput currentInput = state.input;

            boolean onGround = player.isOnGround();
            boolean wasOnGround = state.lastOnGround;
            boolean firstAirStep = !onGround && wasOnGround;
            boolean groundedForModel = onGround || (wasOnGround && elapsedTicks == 1);

            BlockPos supportPos = BlockPos.ofFloored(
                    player.getX(), player.getY() - 0.05D, player.getZ());
            var supportState = world.getBlockState(supportPos);
            double slipperiness = supportState.getBlock().getSlipperiness();

            double movementAttribute = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
            double baseMovementAttribute = player.getAttributeBaseValue(EntityAttributes.MOVEMENT_SPEED);
            boolean movementAttributeChanged = state.lastMovementAttribute > 0.0D
                    && Math.abs(movementAttribute - state.lastMovementAttribute) > 0.0005D;
            if (movementAttributeChanged) {
                double ratio = MovementPhysicsModel.clamp(
                        movementAttribute / state.lastMovementAttribute, 0.50D, 2.00D);
                state.predictedHorizontalSpeed *= ratio;
                state.attributeGraceTicks = 3;
                state.speedSamples = 0;
            }
            double sneakSpeedAttribute = player.getAttributeValue(EntityAttributes.SNEAKING_SPEED);

            boolean sprinting = player.isSprinting();
            boolean sneaking = player.isSneaking()
                    || currentInput != null && currentInput.sneak();
            double inputStrength = MovementPhysicsModel.inputStrength(currentInput);
            double itemUseMultiplier = player.isUsingItem() ? 0.20D : 1.0D;

            // Status effects are attribute modifiers in vanilla. Reading the
            // effective MOVEMENT_SPEED value automatically includes Speed,
            // Slowness and server-side /attribute modifiers without double-applying them.
            StatusEffectInstance speedEffect = player.getStatusEffect(StatusEffects.SPEED);
            StatusEffectInstance slownessEffect = player.getStatusEffect(StatusEffects.SLOWNESS);
            int speedAmplifier = speedEffect == null ? -1 : speedEffect.getAmplifier();
            int slownessAmplifier = slownessEffect == null ? -1 : slownessEffect.getAmplifier();
            double attributeMultiplier = baseMovementAttribute <= 0.0D
                    ? 1.0D : movementAttribute / baseMovementAttribute;

            double drag = MovementPhysicsModel.horizontalDrag(slipperiness, groundedForModel);
            double acceleration = MovementPhysicsModel.acceleration(
                    movementAttribute, inputStrength, sprinting, sneaking,
                    sneakSpeedAttribute, groundedForModel, slipperiness, itemUseMultiplier);
            MovementPhysicsModel.Prediction prediction = MovementPhysicsModel.simulate(
                    state.predictedHorizontalSpeed, drag, acceleration, elapsedTicks);

            int latencyMillis = player.networkHandler == null
                    ? 0 : Math.max(0, player.networkHandler.getLatency());
            double networkAllowance = Math.min(0.045D, latencyMillis / 1000.0D * 0.025D);
            double perTickAllowance = 0.045D + networkAllowance;
            double expectedDistance = prediction.distance() + perTickAllowance * elapsedTicks;

            boolean inWaterOrLava = player.isTouchingWater() || player.isInLava();
            boolean onSoulSurface = supportState.isOf(Blocks.SOUL_SAND)
                    || supportState.isOf(Blocks.SOUL_SOIL);
            int soulSpeedLevel = onSoulSurface
                    ? EnchantmentHelper.getEquipmentLevel(
                            player.getWorld().getRegistryManager()
                                    .getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT)
                                    .getEntry(Enchantments.SOUL_SPEED.getValue()).orElseThrow(), player)
                    : 0;
            double soulSpeedAllowance = soulSpeedLevel > 0 ? 1.0D + soulSpeedLevel * 0.22D : 1.0D;
            expectedDistance *= soulSpeedAllowance;

            boolean impulse = player.hurtTime > 0;
            if (impulse) state.impulseGraceTicks = 5;
            else state.impulseGraceTicks = Math.max(0, state.impulseGraceTicks - elapsedTicks);

            boolean speedModeSupported = !inWaterOrLava
                    && !player.isGliding()
                    && !player.isClimbing()
                    && !player.hasVehicle()
                    && !player.isSleeping()
                    && !player.getAbilities().allowFlying
                    && !player.isCreative()
                    && !player.isSpectator()
                    && !player.hasStatusEffect(StatusEffects.LEVITATION);
            boolean speedOutlier = BaranConfig.isSpeedCheckEnabled()
                    && speedModeSupported
                    && state.impulseGraceTicks == 0
                    && state.attributeGraceTicks == 0
                    && horizontalDistance > expectedDistance;

            state.speedSamples = speedOutlier
                    ? Math.min(32, state.speedSamples + 1)
                    : Math.max(0, state.speedSamples - 1);

            long now = System.nanoTime();
            if (state.speedSamples >= SPEED_SAMPLES_REQUIRED
                    && now - state.lastSpeedReport >= REPORT_COOLDOWN_NANOS) {
                state.lastSpeedReport = now;
                speedFlag = true;
                speedEvidence = String.format(java.util.Locale.ROOT,
                        "packet-physics speed excess; observed=%.4f blocks/%dt; predicted=%.4f; " +
                        "movement-attribute=%.4f/base=%.4f multiplier=%.3f; speed-effect=%d; " +
                        "slowness-effect=%d; sprint=%s; sneak=%s; input=%.3f; friction=%.3f; " +
                        "drag=%.3f; ping=%dms; samples=%d",
                        horizontalDistance, elapsedTicks, expectedDistance,
                        movementAttribute, baseMovementAttribute, attributeMultiplier,
                        speedAmplifier, slownessAmplifier, sprinting, sneaking,
                        inputStrength, slipperiness, drag, latencyMillis, state.speedSamples);
                state.speedSamples = 0;
            }

            boolean insideCobweb = BaranConfig.isNoWebCheckEnabled()
                    && intersectsCobweb(world, player.getBoundingBox());
            state.webTicks = insideCobweb
                    ? Math.min(1200, state.webTicks + elapsedTicks) : 0;

            double webObservedDistance = horizontalDistance;
            double webExpectedDistance = prediction.distance() * 0.25D
                    + 0.035D * elapsedTicks + networkAllowance;
            boolean noWebOutlier = insideCobweb
                    && state.webTicks > 3
                    && state.impulseGraceTicks == 0
                    && webObservedDistance > webExpectedDistance;

            state.noWebSamples = noWebOutlier
                    ? Math.min(32, state.noWebSamples + 1)
                    : Math.max(0, state.noWebSamples - 1);
            if (state.noWebSamples >= NOWEB_SAMPLES_REQUIRED
                    && now - state.lastNoWebReport >= REPORT_COOLDOWN_NANOS) {
                state.lastNoWebReport = now;
                noWebFlag = true;
                noWebEvidence = String.format(java.util.Locale.ROOT,
                        "cobweb slowdown prediction exceeded; observed=%.4f blocks/%dt; " +
                        "predicted-web-limit=%.4f; web-ticks=%d; movement-attribute=%.4f; " +
                        "speed-effect=%d; slowness-effect=%d; samples=%d",
                        webObservedDistance, elapsedTicks, webExpectedDistance,
                        state.webTicks, movementAttribute, speedAmplifier,
                        slownessAmplifier, state.noWebSamples);
                state.noWebSamples = 0;
            }

            boolean wallContact = player.horizontalCollision
                    || hasHorizontalWallContact(world, player);
            StatusEffectInstance jumpBoost = player.getStatusEffect(StatusEffects.JUMP_BOOST);
            int jumpBoostAmplifier = jumpBoost == null ? -1 : jumpBoost.getAmplifier();
            if (wasOnGround && currentInput != null && currentInput.jump()) {
                state.jumpGraceTicks = 8 + Math.max(0, jumpBoostAmplifier + 1) * 2;
            } else {
                state.jumpGraceTicks = Math.max(0, state.jumpGraceTicks - elapsedTicks);
            }

            double predictedVertical = (state.lastVerticalDelta - 0.08D) * 0.98D;
            double verticalResidual = verticalDelta - predictedVertical;
            boolean verticalPhysicsExempt = player.isTouchingWater()
                    || player.isSwimming()
                    || player.isClimbing()
                    || player.isGliding()
                    || player.hasVehicle()
                    || player.hasStatusEffect(StatusEffects.LEVITATION)
                    || player.hasStatusEffect(StatusEffects.SLOW_FALLING);
            boolean unsupportedWallRise = BaranConfig.isSpiderCheckEnabled()
                    && wallContact
                    && !verticalPhysicsExempt
                    && state.jumpGraceTicks == 0
                    && state.impulseGraceTicks == 0
                    && verticalDelta > Math.max(0.08D, predictedVertical + 0.10D)
                    && verticalResidual > 0.10D;

            state.spiderSamples = unsupportedWallRise
                    ? Math.min(32, state.spiderSamples + 1)
                    : Math.max(0, state.spiderSamples - 1);
            if (state.spiderSamples >= SPIDER_SAMPLES_REQUIRED
                    && now - state.lastSpiderReport >= REPORT_COOLDOWN_NANOS) {
                state.lastSpiderReport = now;
                spiderFlag = true;
                spiderEvidence = String.format(java.util.Locale.ROOT,
                        "unsupported wall ascent; dy=%.4f; predicted-dy=%.4f; residual=%.4f; " +
                        "wall-contact=%s; jump-boost=%d; jump-grace=%d; samples=%d",
                        verticalDelta, predictedVertical, verticalResidual,
                        wallContact, jumpBoostAmplifier, state.jumpGraceTicks,
                        state.spiderSamples);
                state.spiderSamples = 0;
            }

            boolean suspicious = speedOutlier || noWebOutlier || unsupportedWallRise || insideCobweb;
            if (!suspicious) {
                state.lastSafePosition = position;
            }

            boolean confirmedMovementFlag = speedFlag || spiderFlag || noWebFlag;
            if (confirmedMovementFlag && BaranConfig.isMovementSetbackEnabled()) {
                setbackPosition = state.lastSafePosition != null
                        ? state.lastSafePosition : state.lastPosition;
                setback = setbackPosition != null;
                if (setback) {
                    state.resetMotion(setbackPosition, world, tick);
                }
            }

            if (!setback) {
                double observedPerTick = horizontalDistance / Math.max(1, elapsedTicks);
                if (insideCobweb) {
                    state.predictedHorizontalSpeed = prediction.endingSpeed() * 0.25D;
                } else {
                    state.predictedHorizontalSpeed = Math.min(
                            prediction.endingSpeed(),
                            Math.max(0.0D, observedPerTick));
                }
                state.lastMovementAttribute = movementAttribute;
                state.attributeGraceTicks = Math.max(0, state.attributeGraceTicks - elapsedTicks);
                state.lastVerticalDelta = verticalDelta;
                state.lastOnGround = onGround;
            }
        }

        if (setback && setbackPosition != null) {
            applySetback(player, setbackPosition);
        }
        if (speedFlag) {
            UnifiedDetectionEngine.submit(player, "Physics_Speed", speedEvidence
                    + (setback ? "; setback=applied" : ""));
        }
        if (spiderFlag) {
            UnifiedDetectionEngine.submit(player, "Physics_Spider", spiderEvidence
                    + (setback ? "; setback=applied" : ""));
        }
        if (noWebFlag) {
            UnifiedDetectionEngine.submit(player, "Physics_NoWeb", noWebEvidence
                    + (setback ? "; setback=applied" : ""));
        }
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private static boolean movementEligible(ServerPlayerEntity player) {
        return player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.isGliding()
                && !player.hasVehicle()
                && !player.isSleeping();
    }

    private static boolean hasHorizontalWallContact(ServerWorld world, ServerPlayerEntity player) {
        Box box = player.getBoundingBox();
        double epsilon = 0.035D;
        return !world.isBlockSpaceEmpty(player, box.offset(epsilon, 0.0D, 0.0D))
                || !world.isBlockSpaceEmpty(player, box.offset(-epsilon, 0.0D, 0.0D))
                || !world.isBlockSpaceEmpty(player, box.offset(0.0D, 0.0D, epsilon))
                || !world.isBlockSpaceEmpty(player, box.offset(0.0D, 0.0D, -epsilon));
    }

    private static boolean intersectsCobweb(ServerWorld world, Box box) {
        int minX = MathHelper.floor(box.minX + 1.0E-5D);
        int minY = MathHelper.floor(box.minY + 1.0E-5D);
        int minZ = MathHelper.floor(box.minZ + 1.0E-5D);
        int maxX = MathHelper.floor(box.maxX - 1.0E-5D);
        int maxY = MathHelper.floor(box.maxY - 1.0E-5D);
        int maxZ = MathHelper.floor(box.maxZ - 1.0E-5D);

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (world.getBlockState(new BlockPos(x, y, z)).isOf(Blocks.COBWEB)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void applySetback(ServerPlayerEntity player, Vec3d position) {
        if (player.networkHandler == null) return;
        player.networkHandler.requestTeleport(
                position.x, position.y, position.z, player.getYaw(), player.getPitch());
        player.setVelocity(Vec3d.ZERO);
    }

    private static final class PlayerState {
        private ServerWorld lastWorld;
        private Vec3d lastPosition;
        private Vec3d latestPosition;
        private Vec3d lastSafePosition;
        private PlayerInput input;
        private long lastInputTick;
        private long lastTick;
        private double predictedHorizontalSpeed;
        private double lastMovementAttribute;
        private double lastVerticalDelta;
        private int attributeGraceTicks;
        private boolean lastOnGround;
        private int speedSamples;
        private int spiderSamples;
        private int noWebSamples;
        private int webTicks;
        private int impulseGraceTicks;
        private int jumpGraceTicks;
        private long lastSpeedReport;
        private long lastSpiderReport;
        private long lastNoWebReport;

        private void reset(Vec3d position, ServerWorld world, long tick, PlayerInput input) {
            resetMotion(position, world, tick);
            this.input = input;
            this.lastInputTick = tick;
        }

        private void resetMotion(Vec3d position, ServerWorld world, long tick) {
            lastWorld = world;
            lastPosition = position;
            latestPosition = position;
            lastSafePosition = position;
            lastTick = tick;
            predictedHorizontalSpeed = 0.0D;
            lastMovementAttribute = 0.0D;
            attributeGraceTicks = 0;
            lastVerticalDelta = 0.0D;
            lastOnGround = false;
            speedSamples = 0;
            spiderSamples = 0;
            noWebSamples = 0;
            webTicks = 0;
            impulseGraceTicks = 0;
            jumpGraceTicks = 0;
        }
    }
}
