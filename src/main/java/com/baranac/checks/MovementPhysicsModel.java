package com.baranac.checks;

import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;

/**
 * Vanilla-aligned horizontal player movement model for Minecraft 1.21.4.
 * Ground acceleration uses the effective server movement-speed attribute.
 * Air acceleration uses PlayerEntity.getOffGroundSpeed(), read from the live
 * vanilla player instance through a Mixin invoker.
 */
final class MovementPhysicsModel {
    private static final double GROUND_ACCELERATION_FACTOR = 0.21600002D;
    private static final double HORIZONTAL_AIR_DRAG = 0.91D;

    private MovementPhysicsModel() {}

    static Vec3d inputDirection(PlayerInput input, float yawDegrees) {
        if (input == null) return Vec3d.ZERO;

        double forward = (input.forward() ? 1.0D : 0.0D)
                - (input.backward() ? 1.0D : 0.0D);
        double sideways = (input.right() ? 1.0D : 0.0D)
                - (input.left() ? 1.0D : 0.0D);

        double magnitudeSquared = forward * forward + sideways * sideways;
        if (magnitudeSquared < 1.0E-8D) return Vec3d.ZERO;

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
     * Ground: vanilla friction-adjusted movement attribute.
     * Air: the player's actual vanilla off-ground input speed, not
     * MOVEMENT_SPEED * 0.02 (which underestimates player air acceleration).
     */
    static double acceleration(double movementAttribute, double offGroundSpeed,
                               boolean sneaking, double sneakSpeedAttribute,
                               boolean grounded, double slipperiness,
                               double itemUseMultiplier) {
        double effectiveMovement;
        if (grounded) {
            effectiveMovement = clamp(movementAttribute, 0.001D, 4.0D);
            if (sneaking) {
                effectiveMovement *= clamp(sneakSpeedAttribute, 0.05D, 1.0D);
            }
            double friction = Math.max(0.10D, slipperiness);
            effectiveMovement *= GROUND_ACCELERATION_FACTOR
                    / (friction * friction * friction);
        } else {
            effectiveMovement = clamp(offGroundSpeed, 0.0D, 1.0D);
        }

        return clamp(effectiveMovement
                * clamp(itemUseMultiplier, 0.10D, 1.0D), 0.0D, 1.5D);
    }

    /**
     * Advances vector momentum for the requested number of unchanged-input
     * ticks. The caller must rebase instead when input or yaw changed mid-gap.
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
