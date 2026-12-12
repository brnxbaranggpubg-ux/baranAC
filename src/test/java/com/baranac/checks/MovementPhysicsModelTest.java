package com.baranac.checks;

import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementPhysicsModelTest {
    @Test
    void diagonalInputIsNormalizedToUnitLength() {
        PlayerInput diagonal = new PlayerInput(true, false, false, true, false, false, true);
        Vec3d direction = MovementPhysicsModel.inputDirection(diagonal, 0.0F);

        assertEquals(1.0D, Math.hypot(direction.x, direction.z), 1.0E-9D);
        assertEquals(1.0D / Math.sqrt(2.0D), direction.z, 1.0E-9D);
        assertEquals(1.0D / Math.sqrt(2.0D), direction.x, 1.0E-9D);
    }

    @Test
    void yawRotatesInputIntoWorldSpace() {
        PlayerInput forward = new PlayerInput(true, false, false, false, false, false, true);
        Vec3d facingSouth = MovementPhysicsModel.inputDirection(forward, 0.0F);
        Vec3d facingWest = MovementPhysicsModel.inputDirection(forward, 90.0F);

        assertEquals(0.0D, facingSouth.x, 1.0E-9D);
        assertEquals(1.0D, facingSouth.z, 1.0E-9D);
        assertEquals(-1.0D, facingWest.x, 1.0E-9D);
        assertEquals(0.0D, facingWest.z, 1.0E-9D);
    }

    @Test
    void opposingInputsCancel() {
        PlayerInput opposed = new PlayerInput(true, true, false, false, false, false, false);
        assertEquals(Vec3d.ZERO, MovementPhysicsModel.inputDirection(opposed, 0.0F));
    }

    @Test
    void effectiveMovementAttributeScalesGroundSpeedPotionOnce() {
        double base = MovementPhysicsModel.acceleration(
                0.10D, 0.02D, false, 0.30D, true, 0.60D, 1.0D);
        double speedOne = MovementPhysicsModel.acceleration(
                0.12D, 0.02D, false, 0.30D, true, 0.60D, 1.0D);
        double speedTwo = MovementPhysicsModel.acceleration(
                0.14D, 0.02D, false, 0.30D, true, 0.60D, 1.0D);

        assertEquals(1.20D, speedOne / base, 1.0E-9D);
        assertEquals(1.40D, speedTwo / base, 1.0E-9D);
    }

    @Test
    void airAccelerationUsesLiveVanillaOffGroundSpeed() {
        double normalAir = MovementPhysicsModel.acceleration(
                0.10D, 0.02D, false, 0.30D, false, 0.60D, 1.0D);
        double highMovementAttributeAir = MovementPhysicsModel.acceleration(
                0.30D, 0.02D, false, 0.30D, false, 0.60D, 1.0D);

        assertEquals(0.02D, normalAir, 1.0E-9D);
        assertEquals(normalAir, highMovementAttributeAir, 1.0E-9D);
    }

    @Test
    void sprintModifierIsNotMultipliedTwice() {
        double normal = MovementPhysicsModel.acceleration(
                0.10D, 0.02D, false, 0.30D, true, 0.60D, 1.0D);
        double sprintAttribute = MovementPhysicsModel.acceleration(
                0.13D, 0.02D, false, 0.30D, true, 0.60D, 1.0D);
        assertEquals(normal * 1.30D, sprintAttribute, 1.0E-9D);
    }

    @Test
    void sneakingAndItemUseSlowGroundMovement() {
        double normal = MovementPhysicsModel.acceleration(
                0.10D, 0.02D, false, 0.30D, true, 0.60D, 1.0D);
        double sneaking = MovementPhysicsModel.acceleration(
                0.10D, 0.02D, true, 0.30D, true, 0.60D, 1.0D);
        double usingItem = MovementPhysicsModel.acceleration(
                0.10D, 0.02D, false, 0.30D, true, 0.60D, 0.20D);

        assertEquals(normal * 0.30D, sneaking, 1.0E-9D);
        assertEquals(normal * 0.20D, usingItem, 1.0E-9D);
    }

    @Test
    void reverseInputBrakesExistingVectorVelocityInsteadOfReusingSpeedMagnitude() {
        PlayerInput backward = new PlayerInput(false, true, false, false, false, false, false);
        Vec3d backwardDirection = MovementPhysicsModel.inputDirection(backward, 0.0F);

        var prediction = MovementPhysicsModel.simulate(
                new Vec3d(0.0D, 0.0D, 0.20D),
                backwardDirection,
                0.10D,
                0.546D,
                1);

        assertTrue(prediction.displacement().z > 0.0D);
        assertTrue(prediction.endingVelocity().z < prediction.displacement().z);
        assertTrue(prediction.endingVelocity().z < 0.20D * 0.546D);
    }

    @Test
    void stableInputCanBeSimulatedAcrossSeveralTicks() {
        PlayerInput forward = new PlayerInput(true, false, false, false, false, false, true);
        Vec3d direction = MovementPhysicsModel.inputDirection(forward, 0.0F);
        var oneTick = MovementPhysicsModel.simulate(Vec3d.ZERO, direction, 0.02D, 0.91D, 1);
        var threeTicks = MovementPhysicsModel.simulate(Vec3d.ZERO, direction, 0.02D, 0.91D, 3);

        assertTrue(threeTicks.displacement().length() > oneTick.displacement().length());
        assertTrue(threeTicks.endingVelocity().length() > oneTick.endingVelocity().length());
    }

    @Test
    void iceCarriesMoreVelocityThanStone() {
        double stoneDrag = MovementPhysicsModel.horizontalDrag(0.60D, true);
        double iceDrag = MovementPhysicsModel.horizontalDrag(0.98D, true);

        var stone = MovementPhysicsModel.simulate(
                new Vec3d(0.0D, 0.0D, 0.20D), Vec3d.ZERO, 0.0D, stoneDrag, 1);
        var ice = MovementPhysicsModel.simulate(
                new Vec3d(0.0D, 0.0D, 0.20D), Vec3d.ZERO, 0.0D, iceDrag, 1);

        assertTrue(ice.endingVelocity().lengthSquared() > stone.endingVelocity().lengthSquared());
    }
}
