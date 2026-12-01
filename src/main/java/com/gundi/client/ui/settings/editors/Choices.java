package com.gundi.client.ui.settings.editors;

import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.utils.misc.MyPotion;
import com.gundi.client.utils.misc.Names;
import com.gundi.client.utils.network.PacketUtils;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import org.apache.commons.lang3.StringUtils;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What a list or pick setting chooses from, and how each choice is shown: its name, an optional faint detail (also
 * searched), extra search words, and an optional item icon.
 */
public final class Choices<T> {
    public final String title;
    private final Supplier<Collection<T>> universe;
    private final Function<T, String> name;
    private Function<T, String> detail = t -> null;
    private Function<T, String> searchExtra = t -> null;
    private Function<T, ItemStack> icon;

    private Choices(String title, Supplier<Collection<T>> universe, Function<T, String> name) {
        this.title = title;
        this.universe = universe;
        this.name = name;
    }

    private Choices<T> detail(Function<T, String> detail) {
        this.detail = detail;
        return this;
    }

    private Choices<T> search(Function<T, String> searchExtra) {
        this.searchExtra = searchExtra;
        return this;
    }

    private Choices<T> icon(Function<T, ItemStack> icon) {
        this.icon = icon;
        return this;
    }

    public Collection<T> all() {
        return universe.get();
    }

    public String name(T value) {
        return name.apply(value);
    }

    public String detail(T value) {
        return detail.apply(value);
    }

    /** Everything a search matches against, besides the name. */
    public String searchText(T value) {
        String d = detail.apply(value), e = searchExtra.apply(value);
        return (d == null ? "" : d) + " " + (e == null ? "" : e);
    }

    public ItemStack icon(T value) {
        return icon == null ? null : icon.apply(value);
    }

    public boolean hasIcons() {
        return icon != null;
    }

    /** Choices for something that isn't a setting type (fonts, say). */
    public static <T> Choices<T> custom(String title, Supplier<Collection<T>> all, Function<T, String> name) {
        return new Choices<>(title, all, name);
    }

    // Per setting type

    /** The choices for a list or single-pick setting, or null if it isn't one. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Choices<?> of(Setting<?> setting) {
        if (setting instanceof BlockListSetting s) return blocks(s.filter, true);
        if (setting instanceof BlockSetting s) return blocks(s.filter, false);
        if (setting instanceof ItemListSetting s) return items(s.filter);
        if (setting instanceof ItemSetting s) return items(s.filter);
        if (setting instanceof EntityTypeListSetting s) return entities(s.filter);
        if (setting instanceof EnchantmentListSetting) return enchantments();
        if (setting instanceof StatusEffectListSetting) return effects();
        if (setting instanceof ParticleTypeListSetting) return particles();
        if (setting instanceof SoundEventListSetting) return sounds();
        if (setting instanceof ModuleListSetting) return modules();
        if (setting instanceof PacketListSetting s) return packets(s.filter);
        if (setting instanceof ScreenHandlerListSetting) return screenHandlers();
        if (setting instanceof StorageBlockListSetting) return storageBlocks();
        if (setting instanceof PotionSetting) return potions();
        return null;
    }

    private static <T> Supplier<Collection<T>> registry(Iterable<T> registry, Predicate<T> include) {
        return () -> {
            List<T> list = new ArrayList<>();
            for (T t : registry) if (include.test(t)) list.add(t);
            return list;
        };
    }

    private static String id(net.minecraft.util.Identifier id) {
        return id == null ? "" : id.toString();
    }

    public static Choices<Block> blocks(Predicate<Block> filter, boolean hideWallBanners) {
        return new Choices<>("Blocks", registry(Registries.BLOCK, b -> {
            if (hideWallBanners && Registries.BLOCK.getId(b).getPath().endsWith("_wall_banner")) return false;
            return filter == null ? b != Blocks.AIR : filter.test(b);
        }), Names::get)
            .search(b -> id(Registries.BLOCK.getId(b)))
            .icon(b -> b.asItem().getDefaultStack());
    }

    public static Choices<Item> items(Predicate<Item> filter) {
        return new Choices<>("Items", registry(Registries.ITEM, i -> i != Items.AIR && (filter == null || filter.test(i))), Names::get)
            .search(i -> id(Registries.ITEM.getId(i)))
            .icon(Item::getDefaultStack);
    }

    public static Choices<EntityType<?>> entities(Predicate<EntityType<?>> filter) {
        return new Choices<EntityType<?>>("Entities", registry(Registries.ENTITY_TYPE, e -> filter == null || filter.test(e)), Names::get)
            .detail(e -> StringUtils.capitalize(e.getSpawnGroup().getName().replace('_', ' ')))
            .search(e -> id(Registries.ENTITY_TYPE.getId(e)));
    }

    public static Choices<RegistryKey<Enchantment>> enchantments() {
        return new Choices<RegistryKey<Enchantment>>("Enchantments", () -> {
            Set<RegistryKey<Enchantment>> keys = new LinkedHashSet<>();
            ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
            RegistryWrapper.WrapperLookup lookup = handler != null ? handler.getRegistryManager() : BuiltinRegistries.createWrapperLookup();
            lookup.getOptional(RegistryKeys.ENCHANTMENT).ifPresent(r -> r.streamKeys().forEach(keys::add));
            return keys;
        }, Names::get).search(k -> k.getValue().toString());
    }

    public static Choices<StatusEffect> effects() {
        return new Choices<>("Effects", registry(Registries.STATUS_EFFECT, e -> true), Names::get)
            .search(e -> id(Registries.STATUS_EFFECT.getId(e)))
            .icon(Choices::effectIcon);
    }

    /** A potion bottle in the effect's color. */
    public static ItemStack effectIcon(StatusEffect effect) {
        ItemStack potion = Items.POTION.getDefaultStack();
        PotionContentsComponent contents = potion.get(DataComponentTypes.POTION_CONTENTS);
        potion.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(
            contents.potion(), Optional.of(effect.getColor()), contents.customEffects(), Optional.empty()));
        return potion;
    }

    public static Choices<net.minecraft.particle.ParticleType<?>> particles() {
        return new Choices<net.minecraft.particle.ParticleType<?>>("Particles", registry(Registries.PARTICLE_TYPE, p -> p instanceof ParticleEffect), Names::get)
            .search(p -> id(Registries.PARTICLE_TYPE.getId(p)));
    }

    public static Choices<net.minecraft.sound.SoundEvent> sounds() {
        return new Choices<>("Sounds", registry(Registries.SOUND_EVENT, s -> true), s -> s.id().getPath());
    }

    public static Choices<Module> modules() {
        return new Choices<Module>("Modules", () -> new ArrayList<>(Modules.get().getAll()), m -> m.title)
            .detail(m -> m.category.name)
            .search(m -> String.join(" ", m.aliases));
    }

    public static Choices<Class<? extends net.minecraft.network.packet.Packet<?>>> packets(Predicate<Class<? extends net.minecraft.network.packet.Packet<?>>> filter) {
        return new Choices<Class<? extends net.minecraft.network.packet.Packet<?>>>("Packets",
            registry(PacketUtils.PACKETS, p -> filter == null || filter.test(p)), PacketUtils::getName)
            .detail(p -> PacketUtils.getC2SPackets().contains(p) ? "Sent" : "Received");
    }

    public static Choices<net.minecraft.screen.ScreenHandlerType<?>> screenHandlers() {
        return new Choices<net.minecraft.screen.ScreenHandlerType<?>>("Screens", registry(Registries.SCREEN_HANDLER, s -> true),
            s -> id(Registries.SCREEN_HANDLER.getId(s)));
    }

    public static Choices<net.minecraft.block.entity.BlockEntityType<?>> storageBlocks() {
        return new Choices<net.minecraft.block.entity.BlockEntityType<?>>("Storage blocks",
            registry(StorageBlockListSetting.REGISTRY, s -> true), s -> StorageBlockListSetting.info(s).name())
            .icon(s -> StorageBlockListSetting.info(s).item().getDefaultStack());
    }

    public static Choices<MyPotion> potions() {
        return new Choices<MyPotion>("Potions", () -> Arrays.asList(MyPotion.values()), p -> splitCamel(p.name()))
            .icon(p -> p.potion);
    }

    /** "SwiftnessLong" → "Swiftness Long". */
    private static String splitCamel(String s) {
        return String.join(" ", StringUtils.splitByCharacterTypeCamelCase(s));
    }
}
