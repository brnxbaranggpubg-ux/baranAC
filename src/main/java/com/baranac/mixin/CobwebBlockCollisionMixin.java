package com.baranac.mixin;

import com.baranac.checks.MovementPredictionEngine;
import net.minecraft.block.BlockState;
import net.minecraft.block.CobwebBlock;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records the actual vanilla server cobweb collision callback for diagnostics. */
@Mixin(CobwebBlock.class)
public abstract class CobwebBlockCollisionMixin {
    @Inject(method = "onEntityCollision", at = @At("TAIL"))
    private void baranac$recordCobwebCollision(BlockState state, World world,
                                               BlockPos pos, Entity entity,
                                               CallbackInfo ci) {
        if (world instanceof net.minecraft.server.world.ServerWorld
                && entity instanceof ServerPlayerEntity player) {
            MovementPredictionEngine.recordCobwebCollision(player);
        }
    }
}
