package com.baranac.checks;

import net.minecraft.util.PlayerInput;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementPhysicsModelTest {
    @Test
    void diagonalInputIsNormalized() {
        PlayerInput diagonal = new PlayerInput(true, false, false, true, false, false, true);
        assertEquals(1.0D / Math.sqrt(2.0D),
                MovementPhysicsModel.inputStrength(diagonal), 1.0E-9D);
    }

    @Test
    void opposingInputsCancel() {
        PlayerInput opposed = new PlayerInput(true, true, false, false, false, false, false);
        assertEquals(0.0D, MovementPhysicsModel.inputStrength(opposed), 1.0E-9D);
    }

    @Test
    void effectiveMovementAttributeScalesSpeedPotionWithoutHardcodedDoubleApplication() {
        double base = MovementPhysicsModel.acceleration(
                0.10D, 1.0D, false, false, 0.30D, true, 0.60D, 1.0D);
        double speedOne = MovementPhysicsModel.acceleration(
                0.12D, 1.0D, false, false, 0.30D, true, 0.60D, 1.0D);
        double speedTwo = MovementPhysicsModel.acceleration(
                0.14D, 1.0D, false, false, 0.30D, true, 0.60D, 1.0D);

        assertEquals(1.20D, speedOne / base, 1.0E-9D);
        assertEquals(1.40D, speedTwo / base, 1.0E-9D);
    }

    @Test
    void slownessAndSneakReduceAccelerationWhileSprintIncreasesIt() {
        double normal = MovementPhysicsModel.acceleration(
                0.10D, 1.0D, false, false, 0.30D, true, 0.60D, 1.0D);
        double slowness = MovementPhysicsModel.acceleration(
                0.07D, 1.0D, false, false, 0.30D, true, 0.60D, 1.0D);
        double sneak = MovementPhysicsModel.acceleration(
                0.10D, 1.0D, false, true, 0.30D, true, 0.60D, 1.0D);
        double sprint = MovementPhysicsModel.acceleration(
                0.10D, 1.0D, true, false, 0.30D, true, 0.60D, 1.0D);

        assertTrue(slowness < normal);
        assertEquals(normal * 0.30D, sneak, 1.0E-9D);
        assertEquals(normal * 1.30D, sprint, 1.0E-9D);
    }

    @Test
    void inputAndGroundFrictionChangePredictedDistance() {
        double stoneDrag = MovementPhysicsModel.horizontalDrag(0.60D, true);
        double iceDrag = MovementPhysicsModel.horizontalDrag(0.98D, true);
        assertTrue(iceDrag > stoneDrag);

        var stone = MovementPhysicsModel.simulate(0.20D, stoneDrag, 0.10D, 5);
        var ice = MovementPhysicsModel.simulate(0.20D, iceDrag, 0.03D, 5);
        assertTrue(ice.distance() > stone.distance());
    }

    @Test
    void predictionIsBoundedToRequestedTicks() {
        var one = MovementPhysicsModel.simulate(0.0D, 0.91D, 0.10D, 1);
        var many = MovementPhysicsModel.simulate(0.0D, 0.91D, 0.10D, 50);
        var twenty = MovementPhysicsModel.simulate(0.0D, 0.91D, 0.10D, 20);

        assertTrue(one.distance() > 0.0D);
        assertEquals(twenty.distance(), many.distance(), 1.0E-9D);
    }
}
