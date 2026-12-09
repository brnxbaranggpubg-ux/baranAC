package com.baranac.mixin;

import com.baranac.antixray.AntiXray;
import com.baranac.antixray.AntiXrayPacketContext;
import com.baranac.config.BaranConfig;
import com.baranac.mixin.access.ChunkBlockEntityDataAccess;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.ChunkData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.ArrayList;
import java.util.List;

@Mixin(ChunkData.class)
public abstract class ChunkDataMixin {
    @Shadow @Final @Mutable private List<?> blockEntities;

    @WrapMethod(method = "writeSections")
    private static void baranac$withChunkMaskContext(
            PacketByteBuf buf, WorldChunk chunk, Operation<Void> original) {
        AntiXrayPacketContext.begin(chunk);
        try {
            original.call(buf, chunk);
        } finally {
            AntiXrayPacketContext.end();
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/world/chunk/WorldChunk;)V", at = @At("TAIL"))
    private void baranac$removeHiddenBlockEntityData(WorldChunk chunk, CallbackInfo ci) {
        if (!BaranConfig.isEnabled() || !BaranConfig.isAntiXrayEnabled()) return;
        List<Object> visible = new ArrayList<>(blockEntities.size());
        for (Object entry : blockEntities) {
            if (entry instanceof ChunkBlockEntityDataAccess data) {
                int localXz = data.baranac$getLocalXz();
                int x = chunk.getPos().getStartX() + (localXz & 15);
                int z = chunk.getPos().getStartZ() + ((localXz >> 4) & 15);
                BlockPos pos = new BlockPos(x, data.baranac$getY(), z);
                if (AntiXray.shouldObfuscate(chunk.getWorld(), pos, chunk.getBlockState(pos), chunk.getPos())) continue;
            }
            visible.add(entry);
        }
        blockEntities = visible;
    }
}
