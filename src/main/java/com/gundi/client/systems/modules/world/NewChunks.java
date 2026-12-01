/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.world;

import com.gundi.client.GundiClient;
import com.gundi.client.events.game.GameLeftEvent;
import com.gundi.client.events.render.Render3DEvent;
import com.gundi.client.events.world.BlockUpdateEvent;
import com.gundi.client.events.world.ChunkDataEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.renderer.ShapeMode;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.render.color.SettingColor;
import com.gundi.client.utils.world.ChunkPalettes;
import meteordevelopment.orbit.EventHandler;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.WorldChunk;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Marks chunks as new (generated just now, so nobody has been here) or old (generated before, so someone loaded it).
 * On an old map, a line of old chunks out in the wilderness is somebody's travel trail.
 * <p>
 * Two detectors, both based on what the server sends, without scanning every block:
 * <ul>
 *   <li><b>Palette.</b> A freshly generated section keeps the palette order the generator built, which starts with
 *   air. A section that was saved and loaded again gets its palette rebuilt in block order, so the bottom section
 *   starts with bedrock. The rule and the index checks follow Trouser-Streak's NewerNewChunks.</li>
 *   <li><b>Liquid.</b> Flowing liquid in a chunk as it arrives means the chunk has been ticked before (old). Liquid that
 *   starts flowing next to a source right after a chunk arrives means the chunk was just generated (new). This is the
 *   classic Meteor Rejects method.</li>
 * </ul>
 * Results are saved per server and dimension in {@code gundi-client/new-chunks}.
 */
public class NewChunks extends Module {
    public enum Age { Unknown, New, Old }

    private static final byte NEW = 1, OLD = 2;
    private static final long LIQUID_WINDOW_MS = 3000;
    private static final long SAVE_INTERVAL_MS = 5000;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    // General

    private final Setting<Boolean> palette = sgGeneral.add(new BoolSetting.Builder()
        .name("palette-detection")
        .description("Reads each section's block palette as it arrives. Works in the Overworld and the Nether, not the End.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> liquid = sgGeneral.add(new BoolSetting.Builder()
        .name("liquid-detection")
        .description("Flowing liquid on arrival means old. Liquid that starts flowing right after arrival means new.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> save = sgGeneral.add(new BoolSetting.Builder()
        .name("save")
        .description("Remembers chunks per server and dimension, so a trail you saw yesterday is still there.")
        .defaultValue(true)
        .build()
    );

    // Render

    private final Setting<Integer> renderDistance = sgRender.add(new IntSetting.Builder()
        .name("render-distance")
        .description("How many chunks around you are drawn.")
        .defaultValue(24)
        .range(1, 64)
        .sliderRange(4, 48)
        .build()
    );

    private final Setting<Boolean> relativeY = sgRender.add(new BoolSetting.Builder()
        .name("follow-player-y")
        .description("Draw the markers relative to your height instead of at a fixed Y.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> yLevel = sgRender.add(new IntSetting.Builder()
        .name("y")
        .description("Height of the markers: an offset from your feet, or a fixed Y.")
        .defaultValue(-2)
        .range(-128, 320)
        .sliderRange(-20, 20)
        .build()
    );

    private final Setting<Double> height = sgRender.add(new DoubleSetting.Builder()
        .name("height")
        .description("0 draws a flat plane. Higher values draw a box.")
        .defaultValue(0)
        .range(0, 64)
        .sliderRange(0, 16)
        .build()
    );

    private final Setting<ShapeMode> shapeMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode")
        .description("How the markers are drawn.")
        .defaultValue(ShapeMode.Both)
        .build()
    );

    private final Setting<Boolean> showNew = sgRender.add(new BoolSetting.Builder()
        .name("show-new")
        .description("Draw new chunks.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> newSide = sgRender.add(new ColorSetting.Builder()
        .name("new-fill")
        .description("Fill of new chunks.")
        .defaultValue(new SettingColor(255, 70, 70, 28))
        .visible(showNew::get)
        .build()
    );

    private final Setting<SettingColor> newLine = sgRender.add(new ColorSetting.Builder()
        .name("new-line")
        .description("Outline of new chunks.")
        .defaultValue(new SettingColor(255, 70, 70, 110))
        .visible(showNew::get)
        .build()
    );

    private final Setting<Boolean> showOld = sgRender.add(new BoolSetting.Builder()
        .name("show-old")
        .description("Draw old chunks.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> oldSide = sgRender.add(new ColorSetting.Builder()
        .name("old-fill")
        .description("Fill of old chunks.")
        .defaultValue(new SettingColor(70, 255, 120, 22))
        .visible(showOld::get)
        .build()
    );

    private final Setting<SettingColor> oldLine = sgRender.add(new ColorSetting.Builder()
        .name("old-line")
        .description("Outline of old chunks.")
        .defaultValue(new SettingColor(70, 255, 120, 90))
        .visible(showOld::get)
        .build()
    );

    private final Long2ByteOpenHashMap chunks = new Long2ByteOpenHashMap();
    /** Chunks whose age came only from the palette, with the time they arrived. Liquid may still overrule them. */
    private final Long2LongOpenHashMap recentPaletteOld = new Long2LongOpenHashMap();
    private final List<String> unsaved = new ArrayList<>();
    private String key;
    private long lastSave;

    public NewChunks() {
        super(Categories.World, "new-chunks", "Marks chunks that were just generated (new) or were loaded before (old). Old chunks in the wild are trails.");
    }

    @Override
    public void onActivate() {
        key = null;
    }

    @Override
    public void onDeactivate() {
        flush();
        chunks.clear();
        recentPaletteOld.clear();
        key = null;
    }

    /** What this module knows about a chunk. Other modules (Base Finder) can use it. */
    public Age getAge(int chunkX, int chunkZ) {
        return switch (chunks.get(ChunkPos.toLong(chunkX, chunkZ))) {
            case NEW -> Age.New;
            case OLD -> Age.Old;
            default -> Age.Unknown;
        };
    }

    // Detection

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        WorldChunk chunk = event.chunk();
        if (chunk == null) return;
        ensureKey();

        classify(chunk, true);
    }

    /**
     * @param fresh true when the chunk just arrived. Chunks that were already loaded when the module turned on may have
     * had liquid flow since, so for those only the palette is trusted (new blocks are appended to a palette, so its
     * first entries keep their order).
     */
    private void classify(WorldChunk chunk, boolean fresh) {
        long pos = chunk.getPos().toLong();
        if (chunks.containsKey(pos)) return;

        if (fresh && liquid.get() && ChunkPalettes.hasFlowingFluid(chunk)) {
            mark(pos, OLD);
            return;
        }

        if (!palette.get()) return;
        ChunkPalettes.Verdict verdict = ChunkPalettes.paletteAge(chunk, dimension());
        if (verdict == ChunkPalettes.Verdict.New) mark(pos, NEW);
        else if (verdict == ChunkPalettes.Verdict.Old) {
            mark(pos, OLD);
            if (fresh) recentPaletteOld.put(pos, System.currentTimeMillis());
        }
    }

    @EventHandler
    private void onBlockUpdate(BlockUpdateEvent event) {
        if (!liquid.get() || mc.world == null) return;

        FluidState fluid = event.newState.getFluidState();
        if (fluid.isEmpty() || fluid.isStill()) return;

        long pos = ChunkPos.toLong(event.pos.getX() >> 4, event.pos.getZ() >> 4);
        byte known = chunks.get(pos);
        if (known == NEW) return;
        if (known == OLD) {
            long arrived = recentPaletteOld.get(pos);
            if (arrived == 0 || System.currentTimeMillis() - arrived > LIQUID_WINDOW_MS) return;
        }

        BlockPos.Mutable n = new BlockPos.Mutable();
        for (Direction dir : FLOW_SOURCES) {
            n.set(event.pos, dir);
            BlockState state = mc.world.getBlockState(n);
            if (state.getFluidState().isStill()) {
                recentPaletteOld.remove(pos);
                mark(pos, NEW);
                return;
            }
        }
    }

    private static final Direction[] FLOW_SOURCES = { Direction.EAST, Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.UP };

    private void mark(long pos, byte age) {
        if (chunks.put(pos, age) == age) return;
        if (save.get()) {
            synchronized (unsaved) {
                unsaved.add(ChunkPos.getPackedX(pos) + "," + ChunkPos.getPackedZ(pos) + "," + (age == NEW ? "n" : "o"));
            }
        }
    }

    private ChunkPalettes.Dim dimension() {
        String path = mc.world.getRegistryKey().getValue().getPath();
        return switch (path) {
            case "the_nether" -> ChunkPalettes.Dim.Nether;
            case "the_end" -> ChunkPalettes.Dim.End;
            default -> ChunkPalettes.Dim.Overworld;
        };
    }

    // Saving

    @EventHandler
    private void onTick(TickEvent.Post event) {
        ensureKey();

        long now = System.currentTimeMillis();
        if (!recentPaletteOld.isEmpty()) recentPaletteOld.values().removeIf(t -> now - t > LIQUID_WINDOW_MS);
        if (now - lastSave > SAVE_INTERVAL_MS) flush();
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        flush();
        chunks.clear();
        recentPaletteOld.clear();
        key = null;
    }

    private void ensureKey() {
        if (mc.world == null) return;
        String k = Utils.getFileWorldName() + "/" + mc.world.getRegistryKey().getValue().getPath();
        if (k.equals(key)) return;

        flush();
        chunks.clear();
        recentPaletteOld.clear();
        key = k;
        if (save.get()) load();

        // Chunks loaded before the module turned on (or before this dimension) never send chunk data again.
        for (net.minecraft.world.chunk.Chunk c : Utils.chunks()) {
            if (c instanceof WorldChunk wc) classify(wc, false);
        }
    }

    private File file() {
        String[] parts = key.split("/", 2);
        return new File(new File(new File(GundiClient.FOLDER, "new-chunks"), parts[0]), parts[1] + ".csv");
    }

    private void load() {
        File file = file();
        if (!file.exists()) return;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] v = line.split(",");
                if (v.length != 3) continue;
                try {
                    // Later lines win: a chunk first seen old can be corrected to new by the liquid check.
                    chunks.put(ChunkPos.toLong(Integer.parseInt(v[0]), Integer.parseInt(v[1])), v[2].equals("n") ? NEW : OLD);
                } catch (NumberFormatException ignored) {}
            }
        } catch (IOException e) {
            GundiClient.LOG.error("New Chunks: could not read {}", file, e);
        }
    }

    private void flush() {
        lastSave = System.currentTimeMillis();
        if (key == null) return;

        List<String> lines;
        synchronized (unsaved) {
            if (unsaved.isEmpty()) return;
            lines = new ArrayList<>(unsaved);
            unsaved.clear();
        }

        File file = file();
        file.getParentFile().mkdirs();
        try (Writer writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8))) {
            for (String line : lines) writer.write(line + "\n");
        } catch (IOException e) {
            GundiClient.LOG.error("New Chunks: could not write {}", file, e);
        }
    }

    // Render

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null || chunks.isEmpty()) return;

        int cx = mc.player.getChunkPos().x, cz = mc.player.getChunkPos().z;
        int r = renderDistance.get();
        double y = relativeY.get() ? Math.floor(mc.player.getY()) + yLevel.get() : yLevel.get();
        double h = height.get();
        ShapeMode mode = shapeMode.get();

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                byte age = chunks.get(ChunkPos.toLong(x, z));
                if (age == 0) continue;

                SettingColor side, line;
                if (age == NEW) {
                    if (!showNew.get()) continue;
                    side = newSide.get();
                    line = newLine.get();
                } else {
                    if (!showOld.get()) continue;
                    side = oldSide.get();
                    line = oldLine.get();
                }

                double x1 = x * 16, z1 = z * 16;
                if (h <= 0) event.renderer.sideHorizontal(x1, y, z1, x1 + 16, z1 + 16, side, line, mode);
                else event.renderer.box(x1, y, z1, x1 + 16, y + h, z1 + 16, side, line, mode, 0);
            }
        }
    }

    @Override
    public String getInfoString() {
        return chunks.isEmpty() ? null : Integer.toString(chunks.size());
    }
}
