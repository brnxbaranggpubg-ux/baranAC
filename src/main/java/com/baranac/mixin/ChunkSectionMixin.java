package com.baranac.mixin;

import com.baranac.antixray.AntiXrayPacketContext;
import net.minecraft.block.BlockState;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.ReadableContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSection.class)
public abstract class ChunkSectionMixin {
    @Inject(method = "toPacket", at = @At("HEAD"))
    private void baranac$selectChunkSection(PacketByteBuf buf, CallbackInfo ci) {
        AntiXrayPacketContext.enterSection((ChunkSection) (Object) this);
    }

    @SuppressWarnings("unchecked")
    @Redirect(method = "toPacket",
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lnet/minecraft/world/chunk/ReadableContainer;writePacket(Lnet/minecraft/network/PacketByteBuf;)V"))
    private void baranac$writeMaskedBlockStates(ReadableContainer<?> original, PacketByteBuf buf) {
        PalettedContainer<BlockState> states = (PalettedContainer<BlockState>) original;
        AntiXrayPacketContext.sanitize(states).writePacket(buf);
    }
}
