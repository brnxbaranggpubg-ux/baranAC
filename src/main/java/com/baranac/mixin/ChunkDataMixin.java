package com.baranac.mixin;

import com.baranac.antixray.AntiXray;
import com.baranac.antixray.AntiXrayPacketContext;
import com.baranac.config.BaranConfig;
import com.baranac.mixin.access.ChunkBlockEntityDataAccess;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.Unpooled;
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

/**
 * Retries chunk-section serialization with a growable buffer only if the
 * vanilla estimate proves too small. Healthy chunk packets keep the original
 * zero-copy path. The final sectionsData array is replaced only after a
 * successful retry and contains exactly the bytes actually written.
 */
@Mixin(ChunkData.class)
public abstract class ChunkDataMixin {
    private static final int MAX_SECTION_DATA_CAPACITY = 2 * 1024 * 1024;
    private static final ThreadLocal<byte[]> PENDING_SECTION_DATA = new ThreadLocal<>();

    @Shadow @Final @Mutable private List<?> blockEntities;
    @Shadow @Final @Mutable private byte[] sectionsData;

    @Inject(method = "<init>(Lnet/minecraft/world/chunk/WorldChunk;)V", at = @At("HEAD"))
    private void baranac$clearPendingChunkData(WorldChunk chunk, CallbackInfo ci) {
        // If a previous constructor aborted before TAIL, never reuse its bytes.
        PENDING_SECTION_DATA.remove();
    }

    @WrapMethod(method = "writeSections")
    private static void baranac$retryWithGrowableBufferOnOverflow(
            PacketByteBuf originalBuffer, WorldChunk chunk, Operation<Void> original) {
        AntiXrayPacketContext.begin(chunk);
        int startWriterIndex = originalBuffer.writerIndex();

        try {
            try {
                // Keep vanilla's normal fixed-buffer path when its size estimate is correct.
                original.call(originalBuffer, chunk);
                return;
            } catch (IndexOutOfBoundsException capacityFailure) {
                // Discard the partial first attempt before replaying the whole section payload.
                originalBuffer.writerIndex(startWriterIndex);

                int initialCapacity = Math.max(originalBuffer.capacity(), 256);
                long requestedMaximum = Math.max(
                        (long) MAX_SECTION_DATA_CAPACITY,
                        (long) initialCapacity + MAX_SECTION_DATA_CAPACITY);
                int maxCapacity = (int) Math.min(Integer.MAX_VALUE - 8L, requestedMaximum);

                PacketByteBuf growableBuffer = new PacketByteBuf(
                        Unpooled.buffer(initialCapacity, maxCapacity));
                try {
                    // Preserve any prefix written by another compatible wrapper.
                    if (startWriterIndex > 0) {
                        growableBuffer.writeBytes(originalBuffer, 0, startWriterIndex);
                    }

                    // Re-run the complete MixinExtras wrapper chain on a growable buffer.
                    original.call(growableBuffer, chunk);

                    int encodedLength = growableBuffer.writerIndex();
                    byte[] encodedSections = new byte[encodedLength];
                    growableBuffer.getBytes(0, encodedSections);
                    PENDING_SECTION_DATA.set(encodedSections);

                    AntiXray.recordChunkSectionBufferResize(
                            originalBuffer.capacity(), encodedLength, chunk.getPos().x, chunk.getPos().z);
                } finally {
                    growableBuffer.release();
                }
            }
        } finally {
            AntiXrayPacketContext.end();
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/world/chunk/WorldChunk;)V", at = @At("TAIL"))
    private void baranac$applyActualSectionDataAndFilterHiddenBlockEntities(
            WorldChunk chunk, CallbackInfo ci) {
        byte[] encodedSections = PENDING_SECTION_DATA.get();
        PENDING_SECTION_DATA.remove();
        if (encodedSections != null) {
            sectionsData = encodedSections;
        }

        if (!BaranConfig.isEnabled() || !BaranConfig.isAntiXrayEnabled()) return;
        List<Object> visible = new ArrayList<>(blockEntities.size());
        for (Object entry : blockEntities) {
            if (entry instanceof ChunkBlockEntityDataAccess data) {
                int localXz = data.baranac$getLocalXz();
                int x = chunk.getPos().getStartX() + (localXz & 15);
                int z = chunk.getPos().getStartZ() + ((localXz >> 4) & 15);
                BlockPos pos = new BlockPos(x, data.baranac$getY(), z);
                if (AntiXray.shouldObfuscate(chunk.getWorld(), pos, chunk.getBlockState(pos), chunk.getPos())) {
                    continue;
                }
            }
            visible.add(entry);
        }
        blockEntities = visible;
    }
}
