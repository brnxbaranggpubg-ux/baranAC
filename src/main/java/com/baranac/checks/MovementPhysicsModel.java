package com.baranac.checks;

import net.minecraft.util.PlayerInput;

/**
 * Small, deterministic part of the 1.21.4 player movement predictor.
 *
 * The current MOVEMENT_SPEED attribute is supplied by the server, so status
 * effect modifiers (including Speed and Slowness) are already reflected.
 * Ground acceleration and friction use the vanilla 1.21.4 movement model's
 * normal-block constants; unusual modes are handled by the caller.
 */
final class MovementPhysicsModel {
    private static final double GROUND_ACCELERATION_BASE = 0.16277136D;
    private static final double AIR_ACCELERATION_SCALE = 0.02D;
    private static final double HORIZONTAL_AIR_DRAG = 0.91D;

    private MovementPhysicsModel() {}

    static double inputStrength(PlayerInput input) {
        if (input == null) return 0.0D;
        int forward = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
        int sideways = (input.right() ? 1 : 0) - (input.left() ? 1 : 0);
        if (forward == 0 && sideways == 0) return 0.0D;
        return Math.min(1.0D, 1.0D / Math.sqrt(forward * forward + sideways * sideways));
    }

    static double horizontalDrag(double slipperiness, boolean grounded) {
        if (!grounded) return HORIZONTAL_AIR_DRAG;
        return clamp(slipperiness * HORIZONTAL_AIR_DRAG, 0.20D, 0.985D);
    }

    static double acceleration(double movementAttribute, double inputStrength,
                               boolean sprinting, boolean sneaking,
                               double sneakSpeedAttribute, boolean grounded,
                               double slipperiness, double itemUseMultiplier) {
        if (inputStrength <= 0.0D) return 0.0D;

        double stanceMultiplier = sneaking
                ? clamp(sneakSpeedAttribute, 0.05D, 1.0D)
                : sprinting ? 1.30D : 1.0D;
        double groundDrag = horizontalDrag(slipperiness, true);
        double groundAccelerationScale = GROUND_ACCELERATION_BASE
                / (groundDrag * groundDrag * groundDrag);
        double movementModeScale = grounded
                ? groundAccelerationScale : AIR_ACCELERATION_SCALE;

        return clamp(movementAttribute, 0.001D, 4.0D)
                * movementModeScale
                * stanceMultiplier
                * inputStrength
                * clamp(itemUseMultiplier, 0.10D, 1.0D);
    }

    static Prediction simulate(double initialSpeed, double drag, double acceleration, int ticks) {
        int safeTicks = Math.max(1, Math.min(20, ticks));
        double speed = Math.max(0.0D, initialSpeed);
        double distance = 0.0D;

        for (int tick = 0; tick < safeTicks; tick++) {
            speed = speed * clamp(drag, 0.10D, 0.995D) + Math.max(0.0D, acceleration);
            distance += speed;
        }

        return new Prediction(distance, speed);
    }

    static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    record Prediction(double distance, double endingSpeed) {}
}
