/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.settings;

import com.mojang.serialization.Lifecycle;
import it.unimi.dsi.fastutil.objects.ObjectIterators;
import com.gundi.client.GundiClient;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.SimpleRegistry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Stream;

public class StorageBlockListSetting extends Setting<List<BlockEntityType<?>>> {
    public static final BlockEntityType<?>[] STORAGE_BLOCKS = new BlockEntityType[]{
        BlockEntityType.BARREL,
        BlockEntityType.BLAST_FURNACE,
        BlockEntityType.BREWING_STAND,
        BlockEntityType.CAMPFIRE,
        BlockEntityType.CHEST,
        BlockEntityType.CHISELED_BOOKSHELF,
        BlockEntityType.CRAFTER,
        BlockEntityType.DISPENSER,
        BlockEntityType.DECORATED_POT,
        BlockEntityType.DROPPER,
        BlockEntityType.ENDER_CHEST,
        BlockEntityType.FURNACE,
        BlockEntityType.HOPPER,
        BlockEntityType.SHULKER_BOX,
        BlockEntityType.SMOKER,
        BlockEntityType.TRAPPED_CHEST,
    };

    public static final Registry<BlockEntityType<?>> REGISTRY = new SRegistry();

    /** How a storage block is shown in the GUI: its item icon and name. */
    public record Info(Item item, String name) {}

    private static final Map<BlockEntityType<?>, Info> INFO = new HashMap<>();
    private static final Info UNKNOWN = new Info(Items.BARRIER, "Unknown");

    static {
        INFO.put(BlockEntityType.BARREL, new Info(Items.BARREL, "Barrel"));
        INFO.put(BlockEntityType.BLAST_FURNACE, new Info(Items.BLAST_FURNACE, "Blast Furnace"));
        INFO.put(BlockEntityType.BREWING_STAND, new Info(Items.BREWING_STAND, "Brewing Stand"));
        INFO.put(BlockEntityType.CAMPFIRE, new Info(Items.CAMPFIRE, "Campfire"));
        INFO.put(BlockEntityType.CHEST, new Info(Items.CHEST, "Chest"));
        INFO.put(BlockEntityType.CHISELED_BOOKSHELF, new Info(Items.CHISELED_BOOKSHELF, "Chiseled Bookshelf"));
        INFO.put(BlockEntityType.CRAFTER, new Info(Items.CRAFTER, "Crafter"));
        INFO.put(BlockEntityType.DISPENSER, new Info(Items.DISPENSER, "Dispenser"));
        INFO.put(BlockEntityType.DECORATED_POT, new Info(Items.DECORATED_POT, "Decorated Pot"));
        INFO.put(BlockEntityType.DROPPER, new Info(Items.DROPPER, "Dropper"));
        INFO.put(BlockEntityType.ENDER_CHEST, new Info(Items.ENDER_CHEST, "Ender Chest"));
        INFO.put(BlockEntityType.FURNACE, new Info(Items.FURNACE, "Furnace"));
        INFO.put(BlockEntityType.HOPPER, new Info(Items.HOPPER, "Hopper"));
        INFO.put(BlockEntityType.SHULKER_BOX, new Info(Items.SHULKER_BOX, "Shulker Box"));
        INFO.put(BlockEntityType.SMOKER, new Info(Items.SMOKER, "Smoker"));
        INFO.put(BlockEntityType.TRAPPED_CHEST, new Info(Items.TRAPPED_CHEST, "Trapped Chest"));
    }

    public static Info info(BlockEntityType<?> type) {
        return INFO.getOrDefault(type, UNKNOWN);
    }

    public StorageBlockListSetting(String name, String description, List<BlockEntityType<?>> defaultValue, Consumer<List<BlockEntityType<?>>> onChanged, Consumer<Setting<List<BlockEntityType<?>>>> onModuleActivated, IVisible visible) {
        super(name, description, defaultValue, onChanged, onModuleActivated, visible);
    }

    @Override
    public void resetImpl() {
        value = new ArrayList<>(defaultValue);
    }

    @Override
    protected List<BlockEntityType<?>> parseImpl(String str) {
        String[] values = str.split(",");
        List<BlockEntityType<?>> blocks = new ArrayList<>(values.length);

        try {
            for (String value : values) {
                BlockEntityType<?> block = parseId(Registries.BLOCK_ENTITY_TYPE, value);
                if (block != null) blocks.add(block);
            }
        } catch (Exception ignored) {
        }

        return blocks;
    }

    @Override
    protected boolean isValueValid(List<BlockEntityType<?>> value) {
        return true;
    }

    @Override
    public Iterable<Identifier> getIdentifierSuggestions() {
        return Registries.BLOCK_ENTITY_TYPE.getIds();
    }

    @Override
    public NbtCompound save(NbtCompound tag) {
        NbtList valueTag = new NbtList();
        for (BlockEntityType<?> type : get()) {
            Identifier id = Registries.BLOCK_ENTITY_TYPE.getId(type);
            if (id != null) valueTag.add(NbtString.of(id.toString()));
        }
        tag.put("value", valueTag);

        return tag;
    }

    @Override
    public List<BlockEntityType<?>> load(NbtCompound tag) {
        get().clear();

        NbtList valueTag = tag.getListOrEmpty("value");
        for (NbtElement tagI : valueTag) {
            BlockEntityType<?> type = Registries.BLOCK_ENTITY_TYPE.get(Identifier.of(tagI.asString().orElse("")));
            if (type != null) get().add(type);
        }

        return get();
    }

    public static class Builder extends SettingBuilder<Builder, List<BlockEntityType<?>>, StorageBlockListSetting> {
        public Builder() {
            super(new ArrayList<>(0));
        }

        public Builder defaultValue(BlockEntityType<?>... defaults) {
            return defaultValue(defaults != null ? Arrays.asList(defaults) : new ArrayList<>());
        }

        @Override
        public StorageBlockListSetting build() {
            return new StorageBlockListSetting(name, description, defaultValue, onChanged, onModuleActivated, visible);
        }
    }

    private static class SRegistry extends SimpleRegistry<BlockEntityType<?>> {
        public SRegistry() {
            super(RegistryKey.ofRegistry(GundiClient.identifier("storage-blocks")), Lifecycle.stable());
        }

        @Override
        public int size() {
            return STORAGE_BLOCKS.length;
        }

        @Nullable
        @Override
        public Identifier getId(BlockEntityType<?> entry) {
            return null;
        }

        @Override
        public Optional<RegistryKey<BlockEntityType<?>>> getKey(BlockEntityType<?> entry) {
            return Optional.empty();
        }

        @Override
        public int getRawId(@Nullable BlockEntityType<?> entry) {
            return 0;
        }

        @Nullable
        @Override
        public BlockEntityType<?> get(@Nullable RegistryKey<BlockEntityType<?>> key) {
            return null;
        }

        @Nullable
        @Override
        public BlockEntityType<?> get(@Nullable Identifier id) {
            return null;
        }

        @Override
        public Lifecycle getLifecycle() {
            return null;
        }

        @Override
        public Set<Identifier> getIds() {
            return null;
        }

        @Override
        public BlockEntityType<?> getOrThrow(int index) {
            return super.getOrThrow(index);
        }

        @Override
        public boolean containsId(Identifier id) {
            return false;
        }

        @Nullable
        @Override
        public BlockEntityType<?> get(int index) {
            return null;
        }

        @NotNull
        @Override
        public Iterator<BlockEntityType<?>> iterator() {
            return ObjectIterators.wrap(STORAGE_BLOCKS);
        }

        @Override
        public boolean contains(RegistryKey<BlockEntityType<?>> key) {
            return false;
        }

        @Override
        public Set<Map.Entry<RegistryKey<BlockEntityType<?>>, BlockEntityType<?>>> getEntrySet() {
            return null;
        }

        @Override
        public Optional<RegistryEntry.Reference<BlockEntityType<?>>> getRandom(net.minecraft.util.math.random.Random random) {
            return Optional.empty();
        }

        @Override
        public Registry<BlockEntityType<?>> freeze() {
            return null;
        }

        @Override
        public RegistryEntry.Reference<BlockEntityType<?>> createEntry(BlockEntityType<?> value) {
            return null;
        }

        @Override
        public Optional<RegistryEntry.Reference<BlockEntityType<?>>> getEntry(int rawId) {
            return Optional.empty();
        }

        @Override
        public Optional<RegistryEntry.Reference<BlockEntityType<?>>> getEntry(Identifier id) {
            return Optional.empty();
        }

        @Override
        public Stream<RegistryEntry.Reference<BlockEntityType<?>>> streamEntries() {
            return null;
        }

        @Override
        public Stream<RegistryEntryList.Named<BlockEntityType<?>>> streamTags() {
            return null;
        }

        @Override
        public Set<RegistryKey<BlockEntityType<?>>> getKeys() {
            return null;
        }
    }
}
