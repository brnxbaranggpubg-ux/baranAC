package com.baranac.antixray;

import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

public final class AntiXrayPacketContext {
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();
    private AntiXrayPacketContext() {}

    public static void begin(WorldChunk chunk) { CURRENT.set(new Context(chunk)); }

    public static void enterSection(ChunkSection section) {
        Context context = CURRENT.get();
        if (context == null) return;
        ChunkSection[] sections = context.chunk.getSectionArray();
        for (int index = 0; index < sections.length; index++) {
            if (sections[index] == section) {
                context.sectionY = context.chunk.getBottomY() + index * 16;
                return;
            }
        }
        context.sectionY = Integer.MIN_VALUE;
    }

    public static PalettedContainer<BlockState> sanitize(PalettedContainer<BlockState> source) {
        Context context = CURRENT.get();
        if (context == null || context.sectionY == Integer.MIN_VALUE) return source;
        return AntiXray.sanitize(source, context.chunk, context.sectionY);
    }

    public static void end() { CURRENT.remove(); }

    private static final class Context {
        private final WorldChunk chunk;
        private int sectionY = Integer.MIN_VALUE;
        private Context(WorldChunk chunk) { this.chunk = chunk; }
    }
}
