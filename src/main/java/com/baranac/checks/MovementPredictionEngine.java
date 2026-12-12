package com.baranac.checks;

import com.baranac.config.BaranConfig;
import com.baranac.mixin.PlayerEntityMovementAccessor;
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
import java.util.concurrent.atomic.AtomicLong;

/**
 * Packet-driven, vector-based movement prediction for Minecraft 1.21.4.
 *
 * Uses the server's processed PlayerInput, player yaw, accepted movement
 * positions, effective movement attributes, block slipperiness and world tick.
 * A safe checkpoint is frozen at the first suspicious movement sample and is
 * used for a server-side rollback once a check confirms the violation.
 */
public final class MovementPredictionEngine {
    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();

    private static final int SPEED_SAMPLES_REQUIRED = 3;
    private static final int SPIDER_SAMPLES_REQUIRED = 3;
    private static final int NOWEB_SAMPLES_REQUIRED = 3;
    private static final int JOIN_WARMUP_TICKS = 3;
    private static final long REPORT_COOLDOWN_NANOS = 1_000_000_000L;

    private static final AtomicLong INPUT_PACKETS = new AtomicLong();
    private static final AtomicLong MOVEMENT_PACKETS = new AtomicLong();
    private static final AtomicLong POSITION_PACKETS = new AtomicLong();
    private static final AtomicLong EVALUATED_SAMPLES = new AtomicLong();
    private static final AtomicLong SPEED_FLAGS = new AtomicLong();
    private static final AtomicLong SPIDER_FLAGS = new AtomicLong();
    private static final AtomicLong NOWEB_FLAGS = new AtomicLong();
    private static final AtomicLong SETBACKS = new AtomicLong();
    private static final AtomicLong REBASES = new AtomicLong();

    private MovementPredictionEngine() {}

    public static void recordInput(ServerPlayerEntity player, PlayerInput input) {
        if (player == null || input == null) return;
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());
        synchronized (state) {
            if (!input.equals(state.input)) state.inputRevision++;
            state.input = input;
            state.lastInputTick = player.getServerWorld().getTime();
            INPUT_PACKETS.incrementAndGet();
        }
    }

    /** Observe every accepted movement packet, including look-only packets. */
    public static void recordMovementPacket(ServerPlayerEntity player, boolean changesPosition) {
        if (player == null || !BaranConfig.isEnabled()) return;
        MOVEMENT_PACKETS.incrementAndGet();
        if (changesPosition) POSITION_PACKETS.incrementAndGet();
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());
        synchronized (state) {
            float yaw = player.getYaw();
            if (state.hasObservedYaw
                    && Math.abs(wrapDegrees(yaw - state.lastObservedYaw)) >= 8.0D) {
                state.yawChangedSinceLastPosition = true;
            }
            state.lastObservedYaw = yaw;
            state.hasObservedYaw = true;
        }
    }

    public static String diagnostics() {
        return "movementPackets=" + MOVEMENT_PACKETS.get()
                + " positionPackets=" + POSITION_PACKETS.get()
                + " inputPackets=" + INPUT_PACKETS.get()
                + " evaluated=" + EVALUATED_SAMPLES.get()
                + " speedFlags=" + SPEED_FLAGS.get()
                + " spiderFlags=" + SPIDER_FLAGS.get()
                + " noWebFlags=" + NOWEB_FLAGS.get()
                + " setbacks=" + SETBACKS.get()
                + " rebases=" + REBASES.get();
    }

    /** Called at TAIL of vanilla onPlayerMove, after server-side movement validation. */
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
                state.reset(position, world, tick, player.getPlayerInput(),
                        MovementPhysicsModel.horizontal(player.getVelocity()), player.getYaw());
                return;
            }

            long tickDeltaLong = tick - state.lastTick;
            if (tickDeltaLong <= 0L) {
                // Keep the latest accepted endpoint when several packets arrive
                // inside one server tick. The next tick performs one aggregate sample.
                state.latestPosition = position;
                return;
            }

            Vec3d delta = position.subtract(state.lastPosition);
            if (delta.lengthSquared() > 16.0D) {
                // A real teleport/correction starts a new safe-position epoch.
                state.reset(position, world, tick, player.getPlayerInput(),
                        MovementPhysicsModel.horizontal(player.getVelocity()), player.getYaw());
                return;
            }
            if (tickDeltaLong > 3L) {
                state.rebaseAfterGap(position, world, tick, player.isOnGround(), player.getYaw());
                REBASES.incrementAndGet();
                return;
            }

            int elapsedTicks = (int) tickDeltaLong;
            if (!movementEligible(player)) {
                state.reset(position, world, tick, player.getPlayerInput(),
                        MovementPhysicsModel.horizontal(player.getVelocity()), player.getYaw());
                return;
            }

            // Reconstruct stable 2-3 tick windows, but do not assume one input/yaw
            // existed for the whole gap when a key, direction or ground state changed.
            if (elapsedTicks > 1 && (state.inputRevision != state.lastEvaluatedInputRevision
                    || state.yawChangedSinceLastPosition
                    || player.isOnGround() != state.lastOnGround)) {
                state.rebaseAfterGap(position, world, tick, player.isOnGround(), player.getYaw());
                REBASES.incrementAndGet();
                return;
            }
            EVALUATED_SAMPLES.incrementAndGet();

            double horizontalDistance = Math.hypot(delta.x, delta.z);
            double verticalDelta = delta.y;
            boolean onGround = player.isOnGround();
            boolean wasOnGround = state.lastOnGround;
            boolean groundedForModel = onGround || wasOnGround;

            // PLAYER_INPUT is sent when key states change, not as a required
            // per-tick heartbeat. Preserve the last known state until a release
            // packet arrives; expiring it would misread a continuously held W key.
            PlayerInput currentInput = state.input;

            BlockPos supportPos = BlockPos.ofFloored(
                    player.getX(), player.getY() - 0.05D, player.getZ());
            var supportState = world.getBlockState(supportPos);
            double slipperiness = supportState.getBlock().getSlipperiness();

            double movementAttribute = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
            double baseMovementAttribute = player.getAttributeBaseValue(EntityAttributes.MOVEMENT_SPEED);
            double sneakSpeedAttribute = player.getAttributeValue(EntityAttributes.SNEAKING_SPEED);

            boolean movementAttributeChanged = state.lastMovementAttribute > 0.0D
                    && Math.abs(movementAttribute - state.lastMovementAttribute) > 0.0005D;
            if (movementAttributeChanged) {
                double ratio = MovementPhysicsModel.clamp(
                        movementAttribute / state.lastMovementAttribute, 0.50D, 2.00D);
                state.predictedVelocity = state.predictedVelocity.multiply(ratio);
                state.attributeGraceTicks = 2;
                state.speedSamples = 0;
            }

            boolean sneaking = player.isSneaking()
                    || currentInput != null && currentInput.sneak();
            double itemUseMultiplier = player.isUsingItem() ? 0.20D : 1.0D;
            Vec3d inputDirection = MovementPhysicsModel.inputDirection(currentInput, player.getYaw());

            double drag = MovementPhysicsModel.horizontalDrag(slipperiness, groundedForModel);
            double offGroundSpeed = ((PlayerEntityMovementAccessor) (Object) player)
                    .baranac$getOffGroundSpeed();
            double acceleration = MovementPhysicsModel.acceleration(
                    movementAttribute, offGroundSpeed, sneaking, sneakSpeedAttribute,
                    groundedForModel, slipperiness, itemUseMultiplier);
            MovementPhysicsModel.Prediction prediction = MovementPhysicsModel.simulate(
                    state.predictedVelocity, inputDirection, acceleration, drag, elapsedTicks);

            double predictedDistance = Math.hypot(
                    prediction.displacement().x, prediction.displacement().z);
            int latencyMillis = player.networkHandler == null
                    ? 0 : Math.max(0, player.networkHandler.getLatency());
            // Tick gaps are excluded above; this small margin covers packet and
            // collision rounding without masking a sustained movement multiplier.
            double networkAllowance = (0.018D + Math.min(0.035D, latencyMillis / 1000.0D * 0.08D)) * elapsedTicks;

            boolean onSoulSurface = supportState.isOf(Blocks.SOUL_SAND)
                    || supportState.isOf(Blocks.SOUL_SOIL);
            int soulSpeedLevel = onSoulSurface
                    ? EnchantmentHelper.getEquipmentLevel(
                            player.getWorld().getRegistryManager()
                                    .getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT)
                                    .getEntry(Enchantments.SOUL_SPEED.getValue()).orElseThrow(), player)
                    : 0;
            double soulSpeedAllowance = soulSpeedLevel > 0
                    ? 1.0D + soulSpeedLevel * 0.18D : 1.0D;
            double predictedLimit = predictedDistance * soulSpeedAllowance + networkAllowance;

            StatusEffectInstance speedEffect = player.getStatusEffect(StatusEffects.SPEED);
            StatusEffectInstance slownessEffect = player.getStatusEffect(StatusEffects.SLOWNESS);
            int speedAmplifier = speedEffect == null ? -1 : speedEffect.getAmplifier();
            int slownessAmplifier = slownessEffect == null ? -1 : slownessEffect.getAmplifier();
            double attributeMultiplier = baseMovementAttribute <= 0.0D
                    ? 1.0D : movementAttribute / baseMovementAttribute;

            boolean inWaterOrLava = player.isTouchingWater() || player.isInLava();
            boolean insideCobweb = BaranConfig.isNoWebCheckEnabled()
                    && intersectsCobweb(world, player.getBoundingBox());

            if (player.hurtTime > 0) state.impulseGraceTicks = 5;
            else state.impulseGraceTicks = Math.max(0, state.impulseGraceTicks - elapsedTicks);

            if (onGround != wasOnGround) {
                state.movementGraceTicks = Math.max(state.movementGraceTicks, 2);
            } else {
                state.movementGraceTicks = Math.max(0, state.movementGraceTicks - elapsedTicks);
            }

            boolean speedModeSupported = !inWaterOrLava
                    && !insideCobweb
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
                    && state.warmupTicks == 0
                    && state.attributeGraceTicks == 0
                    && state.movementGraceTicks == 0
                    && state.impulseGraceTicks == 0
                    && horizontalDistance > predictedLimit;

            state.speedSamples = speedOutlier
                    ? Math.min(32, state.speedSamples + 1)
                    : Math.max(0, state.speedSamples - 1);

            long now = System.nanoTime();
            if (state.speedSamples >= SPEED_SAMPLES_REQUIRED
                    && now - state.lastSpeedReport >= REPORT_COOLDOWN_NANOS) {
                state.lastSpeedReport = now;
                speedFlag = true;
                speedEvidence = String.format(java.util.Locale.ROOT,
                        "vector-prediction speed excess; observed=%.4f; predicted-vector=%.4f; " +
                        "allowed=%.4f; attribute=%.4f/base=%.4f multiplier=%.3f; speed-effect=%d; " +
                        "slowness-effect=%d; sprint=%s; sneak=%s; input-vector=(%.3f,%.3f); " +
                        "friction=%.3f; drag=%.3f; ping=%dms; samples=%d",
                        horizontalDistance, predictedDistance, predictedLimit,
                        movementAttribute, baseMovementAttribute, attributeMultiplier,
                        speedAmplifier, slownessAmplifier, player.isSprinting(), sneaking,
                        inputDirection.x, inputDirection.z, slipperiness, drag,
                        latencyMillis, state.speedSamples);
                state.speedSamples = 0;
            }

            state.webTicks = insideCobweb ? Math.min(1200, state.webTicks + elapsedTicks) : 0;
            double webExpectedDistance = predictedDistance * 0.25D + networkAllowance;
            boolean noWebOutlier = insideCobweb
                    && state.webTicks > 3
                    && state.warmupTicks == 0
                    && state.impulseGraceTicks == 0
                    && horizontalDistance > webExpectedDistance + 0.02D;

            state.noWebSamples = noWebOutlier
                    ? Math.min(32, state.noWebSamples + 1)
                    : Math.max(0, state.noWebSamples - 1);
            if (state.noWebSamples >= NOWEB_SAMPLES_REQUIRED
                    && now - state.lastNoWebReport >= REPORT_COOLDOWN_NANOS) {
                state.lastNoWebReport = now;
                noWebFlag = true;
                noWebEvidence = String.format(java.util.Locale.ROOT,
                        "cobweb vector slowdown exceeded; observed=%.4f; predicted-web-limit=%.4f; " +
                        "web-ticks=%d; attribute=%.4f; speed-effect=%d; slowness-effect=%d; samples=%d",
                        horizontalDistance, webExpectedDistance, state.webTicks,
                        movementAttribute, speedAmplifier, slownessAmplifier,
                        state.noWebSamples);
                state.noWebSamples = 0;
            }

            boolean wallContact = player.horizontalCollision
                    || hasHorizontalWallContact(world, player);
            StatusEffectInstance jumpBoost = player.getStatusEffect(StatusEffects.JUMP_BOOST);
            int jumpBoostAmplifier = jumpBoost == null ? -1 : jumpBoost.getAmplifier();
            if (wasOnGround && currentInput != null && currentInput.jump()) {
                state.jumpGraceTicks = 8 + Math.max(0, jumpBoostAmplifier + 1) * 2;
            } else {
                state.jumpGraceTicks = Math.max(0, state.jumpGraceTicks - 1);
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
            boolean unsupportedWallRise = elapsedTicks == 1 && BaranConfig.isSpiderCheckEnabled()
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

            boolean suspicious = speedOutlier || unsupportedWallRise || insideCobweb || noWebOutlier;
            if (!suspicious && !inWaterOrLava) {
                state.lastSafePosition = position;
            }

            boolean confirmedMovementFlag = speedFlag || spiderFlag || noWebFlag;
            if (confirmedMovementFlag && BaranConfig.isMovementSetbackEnabled()) {
                setbackPosition = state.lastSafePosition != null
                        ? state.lastSafePosition : state.lastPosition;
                setback = setbackPosition != null;
                if (setback) {
                    state.resetMotion(setbackPosition, world, tick, currentInput, Vec3d.ZERO, player.getYaw());
                }
            }

            if (!setback) {
                if (player.horizontalCollision) {
                    // Wall/stair resolution can change the realized path. Use
                    // accepted displacement as a one-step velocity rebase.
                    state.predictedVelocity = MovementPhysicsModel.horizontal(delta)
                            .multiply(0.85D);
                    state.movementGraceTicks = Math.max(state.movementGraceTicks, 1);
                } else {
                    state.predictedVelocity = prediction.endingVelocity();
                }
                state.lastMovementAttribute = movementAttribute;
                state.attributeGraceTicks = Math.max(0, state.attributeGraceTicks - elapsedTicks);
                state.warmupTicks = Math.max(0, state.warmupTicks - elapsedTicks);
                state.lastVerticalDelta = verticalDelta;
                state.lastOnGround = onGround;
                state.lastPosition = position;
                state.latestPosition = position;
                state.lastTick = tick;
                state.lastWorld = world;
                state.lastEvaluatedInputRevision = state.inputRevision;
                state.yawChangedSinceLastPosition = false;
                state.lastObservedYaw = player.getYaw();
                state.hasObservedYaw = true;
            }
        }

        if (setback && setbackPosition != null) {
            applySetback(player, setbackPosition);
            SETBACKS.incrementAndGet();
        }
        if (speedFlag) {
            SPEED_FLAGS.incrementAndGet();
            UnifiedDetectionEngine.submit(player, "Physics_Speed", speedEvidence
                    + (setback ? "; setback=applied" : ""));
        }
        if (spiderFlag) {
            SPIDER_FLAGS.incrementAndGet();
            UnifiedDetectionEngine.submit(player, "Physics_Spider", spiderEvidence
                    + (setback ? "; setback=applied" : ""));
        }
        if (noWebFlag) {
            NOWEB_FLAGS.incrementAndGet();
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

    private static double wrapDegrees(double value) {
        value %= 360.0D;
        if (value >= 180.0D) value -= 360.0D;
        if (value < -180.0D) value += 360.0D;
        return value;
    }

    private static final class PlayerState {
        private ServerWorld lastWorld;
        private Vec3d lastPosition;
        private Vec3d latestPosition;
        private Vec3d lastSafePosition;
        private PlayerInput input;
        private long lastInputTick;
        private long lastTick;
        private long inputRevision;
        private long lastEvaluatedInputRevision;
        private float lastObservedYaw;
        private boolean hasObservedYaw;
        private boolean yawChangedSinceLastPosition;
        private Vec3d predictedVelocity = Vec3d.ZERO;
        private double lastMovementAttribute;
        private double lastVerticalDelta;
        private boolean lastOnGround;
        private int warmupTicks = JOIN_WARMUP_TICKS;
        private int attributeGraceTicks;
        private int movementGraceTicks;
        private int speedSamples;
        private int spiderSamples;
        private int noWebSamples;
        private int webTicks;
        private int impulseGraceTicks;
        private int jumpGraceTicks;
        private long lastSpeedReport;
        private long lastSpiderReport;
        private long lastNoWebReport;

        private void reset(Vec3d position, ServerWorld world, long tick,
                           PlayerInput input, Vec3d initialVelocity, float yaw) {
            resetMotion(position, world, tick, input, initialVelocity, yaw);
            lastSafePosition = position;
            warmupTicks = JOIN_WARMUP_TICKS;
        }

        private void resetMotion(Vec3d position, ServerWorld world, long tick,
                                 PlayerInput input, Vec3d initialVelocity, float yaw) {
            lastWorld = world;
            lastPosition = position;
            latestPosition = position;
            lastSafePosition = position;
            lastTick = tick;
            this.input = input;
            lastInputTick = tick;
            lastEvaluatedInputRevision = inputRevision;
            lastObservedYaw = yaw;
            hasObservedYaw = true;
            yawChangedSinceLastPosition = false;
            predictedVelocity = MovementPhysicsModel.horizontal(initialVelocity);
            lastMovementAttribute = 0.0D;
            lastVerticalDelta = 0.0D;
            lastOnGround = false;
            warmupTicks = 2;
            attributeGraceTicks = 0;
            movementGraceTicks = 0;
            speedSamples = 0;
            spiderSamples = 0;
            noWebSamples = 0;
            webTicks = 0;
            impulseGraceTicks = 0;
            jumpGraceTicks = 0;
        }

        private void rebaseAfterGap(Vec3d position, ServerWorld world,
                                    long tick, boolean onGround, float yaw) {
            lastPosition = position;
            latestPosition = position;
            lastWorld = world;
            lastTick = tick;
            lastEvaluatedInputRevision = inputRevision;
            lastObservedYaw = yaw;
            hasObservedYaw = true;
            yawChangedSinceLastPosition = false;
            predictedVelocity = Vec3d.ZERO;
            lastOnGround = onGround;
            warmupTicks = 3;
            attributeGraceTicks = 0;
            movementGraceTicks = 2;
            speedSamples = 0;
            spiderSamples = 0;
            noWebSamples = 0;
            webTicks = 0;
            lastVerticalDelta = 0.0D;
        }
    }
}
