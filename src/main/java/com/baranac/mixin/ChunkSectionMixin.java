package com.baranac.mixin;

import com.baranac.antixray.AntiXrayPacketContext;
import net.minecraft.block.BlockState;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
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

    /**
     * Redirect only the block-state palette. In 1.21.4 the biome palette is
     * exposed as ReadableContainer<RegistryEntry<Biome>>; targeting the generic
     * ReadableContainer interface also catches that palette and causes a
     * RegistryEntry-to-BlockState ClassCastException.
     */
    @Redirect(method = "toPacket",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/chunk/PalettedContainer;writePacket(Lnet/minecraft/network/PacketByteBuf;)V"))
    private void baranac$writeMaskedBlockStates(PalettedContainer<BlockState> original, PacketByteBuf buf) {
        AntiXrayPacketContext.sanitize(original).writePacket(buf);
    }
}
