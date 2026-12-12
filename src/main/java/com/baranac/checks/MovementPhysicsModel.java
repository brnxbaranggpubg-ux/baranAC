package com.baranac.checks;

import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;

/**
 * Vector movement model for Minecraft 1.21.4.
 *
 * Vanilla normalizes the full two-axis input before rotating it by yaw.
 * Therefore diagonal input has unit length, not 1/sqrt(2) speed. Sprint and
 * potion modifiers are already reflected in the effective MOVEMENT_SPEED
 * attribute supplied by the server, so they must not be multiplied twice.
 */
final class MovementPhysicsModel {
    private static final double GROUND_ACCELERATION_FACTOR = 0.21600002D;
    private static final double AIR_ACCELERATION_FACTOR = 0.02D;
    private static final double HORIZONTAL_AIR_DRAG = 0.91D;

    private MovementPhysicsModel() {}

    /**
     * Converts the PlayerInput axes to a normalized world-space direction.
     * Minecraft yaw 0 faces +Z; positive yaw rotates toward -X.
     */
    static Vec3d inputDirection(PlayerInput input, float yawDegrees) {
        if (input == null) return Vec3d.ZERO;

        double forward = (input.forward() ? 1.0D : 0.0D)
                - (input.backward() ? 1.0D : 0.0D);
        double sideways = (input.right() ? 1.0D : 0.0D)
                - (input.left() ? 1.0D : 0.0D);

        double magnitudeSquared = forward * forward + sideways * sideways;
        if (magnitudeSquared < 1.0E-8D) return Vec3d.ZERO;

        // Vanilla normalizes combined forward/sideways input to length 1.
        double inverseLength = 1.0D / Math.sqrt(magnitudeSquared);
        forward *= inverseLength;
        sideways *= inverseLength;

        double yaw = Math.toRadians(yawDegrees);
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);

        double worldX = sideways * cos - forward * sin;
        double worldZ = forward * cos + sideways * sin;
        return new Vec3d(worldX, 0.0D, worldZ);
    }

    static double horizontalDrag(double slipperiness, boolean grounded) {
        if (!grounded) return HORIZONTAL_AIR_DRAG;
        return clamp(slipperiness * HORIZONTAL_AIR_DRAG, 0.10D, 0.995D);
    }

    /**
     * Calculates per-tick acceleration. MOVEMENT_SPEED already includes
     * sprint and potion modifiers. The sneak attribute is applied only while
     * sneaking; no second sprint multiplier is added here.
     */
    static double acceleration(double movementAttribute, boolean sneaking,
                               double sneakSpeedAttribute, boolean grounded,
                               double slipperiness, double itemUseMultiplier) {
        double effectiveMovement = clamp(movementAttribute, 0.001D, 4.0D);
        if (sneaking) {
            effectiveMovement *= clamp(sneakSpeedAttribute, 0.05D, 1.0D);
        }

        double movementFactor;
        if (grounded) {
            double friction = Math.max(0.10D, slipperiness);
            movementFactor = GROUND_ACCELERATION_FACTOR / (friction * friction * friction);
        } else {
            movementFactor = AIR_ACCELERATION_FACTOR;
        }

        return clamp(effectiveMovement * movementFactor
                * clamp(itemUseMultiplier, 0.10D, 1.0D), 0.0D, 1.5D);
    }

    /**
     * Simulates one or more vanilla-like horizontal movement steps. For each
     * step, input acceleration is applied first, that velocity produces the
     * displacement, then horizontal friction is applied to the carried velocity.
     */
    static Prediction simulate(Vec3d initialVelocity, Vec3d inputDirection,
                               double acceleration, double drag, int ticks) {
        int safeTicks = Math.max(1, Math.min(20, ticks));
        Vec3d velocity = horizontal(initialVelocity);
        Vec3d direction = horizontal(inputDirection);
        Vec3d totalDisplacement = Vec3d.ZERO;
        double safeDrag = clamp(drag, 0.10D, 0.995D);
        double safeAcceleration = clamp(acceleration, 0.0D, 1.5D);

        for (int tick = 0; tick < safeTicks; tick++) {
            velocity = velocity.add(direction.multiply(safeAcceleration));
            totalDisplacement = totalDisplacement.add(velocity);
            velocity = new Vec3d(velocity.x * safeDrag, 0.0D, velocity.z * safeDrag);
        }

        return new Prediction(totalDisplacement, velocity);
    }

    static Vec3d horizontal(Vec3d vector) {
        return vector == null ? Vec3d.ZERO : new Vec3d(vector.x, 0.0D, vector.z);
    }

    static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    record Prediction(Vec3d displacement, Vec3d endingVelocity) {}
}
