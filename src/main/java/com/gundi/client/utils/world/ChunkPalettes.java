/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.FluidState;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.IdListPalette;
import net.minecraft.world.chunk.Palette;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Cheap questions about a chunk that only look at section palettes (a handful of entries per 16x16x16 section) instead
 * of the 4096 blocks inside. A palette can list a block that is no longer there, so "has" answers mean "may have".
 */
public final class ChunkPalettes {
    public enum Dim { Overworld, Nether, End }

    public enum Verdict { New, Old, Unknown }

    private ChunkPalettes() {}

    /** The palette of a section, or null when it uses the global registry (more than 256 states) and has no order. */
    public static Palette<BlockState> palette(ChunkSection section) {
        PalettedContainer<BlockState> container = section.getBlockStateContainer();
        PalettedContainer.Data<BlockState> data = container.data;
        if (data == null) return null;
        Palette<BlockState> palette = data.palette();
        return palette instanceof IdListPalette ? null : palette;
    }

    /** True if any section may hold a flowing (not source) liquid. */
    public static boolean hasFlowingFluid(WorldChunk chunk) {
        for (ChunkSection section : chunk.getSectionArray()) {
            if (section == null || section.isEmpty()) continue;
            if (section.hasAny(ChunkPalettes::isFlowing)) return true;
        }
        return false;
    }

    private static boolean isFlowing(BlockState state) {
        FluidState fluid = state.getFluidState();
        return !fluid.isEmpty() && !fluid.isStill();
    }

    /**
     * Guesses whether a chunk was generated just now from the order of its palettes.
     * <p>
     * The world generator fills sections that start out as air, so air stays palette entry 0 even when the section ends
     * up solid. When the server saves a chunk and loads it again, each palette is rebuilt in block order, so the bottom
     * section (bedrock at its first block) starts with bedrock instead. The index rules for the Overworld follow
     * Trouser-Streak's NewerNewChunks. The End is left out: its lowest non-empty section usually starts with air either way.
     */
    public static Verdict paletteAge(WorldChunk chunk, Dim dim) {
        if (dim == Dim.End) return Verdict.Unknown;

        int sections = 0, newSections = 0;
        boolean first = true;

        try {
            for (ChunkSection section : chunk.getSectionArray()) {
                if (section == null || section.isEmpty()) continue;

                Palette<BlockState> palette = palette(section);
                if (palette == null) {
                    first = false;
                    continue;
                }

                int size = palette.getSize();
                if (first) {
                    first = false;
                    if (size > 0 && palette.get(0).isAir()) return Verdict.New;
                }

                if (dim != Dim.Overworld) continue;
                sections++;

                int score = 0;
                if (size > 0 && palette.get(0).isAir()) score++;
                if (size > 1 && isAnyBlock(palette.get(1), Blocks.WATER, Blocks.STONE, Blocks.GRASS_BLOCK, Blocks.SNOW_BLOCK)) score++;
                if (size > 2 && isAnyBlock(palette.get(2), Blocks.SNOW_BLOCK, Blocks.DIRT, Blocks.POWDER_SNOW)) score++;
                if (score >= 2) newSections++;
            }
        } catch (RuntimeException e) {
            // A palette entry the client can't resolve (version translation): give no verdict instead of a wrong one.
            return Verdict.Unknown;
        }

        if (first) return Verdict.Unknown; // all air
        if (dim == Dim.Overworld && sections > 0 && newSections * 100 >= sections * 51) return Verdict.New;
        return Verdict.Old;
    }

    private static boolean isAnyBlock(BlockState state, net.minecraft.block.Block... blocks) {
        if (state == null) return false;
        for (net.minecraft.block.Block b : blocks) if (state.isOf(b)) return true;
        return false;
    }
}
