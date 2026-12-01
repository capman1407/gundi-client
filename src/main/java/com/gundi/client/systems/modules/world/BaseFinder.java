/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.world;

import com.gundi.client.GundiClient;
import com.gundi.client.events.game.GameLeftEvent;
import com.gundi.client.events.render.Render3DEvent;
import com.gundi.client.events.world.ChunkDataEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.renderer.ShapeMode;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.systems.waypoints.Waypoint;
import com.gundi.client.systems.waypoints.Waypoints;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.Notifications;
import com.gundi.client.utils.player.PlayerUtils;
import com.gundi.client.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import it.unimi.dsi.fastutil.longs.*;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Finds chunks that look player-built and reports them as possible bases.
 * <p>
 * How it stays cheap:
 * <ul>
 *   <li>Chunks are queued when they arrive and scored over the next ticks within a small time budget, so flying
 *   through new terrain never stutters.</li>
 *   <li>Storage, beds, signs, beacons and similar come from the chunk's block entity map, which costs nothing to read.</li>
 *   <li>Plain blocks (concrete, obsidian, crafting tables...) are counted only in sections whose palette contains one.
 *   Most natural sections are skipped after checking a handful of palette entries.</li>
 *   <li>Entities (item frames, armor stands, end crystals) are tallied once every two seconds.</li>
 * </ul>
 * How it avoids false positives:
 * <ul>
 *   <li>Weak signs (a chest, a bed, a furnace) count for little and count far less in chunks with natural-structure
 *   markers such as bells, spawners, trial spawners, sculk shriekers or end portal frames.</li>
 *   <li>Strong signs (shulkers, ender chests, beacons, concrete, written signs) never occur naturally and count fully.</li>
 *   <li>A chunk must pass the score on its own, or its 3x3 neighbourhood must pass the cluster score.</li>
 *   <li>With New Chunks on, chunks it marked as new (generated just now) are skipped: nobody lives there.</li>
 *   <li>Nearby hits merge into one base, so a big base gives one alert, not twenty.</li>
 * </ul>
 */
public class BaseFinder extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgAlerts = settings.createGroup("Alerts");
    private final SettingGroup sgRender = settings.createGroup("Render");

    // General

    private final Setting<Double> minScore = sgGeneral.add(new DoubleSetting.Builder()
        .name("min-score")
        .description("Score one chunk needs on its own. A shulker is 5, an ender chest 4, a chest 1, ten concrete blocks 1.")
        .defaultValue(10)
        .range(1, 100)
        .sliderRange(3, 40)
        .build()
    );

    private final Setting<Double> clusterScore = sgGeneral.add(new DoubleSetting.Builder()
        .name("cluster-score")
        .description("Score a 3x3 group of chunks needs together. Catches bases spread over several chunks.")
        .defaultValue(18)
        .range(1, 200)
        .sliderRange(5, 60)
        .build()
    );

    private final Setting<Integer> minDistance = sgGeneral.add(new IntSetting.Builder()
        .name("min-distance-from-spawn")
        .description("Ignores chunks closer than this to 0, 0. Spawn is full of builds nobody cares about.")
        .defaultValue(2000)
        .range(0, 1000000)
        .sliderRange(0, 20000)
        .build()
    );

    private final Setting<Integer> mergeDistance = sgGeneral.add(new IntSetting.Builder()
        .name("merge-distance")
        .description("Hits within this many chunks of any chunk of a known base update that base instead of making a new one.")
        .defaultValue(4)
        .range(0, 32)
        .sliderRange(1, 12)
        .build()
    );

    private final Setting<Boolean> skipNewChunks = sgGeneral.add(new BoolSetting.Builder()
        .name("skip-new-chunks")
        .description("With New Chunks on, skips chunks it marked as freshly generated.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> scanEntities = sgGeneral.add(new BoolSetting.Builder()
        .name("scan-entities")
        .description("Counts item frames, armor stands and end crystals outside the End.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> budget = sgGeneral.add(new DoubleSetting.Builder()
        .name("time-budget-ms")
        .description("Most time spent scoring chunks per tick. Lower is smoother, higher catches up faster.")
        .defaultValue(1.5)
        .range(0.2, 10)
        .sliderRange(0.5, 5)
        .build()
    );

    // Alerts

    private final Setting<Boolean> hudAlert = sgAlerts.add(new BoolSetting.Builder()
        .name("hud-notification")
        .description("Posts a card to the Notifications HUD element.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> chatAlert = sgAlerts.add(new BoolSetting.Builder()
        .name("chat-message")
        .description("Prints the base and what was found in chat (only you see it).")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> autoWaypoint = sgAlerts.add(new BoolSetting.Builder()
        .name("auto-waypoint")
        .description("Adds a waypoint for each base.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> log = sgAlerts.add(new BoolSetting.Builder()
        .name("log-to-file")
        .description("Appends each base to gundi-client/bases/<server>.csv.")
        .defaultValue(true)
        .build()
    );

    // Render

    private final Setting<Boolean> render = sgRender.add(new BoolSetting.Builder()
        .name("render")
        .description("Draws a box around the evidence in each base chunk.")
        .defaultValue(true)
        .build()
    );

    private final Setting<ShapeMode> shapeMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode")
        .description("How the boxes are drawn.")
        .defaultValue(ShapeMode.Lines)
        .visible(render::get)
        .build()
    );

    private final Setting<SettingColor> sideColor = sgRender.add(new ColorSetting.Builder()
        .name("fill-color")
        .description("Box fill.")
        .defaultValue(new SettingColor(255, 170, 40, 25))
        .visible(render::get)
        .build()
    );

    private final Setting<SettingColor> lineColor = sgRender.add(new ColorSetting.Builder()
        .name("line-color")
        .description("Box outline.")
        .defaultValue(new SettingColor(255, 170, 40, 200))
        .visible(render::get)
        .build()
    );

    private final Setting<Boolean> tracer = sgRender.add(new BoolSetting.Builder()
        .name("tracer")
        .description("Draws a line from your view to the nearest base.")
        .defaultValue(false)
        .visible(render::get)
        .build()
    );

    // Weights

    /** Block entities: free to read. Strong ones never appear in natural structures. */
    private static double blockEntityWeight(BlockEntity be, boolean[] strong) {
        strong[0] = true;
        if (be instanceof ShulkerBoxBlockEntity) return 5;
        if (be instanceof EnderChestBlockEntity) return 4;
        if (be instanceof BeaconBlockEntity) return 8;
        if (be instanceof EnchantingTableBlockEntity) return 3;
        if (be instanceof CrafterBlockEntity) return 2;
        if (be instanceof ConduitBlockEntity) return 4;
        if (be instanceof SignBlockEntity sign) return hasText(sign) ? 2 : 0.3;
        if (be instanceof HangingSignBlockEntity) return 1.5;

        strong[0] = false;
        if (be instanceof ChestBlockEntity) return 1; // includes trapped chests
        if (be instanceof BarrelBlockEntity) return 1;
        if (be instanceof HopperBlockEntity) return 1.5;
        if (be instanceof AbstractFurnaceBlockEntity) return 0.6;
        if (be instanceof BedBlockEntity) return 1;
        if (be instanceof BannerBlockEntity) return 1;
        if (be instanceof BrewingStandBlockEntity) return 1;
        if (be instanceof DispenserBlockEntity) return 0.5; // and droppers
        if (be instanceof JukeboxBlockEntity) return 1;
        if (be instanceof LecternBlockEntity) return 0.5;
        return 0;
    }

    private static boolean hasText(SignBlockEntity sign) {
        try {
            return sign.getFrontText().hasText(null) || sign.getBackText().hasText(null);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Plain blocks, counted only in sections whose palette has one. Weight per block, and the most it can add. */
    private record BlockWeight(double each, double cap, boolean strong) {}

    private static final Map<Block, BlockWeight> BLOCKS = new IdentityHashMap<>();
    private static final Set<Block> NATURAL_MARKERS = Collections.newSetFromMap(new IdentityHashMap<>());

    static {
        BlockWeight concrete = new BlockWeight(0.1, 6, true);
        for (Block b : new Block[] {
            Blocks.WHITE_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE,
            Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE, Blocks.PINK_CONCRETE, Blocks.GRAY_CONCRETE,
            Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.BLUE_CONCRETE,
            Blocks.BROWN_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.RED_CONCRETE, Blocks.BLACK_CONCRETE
        }) BLOCKS.put(b, concrete);

        BLOCKS.put(Blocks.OBSIDIAN, new BlockWeight(0.1, 3, false)); // ruined portals, highways and PvP holes have plenty
        BLOCKS.put(Blocks.CRAFTING_TABLE, new BlockWeight(1, 2, false));
        BLOCKS.put(Blocks.ANVIL, new BlockWeight(2, 4, true));
        BLOCKS.put(Blocks.CHIPPED_ANVIL, new BlockWeight(2, 4, true));
        BLOCKS.put(Blocks.DAMAGED_ANVIL, new BlockWeight(2, 4, true));
        BLOCKS.put(Blocks.RESPAWN_ANCHOR, new BlockWeight(3, 6, true));
        BLOCKS.put(Blocks.NETHERITE_BLOCK, new BlockWeight(4, 8, true));
        BLOCKS.put(Blocks.DIAMOND_BLOCK, new BlockWeight(3, 6, true));
        BLOCKS.put(Blocks.EMERALD_BLOCK, new BlockWeight(1, 4, true));
        BLOCKS.put(Blocks.END_PORTAL, new BlockWeight(0.5, 4, true)); // only lit by players
        BLOCKS.put(Blocks.NETHER_PORTAL, new BlockWeight(0.2, 3, false)); // lit portal frames
        BLOCKS.put(Blocks.ENCHANTING_TABLE, new BlockWeight(0, 0, true)); // counted as a block entity
        BLOCKS.put(Blocks.SMITHING_TABLE, new BlockWeight(0.5, 1, false));
        BLOCKS.put(Blocks.GRINDSTONE, new BlockWeight(0.5, 1, false));

        Collections.addAll(NATURAL_MARKERS,
            Blocks.BELL, Blocks.SPAWNER, Blocks.TRIAL_SPAWNER, Blocks.VAULT, Blocks.SCULK_SHRIEKER,
            Blocks.REINFORCED_DEEPSLATE, Blocks.END_PORTAL_FRAME, Blocks.GILDED_BLACKSTONE, Blocks.CRYING_OBSIDIAN,
            Blocks.NETHER_BRICK_FENCE, Blocks.PURPUR_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.COBWEB,
            Blocks.SUSPICIOUS_SAND, Blocks.SUSPICIOUS_GRAVEL, Blocks.CHISELED_TUFF_BRICKS
        );
    }

    private static final double NATURAL_FACTOR = 0.2;

    // State

    private static final class ChunkScore {
        double blocks, entities;
        /** The part of {@link #blocks} that comes from evidence that never occurs naturally. */
        double strong;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        final Object2IntOpenHashMap<String> found = new Object2IntOpenHashMap<>();

        double total() {
            return blocks + entities;
        }

        /** Evidence that never occurs naturally. Entities count: frames and crystals in the End are never tallied. */
        double strongTotal() {
            return strong + entities;
        }

        void y(int y) {
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
    }

    public static final class Base {
        public final String server, dimension;
        /** Strongest chunk, where the base is reported. */
        public int chunkX, chunkZ;
        public double score;
        public String summary;
        int minY, maxY;
        /**
         * Every chunk that has hit for this base. New hits merge if they are near one of these, not just the anchor.
         * Not a bounding box: hits in a line (a highway) would stretch a box over bases far from any of them.
         */
        final LongOpenHashSet chunks = new LongOpenHashSet();

        Base(String server, String dimension, int chunkX, int chunkZ) {
            this.server = server;
            this.dimension = dimension;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            chunks.add(ChunkPos.toLong(chunkX, chunkZ));
        }

        boolean near(int x, int z, int distance) {
            if (chunks.contains(ChunkPos.toLong(x, z))) return true;
            for (long pos : chunks) {
                if (Math.abs(ChunkPos.getPackedX(pos) - x) <= distance && Math.abs(ChunkPos.getPackedZ(pos) - z) <= distance) return true;
            }
            return false;
        }

        void include(int x, int z) {
            chunks.add(ChunkPos.toLong(x, z));
        }

        public int blockX() {
            return chunkX * 16 + 8;
        }

        public int blockZ() {
            return chunkZ * 16 + 8;
        }
    }

    private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
    private final LongOpenHashSet queued = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<ChunkScore> scores = new Long2ObjectOpenHashMap<>();
    private final Long2DoubleOpenHashMap entityScores = new Long2DoubleOpenHashMap();
    /** Chunks with villagers or iron golems, last tally. Their 3x3 neighbourhood counts as a village. */
    private final LongOpenHashSet villageChunks = new LongOpenHashSet();
    private final List<Base> bases = new ArrayList<>();
    private final boolean[] strongOut = new boolean[1];
    private int entityTimer;
    private String dimension, server;

    public BaseFinder() {
        super(Categories.World, "base-finder", "Spots chunks that look player-built (storage, concrete, beacons, written signs...) and reports them as possible bases.");
    }

    @Override
    public void onActivate() {
        reset();
        // Score what's already loaded.
        if (mc.world != null) {
            for (net.minecraft.world.chunk.Chunk chunk : Utils.chunks()) enqueue(chunk.getPos().toLong());
        }
    }

    @Override
    public void onDeactivate() {
        reset();
    }

    private void reset() {
        queue.clear();
        queued.clear();
        scores.clear();
        entityScores.clear();
        bases.clear();
        villageChunks.clear();
        dimension = null;
    }

    public List<Base> getBases() {
        return Collections.unmodifiableList(bases);
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        // Keep the bases: after a reconnect the same base would be announced again.
        List<Base> keep = new ArrayList<>(bases);
        reset();
        bases.addAll(keep);
    }

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        if (event.chunk() != null) enqueue(event.chunk().getPos().toLong());
    }

    private void enqueue(long pos) {
        if (queued.add(pos)) queue.enqueue(pos);
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;

        String dim = mc.world.getRegistryKey().getValue().toString();
        if (!dim.equals(dimension)) {
            queue.clear();
            queued.clear();
            scores.clear();
            entityScores.clear();
            dimension = dim;
            server = Utils.getFileWorldName();
            for (net.minecraft.world.chunk.Chunk chunk : Utils.chunks()) enqueue(chunk.getPos().toLong());
        }

        if (scanEntities.get() && ++entityTimer >= 40) {
            entityTimer = 0;
            tallyEntities();
        }

        long deadline = System.nanoTime() + (long) (budget.get() * 1_000_000);
        LongOpenHashSet touched = new LongOpenHashSet();
        while (!queue.isEmpty() && System.nanoTime() < deadline) {
            long pos = queue.dequeueLong();
            queued.remove(pos);
            int x = ChunkPos.getPackedX(pos), z = ChunkPos.getPackedZ(pos);
            if (!mc.world.getChunkManager().isChunkLoaded(x, z)) continue;
            scoreChunk(mc.world.getChunk(x, z));
            touched.add(pos);
        }

        evaluateAround(touched);
    }

    /**
     * Evaluates each chunk and its 8 neighbours. A neighbour's cluster includes the changed chunk, so a cluster whose
     * strong evidence is scored last still gets reported.
     */
    private void evaluateAround(LongOpenHashSet changed) {
        if (changed.isEmpty()) return;

        LongOpenHashSet check = new LongOpenHashSet();
        for (long pos : changed) {
            int x = ChunkPos.getPackedX(pos), z = ChunkPos.getPackedZ(pos);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    long p = ChunkPos.toLong(x + dx, z + dz);
                    if (scores.containsKey(p)) check.add(p);
                }
            }
        }

        for (long pos : check) evaluate(ChunkPos.getPackedX(pos), ChunkPos.getPackedZ(pos));
    }

    // Scoring

    private void scoreChunk(WorldChunk chunk) {
        ChunkPos cp = chunk.getPos();
        long pos = cp.toLong();

        if (tooCloseToSpawn(cp.x, cp.z) || isNewChunk(cp.x, cp.z)) {
            scores.remove(pos);
            return;
        }

        ChunkScore score = new ChunkScore();
        boolean natural = false;

        // Palette pass: natural markers, and which sections hold any weighted block.
        ChunkSection[] sections = chunk.getSectionArray();
        boolean[] interesting = new boolean[sections.length];
        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section == null || section.isEmpty()) continue;
            if (!natural && section.hasAny(s -> NATURAL_MARKERS.contains(s.getBlock()))) natural = true;
            interesting[i] = section.hasAny(s -> BLOCKS.containsKey(s.getBlock()));
        }
        if (!natural) natural = nearVillage(cp.x, cp.z);
        double weakFactor = natural ? NATURAL_FACTOR : 1;

        // Block entities.
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            double w = blockEntityWeight(be, strongOut);
            if (w <= 0) continue;
            score.blocks += strongOut[0] ? w : w * weakFactor;
            if (strongOut[0]) score.strong += w;
            score.found.addTo(label(be), 1);
            score.y(be.getPos().getY());
        }

        // Plain blocks, only in sections that may have them.
        Reference2IntOpenHashMap<Block> counts = new Reference2IntOpenHashMap<>();
        int[] minY = new int[sections.length], maxY = new int[sections.length];
        int bottom = chunk.getBottomY();
        for (int i = 0; i < sections.length; i++) {
            if (!interesting[i]) continue;
            ChunkSection section = sections[i];
            int baseY = bottom + i * 16;
            boolean any = false;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        Block block = section.getBlockState(x, y, z).getBlock();
                        if (!BLOCKS.containsKey(block)) continue;
                        counts.addTo(block, 1);
                        if (!any) {
                            minY[i] = baseY + y;
                            any = true;
                        }
                        maxY[i] = baseY + y;
                    }
                }
            }
            if (any) {
                score.y(minY[i]);
                score.y(maxY[i]);
            }
        }

        for (var entry : counts.reference2IntEntrySet()) {
            BlockWeight w = BLOCKS.get(entry.getKey());
            if (w.each <= 0) continue;
            double add = Math.min(w.cap, w.each * entry.getIntValue());
            score.blocks += w.strong ? add : add * weakFactor;
            if (w.strong) score.strong += add;
            score.found.addTo(blockLabel(entry.getKey()), entry.getIntValue());
        }

        score.entities = entityScores.get(pos);
        if (score.total() > 0) scores.put(pos, score);
        else scores.remove(pos);
    }

    private void tallyEntities() {
        Long2DoubleOpenHashMap fresh = new Long2DoubleOpenHashMap();
        boolean end = mc.world.getRegistryKey().getValue().getPath().equals("the_end");

        LongOpenHashSet villages = new LongOpenHashSet();

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof net.minecraft.entity.passive.MerchantEntity || entity instanceof net.minecraft.entity.passive.IronGolemEntity) {
                villages.add(ChunkPos.toLong(entity.getBlockX() >> 4, entity.getBlockZ() >> 4));
                continue;
            }

            double w;
            if (entity instanceof ItemFrameEntity frame) {
                // End cities hang an elytra frame, so frames in the End are ignored.
                if (end) continue;
                w = frame.getHeldItemStack().isEmpty() ? 0.5 : 1;
            }
            else if (entity instanceof ArmorStandEntity) w = 1;
            else if (entity instanceof EndCrystalEntity) {
                if (end) continue;
                w = 2;
            }
            else continue;

            fresh.addTo(ChunkPos.toLong(entity.getBlockX() >> 4, entity.getBlockZ() >> 4), w);
        }

        // Cap the entity part so a mob farm of armor stands can't make a base on its own.
        for (var e : fresh.long2DoubleEntrySet()) e.setValue(Math.min(e.getDoubleValue(), 8));

        // Newly seen villages: score their surroundings again with the village discount.
        for (long v : villages) {
            if (villageChunks.contains(v)) continue;
            int vx = ChunkPos.getPackedX(v), vz = ChunkPos.getPackedZ(v);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) enqueue(ChunkPos.toLong(vx + dx, vz + dz));
        }
        villageChunks.clear();
        villageChunks.addAll(villages);

        LongOpenHashSet changed = new LongOpenHashSet();
        for (long pos : entityScores.keySet()) if (fresh.get(pos) != entityScores.get(pos)) changed.add(pos);
        for (long pos : fresh.keySet()) if (fresh.get(pos) != entityScores.get(pos)) changed.add(pos);

        entityScores.clear();
        entityScores.putAll(fresh);

        LongOpenHashSet updated = new LongOpenHashSet();
        for (long pos : changed) {
            int x = ChunkPos.getPackedX(pos), z = ChunkPos.getPackedZ(pos);
            if (tooCloseToSpawn(x, z) || isNewChunk(x, z)) continue;
            ChunkScore score = scores.get(pos);
            if (score == null) {
                if (fresh.get(pos) <= 0) continue;
                score = new ChunkScore();
                scores.put(pos, score);
            }
            score.entities = fresh.get(pos);
            updated.add(pos);
        }
        evaluateAround(updated);
    }

    private boolean nearVillage(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (villageChunks.contains(ChunkPos.toLong(x + dx, z + dz))) return true;
            }
        }
        return false;
    }

    private boolean tooCloseToSpawn(int chunkX, int chunkZ) {
        double bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;
        return bx * bx + bz * bz < (double) minDistance.get() * minDistance.get();
    }

    private boolean isNewChunk(int chunkX, int chunkZ) {
        if (!skipNewChunks.get()) return false;
        NewChunks newChunks = Modules.get().get(NewChunks.class);
        return newChunks != null && newChunks.isActive() && newChunks.getAge(chunkX, chunkZ) == NewChunks.Age.New;
    }

    private void evaluate(int x, int z) {
        ChunkScore own = scores.get(ChunkPos.toLong(x, z));
        if (own == null || own.total() <= 0) return;

        double cluster = 0, strong = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkScore s = scores.get(ChunkPos.toLong(x + dx, z + dz));
                if (s != null) {
                    cluster += s.total();
                    strong += s.strongTotal();
                }
            }
        }

        boolean single = own.total() >= minScore.get();
        // A cluster only counts from a chunk that holds a real part of it, so one shulker next to a base isn't a new base.
        // And it needs some evidence that never occurs naturally: a field of obsidian or chests alone isn't enough.
        boolean grouped = cluster >= clusterScore.get() && own.total() >= minScore.get() * 0.3 && strong >= 2;
        if (!single && !grouped) return;

        report(x, z, Math.max(own.total(), cluster), own);
    }

    private void report(int x, int z, double score, ChunkScore evidence) {
        int merge = mergeDistance.get();
        for (Base base : bases) {
            if (!base.dimension.equals(dimension) || !base.server.equals(server)) continue;
            if (!base.near(x, z, merge)) continue;
            base.include(x, z);

            // Same base. Move it to the strongest chunk and keep quiet.
            if (score > base.score) {
                base.score = score;
                base.chunkX = x;
                base.chunkZ = z;
                base.summary = summary(evidence);
                base.minY = evidence.minY;
                base.maxY = evidence.maxY;
            }
            return;
        }

        Base base = new Base(server, dimension, x, z);
        base.score = score;
        base.summary = summary(evidence);
        base.minY = evidence.minY;
        base.maxY = evidence.maxY;
        bases.add(base);
        announce(base);
    }

    private void announce(Base base) {
        String where = base.blockX() + ", " + base.blockZ();

        if (hudAlert.get()) {
            Notifications.post("Possible base", where + " · " + base.summary, Notifications.Kind.Good, "base-" + base.chunkX + "," + base.chunkZ);
        }
        if (chatAlert.get()) {
            info("Possible base at (highlight)%s(default), score (highlight)%.0f(default): %s", where, base.score, base.summary);
        }
        if (autoWaypoint.get()) {
            String name = "Base " + base.blockX() + " " + base.blockZ();
            if (Waypoints.get().get(name) == null) {
                int y = base.maxY != Integer.MIN_VALUE ? base.maxY : (mc.player != null ? mc.player.getBlockY() : 64);
                Waypoints.get().add(new Waypoint.Builder()
                    .name(name)
                    .pos(new BlockPos(base.blockX(), y, base.blockZ()))
                    .dimension(PlayerUtils.getDimension())
                    .build());
            }
        }
        if (log.get()) writeLog(base);
    }

    private void writeLog(Base base) {
        File file = new File(new File(GundiClient.FOLDER, "bases"), Utils.getFileWorldName() + ".csv");
        boolean header = !file.exists();
        file.getParentFile().mkdirs();
        try (Writer w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8))) {
            if (header) w.write("time,dimension,x,z,score,evidence\n");
            w.write(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "," + base.dimension + ","
                + base.blockX() + "," + base.blockZ() + "," + Math.round(base.score) + ",\"" + base.summary.replace("\"", "'") + "\"\n");
        } catch (IOException e) {
            GundiClient.LOG.error("Base Finder: could not write {}", file, e);
        }
    }

    private static String summary(ChunkScore s) {
        List<Object2IntMap.Entry<String>> list = new ArrayList<>(s.found.object2IntEntrySet());
        list.sort((a, b) -> Integer.compare(b.getIntValue(), a.getIntValue()));

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(4, list.size()); i++) {
            if (i > 0) sb.append(", ");
            sb.append(list.get(i).getIntValue()).append(' ').append(list.get(i).getKey());
        }
        if (s.entities > 0) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append("frames/stands");
        }
        return sb.isEmpty() ? "mixed evidence" : sb.toString();
    }

    private static String label(BlockEntity be) {
        if (be instanceof ShulkerBoxBlockEntity) return "shulker";
        if (be instanceof EnderChestBlockEntity) return "ender chest";
        if (be instanceof BeaconBlockEntity) return "beacon";
        if (be instanceof EnchantingTableBlockEntity) return "enchanting table";
        if (be instanceof ChestBlockEntity) return "chest";
        if (be instanceof BarrelBlockEntity) return "barrel";
        if (be instanceof HopperBlockEntity) return "hopper";
        if (be instanceof AbstractFurnaceBlockEntity) return "furnace";
        if (be instanceof BedBlockEntity) return "bed";
        if (be instanceof SignBlockEntity || be instanceof HangingSignBlockEntity) return "sign";
        if (be instanceof BannerBlockEntity) return "banner";
        return "block";
    }

    private static String blockLabel(Block block) {
        if (block.getTranslationKey().endsWith("_concrete")) return "concrete";
        return block.getName().getString().toLowerCase(Locale.ROOT);
    }

    // Render

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (!render.get() || bases.isEmpty() || mc.player == null) return;

        Base nearest = null;
        double best = Double.MAX_VALUE;

        for (Base base : bases) {
            if (!base.dimension.equals(dimension) || !base.server.equals(server)) continue;

            double dx = base.blockX() - mc.player.getX(), dz = base.blockZ() - mc.player.getZ();
            double d = dx * dx + dz * dz;
            if (d < best) {
                best = d;
                nearest = base;
            }

            int y1 = base.minY != Integer.MAX_VALUE ? base.minY : mc.world.getBottomY();
            int y2 = base.maxY != Integer.MIN_VALUE ? base.maxY + 1 : y1 + 1;
            double x1 = base.chunkX * 16, z1 = base.chunkZ * 16;
            event.renderer.box(x1, y1, z1, x1 + 16, y2, z1 + 16, sideColor.get(), lineColor.get(), shapeMode.get(), 0);
        }

        if (tracer.get() && nearest != null && com.gundi.client.utils.render.RenderUtils.center != null) {
            var from = com.gundi.client.utils.render.RenderUtils.center;
            int ty = nearest.maxY != Integer.MIN_VALUE ? nearest.maxY : mc.player.getBlockY();
            event.renderer.line(from.x, from.y, from.z, nearest.blockX(), ty, nearest.blockZ(), lineColor.get());
        }
    }

    @Override
    public String getInfoString() {
        if (bases.isEmpty()) return null;
        return Integer.toString(bases.size());
    }
}
