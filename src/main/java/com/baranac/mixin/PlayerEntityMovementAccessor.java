package com.baranac.mixin;

import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the actual vanilla player air-input speed to the server predictor. */
@Mixin(PlayerEntity.class)
public interface PlayerEntityMovementAccessor {
    @Invoker("getOffGroundSpeed")
    float baranac$getOffGroundSpeed();
}
