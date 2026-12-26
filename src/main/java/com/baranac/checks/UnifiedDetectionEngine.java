package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The single BaranAC adjudication engine.
 *
 * External and native detectors are signal providers only. They do not persist
 * individual violations, alert staff, or punish players. Every signal is mapped
 * to a domain/family and evaluated together in a rolling evidence window here.
 *
 * Movement combines three independent views:
 *  - a vanilla gravity/drag residual model (vertical and wall-contact movement),
 *  - a surface-friction carry model inspired by packet anti-cheats,
 *  - an attribute-based movement envelope with collision/surface grace.
 *
 * Combat and interaction providers contribute their own rotation, target,
 * cadence, range and placement evidence to the same player state.
 *
 * Confirmed native Speed, Spider and NoWeb movement violations can be set back
 * to the last safe server position. All alerts and violation accounting still
 * flow through the single PlayerViolationService path; auto-ban remains separate.
 */
public final class UnifiedDetectionEngine {
    private static final long EVIDENCE_WINDOW_NANOS = 18_000_000_000L;
    private static final long SOURCE_COOLDOWN_NANOS = 900_000_000L;
    private static final long DOMAIN_COOLDOWN_NANOS = 5_000_000_000L;
    private static final long MOVEMENT_FLAG_COOLDOWN_NANOS = 1_200_000_000L;
    private static final boolean PACKET_PREDICTION_OWNS_SPEED_SPIDER_NOWEB = true;

    private static final double GRAVITY = 0.08D;
    private static final double AIR_DRAG = 0.98D;
    private static final double HORIZONTAL_AIR_DRAG = 0.91D;

    private static final int REQUIRED_FLY_SAMPLES = 6;
    private static final int REQUIRED_WALL_SAMPLES = 4;
    private static final int REQUIRED_SPEED_SAMPLES = 6;
    private static final int REQUIRED_NOWEB_SAMPLES = 3;

    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();
    private static final AtomicLong SUBMISSIONS = new AtomicLong();
    private static final AtomicLong CLASSIFIED = new AtomicLong();
    private static final AtomicLong UNKNOWN_SOURCES = new AtomicLong();
    private static final AtomicLong SOURCE_COOLDOWN_DROPS = new AtomicLong();
    private static final AtomicLong ACCEPTED_OBSERVATIONS = new AtomicLong();
    private static final AtomicLong CONFIRMED_EVALUATIONS = new AtomicLong();
    private static final AtomicLong EMITTED_FLAGS = new AtomicLong();
    private static final AtomicLong DOMAIN_COOLDOWN_DROPS = new AtomicLong();

    private UnifiedDetectionEngine() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(UnifiedDetectionEngine::onWorldTick);
    }

    /**
     * Ingests a detector result. The source name is translated into a shared
     * domain and evidence family; repeated reports from one source are capped
     * by a per-source cooldown and do not become independent families.
     */
    public static void submit(ServerPlayerEntity player, String source, String details) {
        SUBMISSIONS.incrementAndGet();
        if (player == null || !BaranConfig.isEnabled()) return;

        String safeSource = normalize(source);
        Classification classification = classify(safeSource);
        if (classification == null) {
            UNKNOWN_SOURCES.incrementAndGet();
            return;
        }
        CLASSIFIED.incrementAndGet();

        long now = System.nanoTime();
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());

        boolean emit = false;
        String unifiedDetails = "";
        synchronized (state) {
            Long previousSourceTime = state.lastSourceTimes.get(safeSource);
            if (previousSourceTime != null && now - previousSourceTime < SOURCE_COOLDOWN_NANOS) {
                SOURCE_COOLDOWN_DROPS.incrementAndGet();
                return;
            }
            state.lastSourceTimes.put(safeSource, now);

            ArrayDeque<Observation> history = state.history.get(classification.domain);
            trim(history, now);
            history.addLast(new Observation(now, safeSource, classification.family,
                    classification.weight, clean(details)));
            ACCEPTED_OBSERVATIONS.incrementAndGet();
            while (history.size() > 32) history.removeFirst();

            Evaluation evaluation = evaluate(classification.domain, history);
            long lastEmission = state.lastDomainEmission.getOrDefault(classification.domain, 0L);
            if (evaluation.confirmed) {
                CONFIRMED_EVALUATIONS.incrementAndGet();
                if (now - lastEmission >= DOMAIN_COOLDOWN_NANOS) {
                    state.lastDomainEmission.put(classification.domain, now);
                    unifiedDetails = evaluation.describe(classification.domain);
                    history.clear();
                    emit = true;
                } else {
                    DOMAIN_COOLDOWN_DROPS.incrementAndGet();
                }
            }
        }

        if (emit) {
            PlayerViolationService.recordUnifiedFlag(player,
                    classification.domain.storageKey, unifiedDetails);
            EMITTED_FLAGS.incrementAndGet();
        }
    }

    /**
     * Called after vanilla has routed an accepted player attack. It measures
     * the closest point on the server target hitbox, not only entity-center
     * distance. A range observation is retained only after repeated accepted
     * attacks, with a latency/shape tolerance before it enters the evidence bus.
     */
    public static void recordAttack(ServerPlayerEntity player, Entity target) {
        if (!eligible(player) || target == null || target.isRemoved()
                || target.getWorld() != player.getWorld()) {
            return;
        }

        Vec3d eye = player.getEyePos();
        Box box = target.getBoundingBox();
        double nearestX = clamp(eye.x, box.minX, box.maxX);
        double nearestY = clamp(eye.y, box.minY, box.maxY);
        double nearestZ = clamp(eye.z, box.minZ, box.maxZ);
        double nearestDistance = eye.distanceTo(new Vec3d(nearestX, nearestY, nearestZ));
        double permitted = player.getEntityInteractionRange();
        double tolerance = 0.70D;

        if (nearestDistance > permitted + tolerance) {
            String evidence = String.format(Locale.ROOT,
                    "accepted attack beyond target hitbox envelope; closest-hitbox-distance=%.2f allowed=%.2f tolerance=%.2f",
                    nearestDistance, permitted, tolerance);
            // The common 900 ms source cooldown handles repetition. Each accepted
            // server attack is therefore an independently time-stamped observation.
            submit(player, "EntityReach", evidence);
        }
    }

    /**
     * Samples processed movement packet cadence. A sustained, nearly regular
     * rate above vanilla 20 TPS is required; short lag bursts are not evidence.
     */
    public static void recordMovementPacket(ServerPlayerEntity player) {
        if (!eligible(player)) return;

        long now = System.nanoTime();
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());
        boolean report = false;
        String evidence = "";

        synchronized (state) {
            while (!state.movementPacketTimes.isEmpty()
                    && now - state.movementPacketTimes.peekFirst() > 1_800_000_000L) {
                state.movementPacketTimes.removeFirst();
            }
            state.movementPacketTimes.addLast(now);
            while (state.movementPacketTimes.size() > 96) {
                state.movementPacketTimes.removeFirst();
            }

            long[] times = state.movementPacketTimes.stream()
                    .mapToLong(Long::longValue).toArray();
            TimerEvidencePolicy.Result result = TimerEvidencePolicy.evaluate(times);
            report = result.suspicious()
                    && now - state.lastTimerReport >= 1_500_000_000L;
            if (report) {
                state.lastTimerReport = now;
                evidence = String.format(Locale.ROOT,
                        "sustained movement packet rate; packets=%d; span=%.1fms; " +
                        "mean-interval=%.2fms; interval-cv=%.3f",
                        result.packets(), result.spanMillis(),
                        result.meanIntervalMillis(), result.coefficientOfVariation());
            }
        }

        if (report) submit(player, "Timer", evidence);
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    public static String status() {
        return "active; providers=GrimAC+movement+combat+interaction+mining+timer+phase; nativeMovement=PacketPredictor(Speed/Spider/NoWeb); setback="
                + (BaranConfig.isMovementSetbackEnabled() ? "on" : "off")
                + "; domains=movement/combat/interaction/protocol/world; mode=multi-signal-review";
    }

    public static String diagnostics() {
        return "submitted=" + SUBMISSIONS.get()
                + " classified=" + CLASSIFIED.get()
                + " unknown=" + UNKNOWN_SOURCES.get()
                + " observations=" + ACCEPTED_OBSERVATIONS.get()
                + " sourceCooldownDrops=" + SOURCE_COOLDOWN_DROPS.get()
                + " confirmed=" + CONFIRMED_EVALUATIONS.get()
                + " emitted=" + EMITTED_FLAGS.get()
                + " domainCooldownDrops=" + DOMAIN_COOLDOWN_DROPS.get();
    }

    private static void onWorldTick(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            sampleMovement(world, player);
        }
    }

    /**
     * Server-authoritative movement sampling. Speed, wall ascent and cobweb
     * movement are measured from accepted server positions; no client module
     * labels are trusted. A confirmed anomaly can be rolled back to the last
     * position recorded before the suspicious movement sequence.
     */
    private static void sampleMovement(ServerWorld world, ServerPlayerEntity player) {
        UUID id = player.getUuid();
        PlayerState state = STATES.computeIfAbsent(id, ignored -> new PlayerState());
        Vec3d position = player.getPos();

        boolean flyReport = false;
        boolean wallReport = false;
        boolean speedReport = false;
        boolean noWebReport = false;
        boolean phaseReport = false;
        String flyEvidence = "";
        String wallEvidence = "";
        String speedEvidence = "";
        String noWebEvidence = "";
        String phaseEvidence = "";
        Vec3d setbackPosition = null;

        synchronized (state) {
            if (state.lastPosition == null || state.lastWorld != world) {
                state.resetMotion(position, world);
                return;
            }

            double dx = position.x - state.lastPosition.x;
            double dy = position.y - state.lastPosition.y;
            double dz = position.z - state.lastPosition.z;
            double displacementSquared = dx * dx + dy * dy + dz * dz;

            // Teleports, world changes and large server corrections are not movement evidence.
            if (displacementSquared > 16.0D) {
                state.resetMotion(position, world);
                return;
            }
            if (!movementEligible(player)) {
                state.resetMotion(position, world);
                return;
            }

            double horizontalDistance = Math.hypot(dx, dz);
            boolean onGround = player.isOnGround();
            state.airTicks = onGround ? 0 : Math.min(1200, state.airTicks + 1);
            state.groundedTicks = onGround ? Math.min(1200, state.groundedTicks + 1) : 0;

            BlockPos supportPos = BlockPos.ofFloored(player.getX(), player.getY() - 0.05D, player.getZ());
            BlockState supportState = world.getBlockState(supportPos);
            double slipperiness = supportState.getBlock().getSlipperiness();
            boolean specialSurface = slipperiness > 0.78D;

            // Model A: friction/carry and an independent attribute-aware envelope.
            double effectiveSpeed = Math.max(0.04D, player.getMovementSpeed());
            double drag = onGround
                    ? clamp(slipperiness * 0.91D, 0.35D, 0.98D)
                    : HORIZONTAL_AIR_DRAG;
            double accelerationBudget = effectiveSpeed * (onGround ? 0.95D : 0.27D);
            double predictedCarry = state.lastHorizontalSpeed * drag + accelerationBudget;
            double frictionResidual = horizontalDistance - predictedCarry;

            double sprintAllowance = player.isSprinting() ? 3.0D : 2.55D;
            double absoluteEnvelope = Math.max(0.38D, effectiveSpeed * sprintAllowance + 0.10D);
            if (specialSurface) absoluteEnvelope += 0.12D;

            Vec3d serverVelocity = player.getVelocity();
            double velocitySquared = serverVelocity.x * serverVelocity.x
                    + serverVelocity.z * serverVelocity.z;
            boolean enoughContext = state.airTicks >= 3 || state.groundedTicks >= 3;

            boolean speedOutlier = !PACKET_PREDICTION_OWNS_SPEED_SPIDER_NOWEB && BaranConfig.isSpeedCheckEnabled()
                    && MovementEvidencePolicy.speedOutlier(
                            horizontalDistance, absoluteEnvelope, enoughContext);
            state.speedSamples = speedOutlier
                    ? Math.min(32, state.speedSamples + 1)
                    : Math.max(0, state.speedSamples - 1);

            long now = System.nanoTime();
            if (state.speedSamples >= REQUIRED_SPEED_SAMPLES
                    && now - state.lastSpeedReport >= MOVEMENT_FLAG_COOLDOWN_NANOS) {
                state.lastSpeedReport = now;
                speedReport = true;
                speedEvidence = String.format(Locale.ROOT,
                        "server speed envelope exceeded; residual=%.3f; observed=%.3f; predicted=%.3f; " +
                                "limit=%.3f; surface-friction=%.2f; samples=%d",
                        frictionResidual, horizontalDistance, predictedCarry, absoluteEnvelope,
                        slipperiness, state.speedSamples);
                state.speedSamples = 0;
            }

            // Model B: gravity/drag residual and geometric side-wall contact.
            double predictedVertical = (state.lastVerticalDelta - GRAVITY) * AIR_DRAG;
            double gravityError = Math.abs(dy - predictedVertical);
            boolean inWater = player.isSwimming() || player.isTouchingWater();
            boolean unsupportedHover = !inWater && state.airTicks >= 5
                    && dy >= -0.02D && dy <= 0.025D
                    && gravityError >= 0.065D;
            boolean unsupportedAscent = !inWater && state.airTicks >= 5
                    && dy > 0.08D && state.lastVerticalDelta > 0.08D
                    && gravityError >= 0.065D;
            boolean verticalOutlier = unsupportedHover || unsupportedAscent;

            state.flySamples = verticalOutlier
                    ? Math.min(32, state.flySamples + 1)
                    : Math.max(0, state.flySamples - 1);
            if (state.flySamples >= REQUIRED_FLY_SAMPLES
                    && now - state.lastFlyReport >= MOVEMENT_FLAG_COOLDOWN_NANOS) {
                state.lastFlyReport = now;
                flyReport = true;
                flyEvidence = String.format(Locale.ROOT,
                        "vertical-model residual=%.3f; dy=%.3f; predicted=%.3f; air-ticks=%d; samples=%d",
                        gravityError, dy, predictedVertical, state.airTicks, state.flySamples);
                state.flySamples = 0;
            }

            boolean wallContact = player.horizontalCollision || hasHorizontalWallContact(world, player);
            boolean unsupportedWallAscent = !PACKET_PREDICTION_OWNS_SPEED_SPIDER_NOWEB && BaranConfig.isSpiderCheckEnabled()
                    && MovementEvidencePolicy.unsupportedWallAscent(
                            wallContact, player.isClimbing(), dy, gravityError);
            state.wallSamples = unsupportedWallAscent
                    ? Math.min(32, state.wallSamples + 1)
                    : Math.max(0, state.wallSamples - 1);
            if (state.wallSamples >= REQUIRED_WALL_SAMPLES
                    && now - state.lastWallReport >= MOVEMENT_FLAG_COOLDOWN_NANOS) {
                state.lastWallReport = now;
                wallReport = true;
                wallEvidence = String.format(Locale.ROOT,
                        "unsupported ascent beside solid wall; dy=%.3f; gravity-residual=%.3f; " +
                                "geometric-wall-contact=%s; samples=%d",
                        dy, gravityError, wallContact, state.wallSamples);
                state.wallSamples = 0;
            }

            // Model C: cobweb contact. Vanilla web slowdown is checked directly
            // against the server's block overlap and accepted displacement.
            boolean insideCobweb = !PACKET_PREDICTION_OWNS_SPEED_SPIDER_NOWEB && BaranConfig.isNoWebCheckEnabled()
                    && intersectsCobweb(world, player.getBoundingBox());
            state.webTicks = insideCobweb ? Math.min(1200, state.webTicks + 1) : 0;
            boolean webImpulse = state.webTicks <= 3
                    && (velocitySquared > 1.0D
                    || Math.abs(horizontalDistance - state.lastHorizontalSpeed) > 0.45D);
            boolean noWebOutlier = MovementEvidencePolicy.noWebMovement(
                    insideCobweb, state.webTicks, horizontalDistance, dy, webImpulse);
            state.noWebSamples = noWebOutlier
                    ? Math.min(32, state.noWebSamples + 1)
                    : Math.max(0, state.noWebSamples - 1);
            if (state.noWebSamples >= REQUIRED_NOWEB_SAMPLES
                    && now - state.lastNoWebReport >= MOVEMENT_FLAG_COOLDOWN_NANOS) {
                state.lastNoWebReport = now;
                noWebReport = true;
                noWebEvidence = String.format(Locale.ROOT,
                        "movement exceeded vanilla cobweb slowdown; web-ticks=%d; horizontal=%.3f; " +
                                "vertical=%.3f; samples=%d",
                        state.webTicks, horizontalDistance, dy, state.noWebSamples);
                state.noWebSamples = 0;
            }

            // Phase/collision penetration remains a separate review signal.
            boolean penetrating = !world.isBlockSpaceEmpty(player, player.getBoundingBox());
            state.phaseSamples = penetrating ? Math.min(32, state.phaseSamples + 1) : 0;
            if (state.phaseSamples >= 4
                    && now - state.lastPhaseReport >= 2_500_000_000L) {
                state.lastPhaseReport = now;
                phaseReport = true;
                phaseEvidence = String.format(Locale.ROOT,
                        "player bounding box intersects block collision space for %d consecutive samples",
                        state.phaseSamples);
            }

            boolean pendingSpeedExcess = !PACKET_PREDICTION_OWNS_SPEED_SPIDER_NOWEB && BaranConfig.isSpeedCheckEnabled()
                    && horizontalDistance > absoluteEnvelope + 0.12D;
            boolean pendingNoWebMovement = insideCobweb && state.webTicks >= 1
                    && (horizontalDistance > 0.16D || Math.abs(dy) > 0.10D);
            boolean suspiciousMovement = pendingSpeedExcess || unsupportedWallAscent
                    || pendingNoWebMovement || noWebOutlier || verticalOutlier;
            if (!suspiciousMovement) {
                state.lastSafePosition = position;
            }

            // A confirmed native movement check triggers a small, server-side
            // setback. This is separate from auto-ban and is configurable.
            if (BaranConfig.isMovementSetbackEnabled()
                    && (flyReport || speedReport || wallReport || noWebReport)) {
                setbackPosition = state.lastSafePosition != null ? state.lastSafePosition : state.lastPosition;
                state.resetMotion(setbackPosition, world);
            } else {
                state.lastHorizontalSpeed = horizontalDistance;
                state.lastVerticalDelta = dy;
                state.lastPosition = position;
                state.lastWorld = world;
            }
        }

        if (setbackPosition != null) {
            applyMovementSetback(player, setbackPosition);
        }
        if (speedReport) submit(player, "Physics_Speed", speedEvidence + (setbackPosition == null ? "" : "; setback=applied"));
        if (flyReport) submit(player, "Physics_Fly", flyEvidence + (setbackPosition == null ? "" : "; setback=applied"));
        if (wallReport) submit(player, "Physics_Spider", wallEvidence + (setbackPosition == null ? "" : "; setback=applied"));
        if (noWebReport) submit(player, "Physics_NoWeb", noWebEvidence + (setbackPosition == null ? "" : "; setback=applied"));
        if (phaseReport) submit(player, "Phase", phaseEvidence);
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
                    if (world.getBlockState(new BlockPos(x, y, z)).isOf(Blocks.COBWEB)) return true;
                }
            }
        }
        return false;
    }

    private static void applyMovementSetback(ServerPlayerEntity player, Vec3d position) {
        if (position == null || player.networkHandler == null) return;
        player.networkHandler.requestTeleport(
                position.x, position.y, position.z, player.getYaw(), player.getPitch());
        player.setVelocity(Vec3d.ZERO);
    }

    private static boolean movementEligible(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.isGliding()
                && !player.isClimbing()
                && !player.hasVehicle()
                && !player.isSleeping()
                && !player.hasStatusEffect(StatusEffects.LEVITATION)
                && !player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                && !player.hasStatusEffect(StatusEffects.DOLPHINS_GRACE);
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return player != null && player.isAlive() && !player.isCreative()
                && !player.isSpectator() && !player.hasVehicle() && !player.isSleeping();
    }

    private static Classification classify(String source) {
        String name = source.toLowerCase(Locale.ROOT);
        // Server-accepted consumable/action telemetry is supporting evidence for
        // client modules whose actions are not covered by movement or attack checks.
        if (name.contains("crystal")) {
            return new Classification(Domain.COMBAT, "crystal-item-use", 1.15D);
        }
        if (name.contains("anchor")) {
            return new Classification(Domain.INTERACTION, "anchor-item-use", 1.15D);
        }
        if (name.contains("firework")) {
            return new Classification(Domain.MOVEMENT, "glide-boost-use", 1.15D);
        }
        if (name.contains("potion") || name.contains("experience")) {
            return new Classification(Domain.PROTOCOL, "consumable-use", 1.15D);
        }
        if (name.contains("projectile")) {
            return new Classification(Domain.INTERACTION, "projectile-item-use", 1.15D);
        }
        if (name.equals("physics_speed") || name.equals("physics_spider")
                || name.equals("physics_noweb") || name.equals("physics_fly")) {
            String family = name.contains("speed") ? "horizontal-friction"
                    : name.contains("spider") ? "wall-collision"
                    : name.contains("noweb") ? "web-contact" : "vertical-physics";
            return new Classification(Domain.MOVEMENT, family, 2.50D);
        }

        if (name.contains("badpacket") || name.contains("packetsequence")
                || name.contains("invalidpacket") || name.contains("protocol")) {
            return new Classification(Domain.PROTOCOL, "packet-sequence", 1.20D);
        }

        if (name.contains("reach")) {
            return new Classification(name.contains("block") ? Domain.INTERACTION : Domain.COMBAT,
                    name.contains("block") ? "block-range" : "entity-range", 1.20D);
        }
        if (name.contains("phase")) {
            return new Classification(Domain.MOVEMENT, "collision-penetration", 1.30D);
        }
        if (name.contains("fastplace")) {
            return new Classification(Domain.INTERACTION, "placement-cadence", 1.20D);
        }
        if (name.contains("scaffold") || name.contains("tower")) {
            return new Classification(Domain.INTERACTION, "placement-geometry", 1.15D);
        }
        if (name.contains("oreminingpattern")) {
            return new Classification(Domain.WORLD, "ore-mining-pattern", 1.10D);
        }
        if (name.contains("fastbreak")) {
            return new Classification(Domain.WORLD, "mining-rate", 1.20D);
        }
        if (name.contains("nuker")) {
            return new Classification(Domain.WORLD, "area-mining", 1.20D);
        }
        if (name.contains("xray")) {
            return new Classification(Domain.WORLD, "hidden-data-access", 1.15D);
        }
        if (name.contains("autoclicker") || name.contains("fastclick") || name.contains("click")) {
            return new Classification(Domain.COMBAT, "attack-cadence", 1.30D);
        }
        if (name.contains("killaura") || name.contains("aim") || name.contains("rotation")
                || name.contains("targetlock") || name.contains("hitangle")) {
            return new Classification(Domain.COMBAT, "aim-target-tracking", 1.35D);
        }
        if (name.contains("velocity") || name.contains("knockback")) {
            return new Classification(Domain.COMBAT, "velocity-response", 1.15D);
        }
        if (name.contains("fly") || name.contains("spider") || name.contains("speed")
                || name.contains("simulation") || name.contains("timer")
                || name.contains("noslow") || name.contains("elytra")
                || name.contains("movement") || name.contains("physics")) {
            String family;
            if (name.contains("fly") || name.contains("vertical")) family = "vertical-physics";
            else if (name.contains("spider") || name.contains("wall")) family = "wall-collision";
            else if (name.contains("timer")) family = "movement-timing";
            else if (name.contains("noslow")) family = "slowdown-physics";
            else if (name.contains("elytra") || name.contains("glide")) family = "glide-physics";
            else if (name.contains("speed") || name.contains("friction") || name.contains("horizontal")) family = "horizontal-friction";
            else family = "movement-simulation";
            double weight = name.startsWith("grim_") ? 1.45D : 1.20D;
            return new Classification(Domain.MOVEMENT, family, weight);
        }

        if (name.contains("noweb") || name.contains("webmove")) {
            return new Classification(Domain.MOVEMENT, "web-contact", 1.45D);
        }
        if (name.contains("nofall") || name.contains("groundspoof")) {
            return new Classification(Domain.MOVEMENT, "vertical-physics", 1.20D);
        }
        if (name.contains("inventory") || name.contains("fastuse") || name.contains("fastheal")) {
            return new Classification(Domain.PROTOCOL, "item-interaction-sequence", 1.10D);
        }
        if (name.startsWith("grim_")) {
            return new Classification(Domain.MOVEMENT, "grim-general-simulation", 1.35D);
        }

        return null;
    }

    private static Evaluation evaluate(Domain domain, ArrayDeque<Observation> history) {
        Set<String> families = new HashSet<>();
        Set<String> sources = new HashSet<>();
        Map<String, Integer> repeats = new java.util.HashMap<>();
        double score = 0.0D;
        for (Observation observation : history) {
            families.add(observation.family);
            sources.add(observation.source);
            repeats.merge(observation.source, 1, Integer::sum);
            score += observation.weight;
        }
        int maxRepeats = repeats.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        int requiredFamilies;
        double threshold;
        int repeatedThreshold;
        switch (domain) {
            case MOVEMENT -> {
                requiredFamilies = 2;
                threshold = 2.35D;
                repeatedThreshold = 2;
            }
            case COMBAT -> {
                requiredFamilies = 2;
                threshold = 2.45D;
                repeatedThreshold = 3;
            }
            case INTERACTION -> {
                requiredFamilies = 2;
                threshold = 2.10D;
                repeatedThreshold = 2;
            }
            case PROTOCOL -> {
                requiredFamilies = 2;
                threshold = 2.35D;
                repeatedThreshold = 3;
            }
            case WORLD -> {
                requiredFamilies = 2;
                threshold = 2.20D;
                repeatedThreshold = 3;
            }
            default -> throw new IllegalStateException("Unknown detection domain " + domain);
        }

        double repeatBonus = (domain == Domain.INTERACTION || domain == Domain.MOVEMENT) ? 0.20D : 0.95D;
        boolean independentAgreement = families.size() >= requiredFamilies && score >= threshold;
        boolean sustainedSingleSource = maxRepeats >= repeatedThreshold && score >= threshold + repeatBonus;
        boolean highConfidenceNativeMovement = domain == Domain.MOVEMENT
                && history.stream().anyMatch(observation -> observation.weight >= 2.35D);
        // Grim has already applied its internal violation-level threshold before
        // calling Check.alert. Do not require a second, slower BaranAC evidence
        // cycle to forward an individual successful Grim check alert.
        boolean trustedGrimAlert = history.stream()
                .anyMatch(observation -> observation.source.startsWith("grim_"));
        return new Evaluation(independentAgreement || sustainedSingleSource
                || highConfidenceNativeMovement || trustedGrimAlert,
                score, families.size(), sources, history);
    }

    private static void trim(ArrayDeque<Observation> history, long now) {
        while (!history.isEmpty() && now - history.peekFirst().time > EVIDENCE_WINDOW_NANOS) {
            history.removeFirst();
        }
    }

    private static String normalize(String source) {
        if (source == null || source.isBlank()) return "Unknown";
        return source.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    private static String clean(String value) {
        if (value == null) return "";
        String clean = value.replace((char) 10, ' ').replace((char) 13, ' ').replace('|', '/').trim();
        return clean.length() > 150 ? clean.substring(0, 147) + "..." : clean;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class PlayerState {
        private final EnumMap<Domain, ArrayDeque<Observation>> history = new EnumMap<>(Domain.class);
        private final EnumMap<Domain, Long> lastDomainEmission = new EnumMap<>(Domain.class);
        private final Map<String, Long> lastSourceTimes = new ConcurrentHashMap<>();
        private final ArrayDeque<Long> movementPacketTimes = new ArrayDeque<>();

        private ServerWorld lastWorld;
        private Vec3d lastPosition;
        private Vec3d lastSafePosition;
        private double lastHorizontalSpeed;
        private double lastVerticalDelta;
        private int airTicks;
        private int groundedTicks;
        private int flySamples;
        private int wallSamples;
        private int speedSamples;
        private int noWebSamples;
        private int webTicks;
        private int phaseSamples;
        private long lastPhaseReport;
        private long lastFlyReport;
        private long lastWallReport;
        private long lastSpeedReport;
        private long lastNoWebReport;
        private long lastTimerReport;

        private PlayerState() {
            for (Domain domain : Domain.values()) {
                history.put(domain, new ArrayDeque<>());
                lastDomainEmission.put(domain, 0L);
            }
        }

        private void resetMotion(Vec3d position, ServerWorld world) {
            lastPosition = position;
            lastSafePosition = position;
            lastWorld = world;
            lastHorizontalSpeed = 0.0D;
            lastVerticalDelta = 0.0D;
            airTicks = 0;
            groundedTicks = 0;
            flySamples = 0;
            wallSamples = 0;
            speedSamples = 0;
            noWebSamples = 0;
            webTicks = 0;
            phaseSamples = 0;
        }
    }

    private enum Domain {
        MOVEMENT("Unified_Movement"),
        COMBAT("Unified_Combat"),
        INTERACTION("Unified_Interaction"),
        PROTOCOL("Unified_Protocol"),
        WORLD("Unified_World");

        private final String storageKey;
        Domain(String storageKey) { this.storageKey = storageKey; }
    }

    private record Classification(Domain domain, String family, double weight) {}
    private record Observation(long time, String source, String family, double weight, String details) {}

    private record Evaluation(boolean confirmed, double score, int familyCount,
                              Set<String> sources, ArrayDeque<Observation> observations) {
        private String describe(Domain domain) {
            StringBuilder details = new StringBuilder("unified=")
                    .append(domain.name().toLowerCase(Locale.ROOT))
                    .append("; score=").append(String.format(Locale.ROOT, "%.2f", score))
                    .append("; families=").append(familyCount)
                    .append("; sources=").append(String.join(",", sources))
                    .append("; evidence=");
            int appended = 0;
            for (Observation observation : observations) {
                if (observation.details.isBlank()) continue;
                if (appended++ > 0) details.append(" / ");
                details.append(observation.source).append(": ").append(observation.details);
                if (details.length() > 360) break;
            }
            return details.toString();
        }
    }
}
