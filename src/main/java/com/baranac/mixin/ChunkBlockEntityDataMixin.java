package com.baranac.mixin;

import com.baranac.mixin.access.ChunkBlockEntityDataAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.network.packet.s2c.play.ChunkData$BlockEntityData")
public abstract class ChunkBlockEntityDataMixin implements ChunkBlockEntityDataAccess {
    @Shadow @Final int localXz;
    @Shadow @Final int y;

    @Override public int baranac$getLocalXz() { return localXz; }
    @Override public int baranac$getY() { return y; }
}
