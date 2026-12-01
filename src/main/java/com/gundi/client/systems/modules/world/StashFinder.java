/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.world;

import com.google.common.reflect.TypeToken;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.gundi.client.GundiClient;
import com.gundi.client.events.render.Render3DEvent;
import com.gundi.client.events.world.ChunkDataEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.pathing.PathManagers;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.settings.extras.ModuleExtras;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.ListRow;
import com.gundi.client.ui.settings.extras.ItemList;
import com.gundi.client.ui.settings.extras.ExtrasContext;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.core.Component;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.Keybind;
import com.gundi.client.utils.misc.text.RunnableClickEvent;
import com.gundi.client.utils.player.ChatUtils;
import com.gundi.client.utils.render.GundiToast;
import com.gundi.client.utils.render.RenderUtils;
import com.gundi.client.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.*;
import net.minecraft.item.Items;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import com.gundi.client.systems.waypoints.Waypoint;
import com.gundi.client.systems.waypoints.Waypoints;
import com.gundi.client.utils.player.PlayerUtils;
import com.gundi.client.utils.misc.Notifications;
import java.util.Locale;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

import java.io.*;
import java.util.*;

public class StashFinder extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private static final List<Block> DEFAULT_SUPPORT_BLOCK_BLACKLIST = List.of(
        Blocks.OXIDIZED_COPPER,
        Blocks.OXIDIZED_CUT_COPPER,
        Blocks.TUFF_BRICKS,
        Blocks.WAXED_COPPER_BLOCK,
        Blocks.WAXED_OXIDIZED_COPPER,
        Blocks.WAXED_OXIDIZED_CUT_COPPER,
        Blocks.BARREL,
        Blocks.WAXED_COPPER_BULB
    );

    private final Setting<List<BlockEntityType<?>>> storageBlocks = sgGeneral.add(new StorageBlockListSetting.Builder()
        .name("storage-blocks")
        .description("Select the storage blocks to search for.")
        .defaultValue(StorageBlockListSetting.STORAGE_BLOCKS)
        .build()
    );

    private final Setting<Integer> minimumStorageCount = sgGeneral.add(new IntSetting.Builder()
        .name("minimum-storage-count")
        .description("The minimum amount of storage blocks in a chunk to record the chunk.")
        .defaultValue(4)
        .min(1)
        .sliderMin(1)
        .build()
    );

    private final Setting<List<Block>> blacklistedBlocks = sgGeneral.add(new BlockListSetting.Builder()
        .name("blacklisted-support-blocks")
        .description("Blocks that prevent counting a storage block entity when it sits on them.")
        .defaultValue(DEFAULT_SUPPORT_BLOCK_BLACKLIST)
        .build()
    );

    private final Setting<Integer> minimumDistance = sgGeneral.add(new IntSetting.Builder()
        .name("minimum-distance")
        .description("The minimum distance you must be from spawn to record a certain chunk.")
        .defaultValue(0)
        .min(0)
        .sliderMax(10000)
        .build()
    );

    private final Setting<Boolean> sendNotifications = sgGeneral.add(new BoolSetting.Builder()
        .name("notifications")
        .description("Sends Minecraft notifications when new stashes are found.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Mode> notificationMode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("notification-mode")
        .description("The mode to use for notifications.")
        .defaultValue(Mode.Both)
        .visible(sendNotifications::get)
        .build()
    );

    private final Setting<Boolean> hudNotifications = sgGeneral.add(new BoolSetting.Builder()
        .name("hud-notifications")
        .description("Also shows found stashes on the Notifications HUD element.")
        .defaultValue(false)
        .visible(sendNotifications::get)
        .build()
    );

    private final Setting<Boolean> autoWaypoint = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-waypoint")
        .description("Creates a waypoint at each new stash.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> waypointMinCount = sgGeneral.add(new IntSetting.Builder()
        .name("waypoint-min-count")
        .description("Storage blocks a chunk needs before it gets a waypoint. Shulker boxes count three times.")
        .defaultValue(10)
        .range(1, 1000)
        .sliderRange(1, 100)
        .visible(autoWaypoint::get)
        .build()
    );

    private final Setting<Boolean> renderTracer = sgRender.add(new BoolSetting.Builder()
        .name("render-tracer")
        .description("Renders a tracer to the last found stash.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> traceColor = sgRender.add(new ColorSetting.Builder()
        .name("tracer-color")
        .description("Color of the stash tracer.")
        .defaultValue(new SettingColor(255, 215, 0, 255))
        .visible(renderTracer::get)
        .build()
    );

    private final Setting<Integer> traceArrivalDistance = sgRender.add(new IntSetting.Builder()
        .name("tracer-hide-at-distance")
        .description("Hide the trace when you are this close to the stash.")
        .defaultValue(16)
        .min(1)
        .sliderMin(1)
        .sliderMax(50)
        .visible(renderTracer::get)
        .build()
    );

    private final Setting<Integer> traceMaxDistance = sgRender.add(new IntSetting.Builder()
        .name("tracer-max-distance")
        .description("Hide the trace when you are farther than this distance from the stash.")
        .defaultValue(2000)
        .min(10)
        .sliderMin(50)
        .sliderMax(10000)
        .visible(renderTracer::get)
        .build()
    );

    private final Setting<Boolean> renderChunkColumn = sgRender.add(new BoolSetting.Builder()
        .name("render-chunk-column")
        .description("Renders a vertical column at the center of traced chunks.")
        .defaultValue(false)
        .build()
    );

    private final Setting<SettingColor> traceColumnColor = sgRender.add(new ColorSetting.Builder()
        .name("chunk-column-color")
        .description("Color of the stash tracer column.")
        .defaultValue(new SettingColor(255, 215, 0, 100))
        .visible(renderChunkColumn::get)
        .build()
    );

    private final Setting<Keybind> clearTracesBind = sgRender.add(new KeybindSetting.Builder()
        .name("clear-traces-bind")
        .description("Keybind to clear all stash traces.")
        .defaultValue(Keybind.none())
        .build()
    );

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Map<ChunkPos, Vec3d> tracerPositions = new HashMap<>();
    public List<Chunk> chunks = new ArrayList<>();

    public StashFinder() {
        super(Categories.World, "stash-finder", "Searches loaded chunks for storage blocks. Saves to <your minecraft folder>/gundi-client");
    }

    @Override
    public void onActivate() {
        load();
    }

    // Saving rewrote both files on the render thread for every stash chunk that loaded, which stutters when flying
    // through a big stash area. Now changes are written at most once every few seconds, and when the module turns off.
    private static final long SAVE_INTERVAL_MS = 5000;
    private boolean dirty;
    private long lastSave;

    @Override
    public void onDeactivate() {
        if (dirty) save();
    }

    private void markDirty() {
        dirty = true;
    }

    private void save() {
        dirty = false;
        lastSave = System.currentTimeMillis();
        saveJson();
        saveCsv();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (dirty && System.currentTimeMillis() - lastSave > SAVE_INTERVAL_MS) save();

        if (!clearTracesBind.get().isPressed()) return;
        tracerPositions.clear();
    }

    private void onNewStash(Chunk chunk) {
        if (hudNotifications.get() && sendNotifications.get()) {
            Notifications.post("Stash found", String.format(Locale.ROOT, "%d storage at %d, %d (%d shulkers)", chunk.getTotal(), chunk.x, chunk.z, chunk.shulkers), Notifications.Kind.Good, "stash-" + chunk.chunkPos.toLong());
        }

        if (autoWaypoint.get() && chunk.getTotal() + chunk.shulkers * 2 >= waypointMinCount.get()) {
            String name = "Stash " + chunk.x + " " + chunk.z;
            if (Waypoints.get().get(name) == null) {
                int y = mc.player != null ? mc.player.getBlockY() : 64;
                Waypoints.get().add(new Waypoint.Builder()
                    .name(name)
                    .pos(new BlockPos(chunk.x, y, chunk.z))
                    .dimension(PlayerUtils.getDimension())
                    .build());
            }
        }
    }

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        // Check the distance.
        double chunkXAbs = Math.abs(event.chunk().getPos().x * 16);
        double chunkZAbs = Math.abs(event.chunk().getPos().z * 16);
        if (Math.sqrt(chunkXAbs * chunkXAbs + chunkZAbs * chunkZAbs) < minimumDistance.get()) return;

        Chunk chunk = new Chunk(event.chunk().getPos());

        List<Block> blockBlacklist = blacklistedBlocks.get();

        for (BlockEntity blockEntity : event.chunk().getBlockEntities().values()) {
            if (!storageBlocks.get().contains(blockEntity.getType())) continue;

            if (!blockBlacklist.isEmpty()) {
                BlockPos below = blockEntity.getPos().down();
                if (blockBlacklist.contains(event.chunk().getBlockState(below).getBlock())) continue;
            }

            if (blockEntity instanceof ChestBlockEntity) chunk.chests++;
            else if (blockEntity instanceof BarrelBlockEntity) chunk.barrels++;
            else if (blockEntity instanceof ShulkerBoxBlockEntity) chunk.shulkers++;
            else if (blockEntity instanceof EnderChestBlockEntity) chunk.enderChests++;
            else if (blockEntity instanceof AbstractFurnaceBlockEntity) chunk.furnaces++;
            else if (blockEntity instanceof DispenserBlockEntity) chunk.dispensersDroppers++;
            else if (blockEntity instanceof HopperBlockEntity) chunk.hoppers++;
        }

        if (chunk.getTotal() >= minimumStorageCount.get()) {
            Chunk prevChunk = null;
            int i = chunks.indexOf(chunk);

            if (i < 0) chunks.add(chunk);
            else prevChunk = chunks.set(i, chunk);

            if (renderTracer.get()) {
                double y = mc.player != null ? mc.player.getEyeY() : 0.0;
                tracerPositions.put(chunk.chunkPos, new Vec3d(chunk.x, y, chunk.z));
            }

            markDirty();

            if (!chunk.equals(prevChunk) || !chunk.countsEqual(prevChunk)) onNewStash(chunk);

            if (sendNotifications.get() && (!chunk.equals(prevChunk) || !chunk.countsEqual(prevChunk))) {
                switch (notificationMode.get()) {
                    case Chat -> sendChatNotification(chunk);
                    case Toast -> {
                        GundiToast toast = new GundiToast.Builder(title).icon(Items.CHEST).text("Found Stash!").build();
                        mc.getToastManager().add(toast);
                    }
                    case Both -> {
                        sendChatNotification(chunk);
                        GundiToast toast = new GundiToast.Builder(title).icon(Items.CHEST).text("Found Stash!").build();
                        mc.getToastManager().add(toast);
                    }
                }
            }
        }
    }

    @Override
    public ModuleExtras extras() {
        return new ModuleExtras("Found chunks").content(ctx -> new Column(
            new ButtonRow()
                .button(() -> "Clear chunks", () -> {
                    chunks.clear();
                    tracerPositions.clear();
                }, "Forget every chunk found so far")
                .button(() -> "Reset tracers", tracerPositions::clear, "Turn off every chunk's tracer"),
            new ItemList<>(() -> {
                chunks.sort(Comparator.comparingInt(value -> -value.getTotal()));
                return chunks;
            }, chunk -> chunkRow(ctx, chunk), "No stashes found yet.")
        ));
    }

    private ListRow chunkRow(ExtrasContext ctx, Chunk chunk) {
        return new ListRow(() -> chunk.x + ", " + chunk.z)
            .subtitle(() -> chunk.getTotal() + " containers")
            .toggle(UiIcons::eye, () -> tracerPositions.containsKey(chunk.chunkPos), () -> {
                if (tracerPositions.containsKey(chunk.chunkPos)) tracerPositions.remove(chunk.chunkPos);
                else tracerPositions.put(chunk.chunkPos, new Vec3d(chunk.x, mc.player != null ? mc.player.getEyeY() : 0.0, chunk.z));
            }, "Hide the tracer", "Show a tracer to this chunk")
            .action(UiIcons::dots, "Details", () -> ctx.openPage("Chunk at " + chunk.x + ", " + chunk.z, () -> chunkDetails(chunk)))
            .action(UiIcons::navigate, "Go there (Baritone)", () -> PathManagers.get().moveTo(new BlockPos(chunk.x, 0, chunk.z), true))
            .delete(() -> {
                if (chunks.remove(chunk)) {
                    tracerPositions.remove(chunk.chunkPos);
                    saveJson();
                    saveCsv();
                }
            });
    }

    private static Component chunkDetails(Chunk chunk) {
        Column column = new Column();
        column.spacing = 0;
        String[] names = {"Total", "Chests", "Barrels", "Shulkers", "Ender chests", "Furnaces", "Dispensers and droppers", "Hoppers"};
        int[] counts = {chunk.getTotal(), chunk.chests, chunk.barrels, chunk.shulkers, chunk.enderChests, chunk.furnaces, chunk.dispensersDroppers, chunk.hoppers};
        for (int i = 0; i < names.length; i++) {
            String count = String.valueOf(counts[i]);
            column.add(new ListRow(names[i]).subtitle(() -> count));
        }
        return column;
    }

    private void load() {
        boolean loaded = false;

        // Try to load json
        File file = getJsonFile();
        if (file.exists()) {
            try {
                FileReader reader = new FileReader(file);
                chunks = GSON.fromJson(reader, new TypeToken<List<Chunk>>() {}.getType());
                reader.close();

                for (Chunk chunk : chunks) chunk.calculatePos();

                loaded = true;
            } catch (Exception ignored) {
                if (chunks == null) chunks = new ArrayList<>();
            }
        }

        // Try to load csv
        file = getCsvFile();
        if (!loaded && file.exists()) {
            try {
                BufferedReader reader = new BufferedReader(new FileReader(file));
                reader.readLine();

                String line;
                while ((line = reader.readLine()) != null) {
                    String[] values = line.split(" ");
                    Chunk chunk = new Chunk(new ChunkPos(Integer.parseInt(values[0]), Integer.parseInt(values[1])));

                    chunk.chests = Integer.parseInt(values[2]);
                    chunk.shulkers = Integer.parseInt(values[3]);
                    chunk.enderChests = Integer.parseInt(values[4]);
                    chunk.furnaces = Integer.parseInt(values[5]);
                    chunk.dispensersDroppers = Integer.parseInt(values[6]);
                    chunk.hoppers = Integer.parseInt(values[7]);

                    chunks.add(chunk);
                }

                reader.close();
            } catch (Exception ignored) {
                if (chunks == null) chunks = new ArrayList<>();
            }
        }
    }

    private void saveCsv() {
        try {
            File file = getCsvFile();
            file.getParentFile().mkdirs();
            Writer writer = new FileWriter(file);

            writer.write("X,Z,Chests,Barrels,Shulkers,EnderChests,Furnaces,DispensersDroppers,Hoppers\n");
            for (Chunk chunk : chunks) chunk.write(writer);

            writer.close();
        } catch (IOException e) {
            GundiClient.LOG.error("Error while writing the stash list to csv", e);
        }
    }

    private void saveJson() {
        try {
            File file = getJsonFile();
            file.getParentFile().mkdirs();
            Writer writer = new FileWriter(file);
            GSON.toJson(chunks, writer);
            writer.close();
        } catch (IOException e) {
            GundiClient.LOG.error("Error while writing the stash list to json", e);
        }
    }

    private File getJsonFile() {
        return new File(new File(new File(GundiClient.FOLDER, "stashes"), Utils.getFileWorldName()), "stashes.json");
    }

    private File getCsvFile() {
        return new File(new File(new File(GundiClient.FOLDER, "stashes"), Utils.getFileWorldName()), "stashes.csv");
    }

    @Override
    public String getInfoString() {
        return String.valueOf(chunks.size());
    }

    private void sendChatNotification(Chunk chunk) {
        MutableText coords = Text.literal(chunk.x + ", " + chunk.z)
            .setStyle(Style.EMPTY
                .withColor(Formatting.WHITE)
                .withFormatting(Formatting.UNDERLINE)
                .withHoverEvent(new HoverEvent.ShowText(Text.literal("Path to stash")))
                .withClickEvent(new RunnableClickEvent(() -> PathManagers.get().moveTo(new BlockPos(chunk.x, 0, chunk.z), true))));

        MutableText message = Text.literal("Found stash at ")
            .formatted(Formatting.GRAY)
            .append(Text.literal("[").formatted(Formatting.GRAY))
            .append(coords)
            .append(Text.literal("]").formatted(Formatting.GRAY))
            .append(Text.literal(".").formatted(Formatting.GRAY));

        ChatUtils.sendMsg(message);
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (tracerPositions.isEmpty() || mc.player == null) return;

        double playerX = mc.player.getX();
        double playerZ = mc.player.getZ();

        tracerPositions.entrySet().removeIf(entry -> {
            Vec3d pos = entry.getValue();
            double horizontalDist = Math.hypot(pos.x - playerX, pos.z - playerZ);
            return horizontalDist <= traceArrivalDistance.get();
        });

        if (!renderTracer.get() && !renderChunkColumn.get()) return;

        for (Vec3d pos : tracerPositions.values()) {
            double horizontalDist = Math.hypot(pos.x - playerX, pos.z - playerZ);
            if (horizontalDist > traceMaxDistance.get()) continue;

            if (renderTracer.get()) {
                event.renderer.line(
                    RenderUtils.center.x, RenderUtils.center.y, RenderUtils.center.z, pos.x, mc.player.getEyeY(), pos.z, traceColor.get()
                );
            }

            if (renderChunkColumn.get()) {
                double x1 = pos.x - 0.5;
                double x2 = pos.x + 0.5;
                double z1 = pos.z - 0.5;
                double z2 = pos.z + 0.5;

                int bottomY = mc.world.getBottomY();
                int topY = bottomY + mc.world.getDimension().height();

                event.renderer.line(x1, bottomY, z1, x1, topY, z1, traceColumnColor.get());
                event.renderer.line(x1, bottomY, z2, x1, topY, z2, traceColumnColor.get());
                event.renderer.line(x2, bottomY, z1, x2, topY, z1, traceColumnColor.get());
                event.renderer.line(x2, bottomY, z2, x2, topY, z2, traceColumnColor.get());
            }
        }
    }

    public enum Mode {
        Chat,
        Toast,
        Both
    }

    public static class Chunk {
        private static final StringBuilder sb = new StringBuilder();

        public ChunkPos chunkPos;
        public transient int x, z;
        public int chests, barrels, shulkers, enderChests, furnaces, dispensersDroppers, hoppers;

        public Chunk(ChunkPos chunkPos) {
            this.chunkPos = chunkPos;

            calculatePos();
        }

        public void calculatePos() {
            x = chunkPos.x * 16 + 8;
            z = chunkPos.z * 16 + 8;
        }

        public int getTotal() {
            return chests + barrels + shulkers + enderChests + furnaces + dispensersDroppers + hoppers;
        }

        public void write(Writer writer) throws IOException {
            sb.setLength(0);
            sb.append(x).append(',').append(z).append(',');
            sb.append(chests).append(',').append(barrels).append(',').append(shulkers).append(',').append(enderChests).append(',').append(furnaces).append(',').append(dispensersDroppers).append(',').append(hoppers).append('\n');
            writer.write(sb.toString());
        }

        public boolean countsEqual(Chunk c) {
            if (c == null) return false;
            return chests != c.chests || barrels != c.barrels || shulkers != c.shulkers || enderChests != c.enderChests || furnaces != c.furnaces || dispensersDroppers != c.dispensersDroppers || hoppers != c.hoppers;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Chunk chunk = (Chunk) o;
            return Objects.equals(chunkPos, chunk.chunkPos);
        }

        @Override
        public int hashCode() {
            return Objects.hash(chunkPos);
        }
    }

}
