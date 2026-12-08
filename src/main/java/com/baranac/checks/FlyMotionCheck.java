package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabric-native survival flight check.
 *
 * Tracks server-observed vertical movement against vanilla player gravity.
 * This intentionally does not copy Bukkit/PacketEvents classes from the
 * uploaded plugin archives: those APIs cannot run inside a Fabric server mod.
 */
public final class FlyMotionCheck {
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private static final double GRAVITY_PER_TICK = 0.08D;
    private static final double AIR_DRAG = 0.98D;
    private static final double MIN_GRAVITY_ERROR = 0.065D;
    private static final double MAX_TELEPORT_DELTA = 3.0D;
    private static final int MIN_AIR_TICKS = 5;
    private static final int REQUIRED_SUSPICIOUS_TICKS = 6;
    private static final long FLAG_COOLDOWN_NANOS = 8_000_000_000L;

    private FlyMotionCheck() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(FlyMotionCheck::onWorldTick);
    }

    private static void onWorldTick(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            UUID id = player.getUuid();
            State state = STATES.computeIfAbsent(id, ignored -> new State(player.getY()));

            double y = player.getY();
            double deltaY = y - state.lastY;

            if (!eligible(player)) {
                state.resetMotion(y);
                if (player.isOnGround()) state.rememberSafePosition(player);
                continue;
            }

            // Server teleports, respawns, dimension transitions and large corrections
            // must not be interpreted as a movement prediction sample.
            if (Math.abs(deltaY) > MAX_TELEPORT_DELTA) {
                state.resetMotion(y);
                continue;
            }

            if (player.isOnGround()) {
                state.resetMotion(y);
                state.rememberSafePosition(player);
                continue;
            }

            state.airTicks++;

            // Vanilla's ordinary airborne vertical update is (previousYVelocity - 0.08) * 0.98.
            // Jump impulses, knockback and piston pushes may create one unusual sample; requiring
            // a sustained sequence avoids flagging those single-tick events.
            double predictedDeltaY = (state.lastDeltaY - GRAVITY_PER_TICK) * AIR_DRAG;
            double gravityError = Math.abs(deltaY - predictedDeltaY);

            boolean unsupportedHover = state.airTicks >= MIN_AIR_TICKS
                    && deltaY >= -0.02D && deltaY <= 0.025D
                    && gravityError >= MIN_GRAVITY_ERROR;

            boolean unsupportedAscent = state.airTicks >= MIN_AIR_TICKS
                    && deltaY > 0.08D
                    && state.lastDeltaY > 0.08D
                    && gravityError >= MIN_GRAVITY_ERROR;

            boolean suspicious = unsupportedHover || unsupportedAscent;
            state.suspiciousTicks = suspicious ? state.suspiciousTicks + 1 : 0;

            if (state.suspiciousTicks >= REQUIRED_SUSPICIOUS_TICKS) {
                long now = System.nanoTime();
                if (now - state.lastFlagAt >= FLAG_COOLDOWN_NANOS) {
                    state.lastFlagAt = now;
                    PlayerViolationService.flag(player, "Fly",
                            String.format(java.util.Locale.ROOT,
                                    "havada=%d dy=%.3f beklenen=%.3f sapma=%.3f",
                                    state.airTicks, deltaY, predictedDeltaY, gravityError));
                }
                state.suspiciousTicks = 0;
            }

            // A valid ballistic sample becomes the next baseline. Keep the last known
            // server-grounded location for diagnostics and future safe recovery logic.
            if (!suspicious && gravityError < MIN_GRAVITY_ERROR) {
                state.lastDeltaY = deltaY;
            } else {
                state.lastDeltaY = deltaY;
            }
            state.lastY = y;
        }
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.isGliding()
                && !player.isSwimming()
                && !player.isTouchingWater()
                && !player.isClimbing()
                && !player.hasVehicle()
                && !player.isSleeping()
                && !player.hasStatusEffect(StatusEffects.LEVITATION)
                && !player.hasStatusEffect(StatusEffects.SLOW_FALLING);
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private static final class State {
        private double lastY;
        private double lastDeltaY;
        private int airTicks;
        private int suspiciousTicks;
        private long lastFlagAt;
        @SuppressWarnings("unused")
        private double safeX, safeY, safeZ;

        private State(double initialY) {
            lastY = initialY;
            safeY = initialY;
        }

        private void resetMotion(double y) {
            lastY = y;
            lastDeltaY = 0.0D;
            airTicks = 0;
            suspiciousTicks = 0;
        }

        private void rememberSafePosition(ServerPlayerEntity player) {
            safeX = player.getX();
            safeY = player.getY();
            safeZ = player.getZ();
        }
    }
}
