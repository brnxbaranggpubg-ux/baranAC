package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Detects sustained wall ascent that is inconsistent with ordinary airborne gravity. */
public final class SpiderClimbCheck {
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    private static final double MIN_UPWARD_DELTA = 0.12D;
    private static final double MAX_UPWARD_DELTA = 0.75D;
    private static final double GRAVITY_PER_TICK = 0.08D;
    private static final double AIR_DRAG = 0.98D;
    private static final double MIN_GRAVITY_ERROR = 0.055D;
    private static final double MAX_TELEPORT_DELTA = 3.0D;
    private static final int REQUIRED_CONSECUTIVE_TICKS = 5;
    private static final long FLAG_COOLDOWN_MS = 10_000L;

    private SpiderClimbCheck() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(SpiderClimbCheck::onWorldTick);
    }

    private static void onWorldTick(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            UUID id = player.getUuid();
            State state = STATES.computeIfAbsent(id, ignored -> new State(player.getY()));
            double currentY = player.getY();
            double deltaY = currentY - state.lastY;

            if (!eligible(player) || Math.abs(deltaY) > MAX_TELEPORT_DELTA || player.isOnGround()) {
                state.resetMotion(currentY);
                continue;
            }

            double predictedDeltaY = (state.lastDeltaY - GRAVITY_PER_TICK) * AIR_DRAG;
            double gravityError = Math.abs(deltaY - predictedDeltaY);
            boolean unsupportedWallAscent = player.horizontalCollision
                    && deltaY >= MIN_UPWARD_DELTA
                    && deltaY <= MAX_UPWARD_DELTA
                    && gravityError >= MIN_GRAVITY_ERROR;

            state.upwardWallTicks = unsupportedWallAscent ? state.upwardWallTicks + 1 : 0;
            state.lastY = currentY;
            state.lastDeltaY = deltaY;

            long now = System.currentTimeMillis();
            if (state.upwardWallTicks >= REQUIRED_CONSECUTIVE_TICKS
                    && now - state.lastFlagAt >= FLAG_COOLDOWN_MS) {
                state.lastFlagAt = now;
                state.upwardWallTicks = 0;
                PlayerViolationService.flag(player, "Spider",
                        String.format(java.util.Locale.ROOT,
                                "wall-contact upward ascent dy=%.3f gravity-error=%.3f ticks=%d",
                                deltaY, gravityError, REQUIRED_CONSECUTIVE_TICKS));
            }
        }
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && !player.isCreative() && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.isGliding() && !player.isSwimming()
                && !player.isTouchingWater() && !player.isClimbing()
                && !player.hasVehicle()
                && !player.hasStatusEffect(StatusEffects.LEVITATION)
                && !player.hasStatusEffect(StatusEffects.SLOW_FALLING);
    }

    public static void clear(UUID playerId) { STATES.remove(playerId); }

    private static final class State {
        private double lastY;
        private double lastDeltaY;
        private int upwardWallTicks;
        private long lastFlagAt;
        private State(double initialY) { lastY = initialY; }
        private void resetMotion(double y) {
            lastY = y;
            lastDeltaY = 0.0D;
            upwardWallTicks = 0;
        }
    }
}
