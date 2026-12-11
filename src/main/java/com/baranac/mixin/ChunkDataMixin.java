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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * Builds chunk section data in a growable buffer. ChunkData's vanilla backing
 * array is sized from palette estimates before each section is serialized.
 * If a compatible palette/Mixin changes the actual encoded size, a wrapped
 * fixed-capacity buffer can otherwise overflow before the packet is created.
 */
@Mixin(ChunkData.class)
public abstract class ChunkDataMixin {
    private static final Logger BARANAC_LOGGER = LoggerFactory.getLogger("BaranAC/ChunkData");
    private static final int MAX_SECTION_DATA_CAPACITY = 4 * 1024 * 1024;
    private static final ThreadLocal<byte[]> PENDING_SECTION_DATA = new ThreadLocal<>();

    @Shadow @Final @Mutable private List<?> blockEntities;
    @Shadow @Final @Mutable private byte[] sectionsData;

    @Inject(method = "<init>(Lnet/minecraft/world/chunk/WorldChunk;)V", at = @At("HEAD"))
    private void baranac$clearPendingChunkData(WorldChunk chunk, CallbackInfo ci) {
        // If a previous constructor aborted before TAIL, never reuse its bytes.
        PENDING_SECTION_DATA.remove();
    }

    @WrapMethod(method = "writeSections")
    private static void baranac$writeSectionsToGrowableBuffer(
            PacketByteBuf originalBuffer, WorldChunk chunk, Operation<Void> original) {
        AntiXrayPacketContext.begin(chunk);

        int originalWriterIndex = originalBuffer.writerIndex();
        int initialCapacity = Math.max(originalBuffer.capacity(), 256);
        int maxCapacity = Math.max(initialCapacity, MAX_SECTION_DATA_CAPACITY);
        PacketByteBuf growableBuffer = new PacketByteBuf(
                Unpooled.buffer(initialCapacity, maxCapacity));

        try {
            // Preserve any prefix already written by another compatible wrapper.
            if (originalWriterIndex > 0) {
                growableBuffer.writeBytes(originalBuffer, 0, originalWriterIndex);
            }

            // Invoke the complete wrapped chain against a growable buffer.
            original.call(growableBuffer, chunk);

            int encodedLength = growableBuffer.writerIndex();
            byte[] encodedSections = new byte[encodedLength];
            growableBuffer.getBytes(0, encodedSections);
            PENDING_SECTION_DATA.set(encodedSections);

            if (encodedLength != originalBuffer.capacity()) {
                AntiXray.recordChunkSectionBufferResize(
                        originalBuffer.capacity(), encodedLength, chunk.getPos().x, chunk.getPos().z);
            }
        } finally {
            growableBuffer.release();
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
