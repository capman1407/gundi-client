/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.render.blockesp;

import com.gundi.client.renderer.ShapeMode;
import com.gundi.client.settings.*;
import com.gundi.client.utils.misc.IChangeable;
import com.gundi.client.utils.render.color.SettingColor;
import net.minecraft.block.Block;
import net.minecraft.nbt.NbtCompound;

public class ESPBlockData implements IGeneric<ESPBlockData>, IChangeable, IBlockData<ESPBlockData> {
    public ShapeMode shapeMode;
    public SettingColor lineColor;
    public SettingColor sideColor;

    public boolean tracer;
    public SettingColor tracerColor;

    private boolean changed;

    public ESPBlockData(ShapeMode shapeMode, SettingColor lineColor, SettingColor sideColor, boolean tracer, SettingColor tracerColor) {
        this.shapeMode = shapeMode;
        this.lineColor = lineColor;
        this.sideColor = sideColor;

        this.tracer = tracer;
        this.tracerColor = tracerColor;
    }

    @Override
    public Settings settings(Block block, BlockDataSetting<ESPBlockData> setting) {
        return createSettings(setting, () -> setting.get().put(block, this));
    }

    @Override
    public Settings settings(GenericSetting<ESPBlockData> setting) {
        return createSettings(setting, null);
    }

    /**
     * Settings that edit this data: shape, colors and tracer. A change marks it changed and tells {@code setting};
     * {@code firstChange} (may be null) runs before the first one (it puts a block's new data in the map).
     */
    public Settings createSettings(Setting<?> setting, Runnable firstChange) {
        Runnable onChanged = () -> {
            if (!isChanged() && firstChange != null) firstChange.run();
            setting.onChanged();
            changed();
        };

        Settings settings = new Settings();
        SettingGroup sgGeneral = settings.getDefaultGroup();
        SettingGroup sgTracer = settings.createGroup("Tracer");

        sgGeneral.add(new EnumSetting.Builder<ShapeMode>()
            .name("shape-mode")
            .description("How the shape is rendered.")
            .defaultValue(ShapeMode.Lines)
            .onModuleActivated(s -> s.set(shapeMode))
            .onChanged(mode -> {
                if (shapeMode != mode) {
                    shapeMode = mode;
                    onChanged.run();
                }
            })
            .build()
        );

        sgGeneral.add(colorSetting("line-color", "Color of lines.", new SettingColor(0, 255, 200), lineColor, onChanged));
        sgGeneral.add(colorSetting("side-color", "Color of sides.", new SettingColor(0, 255, 200, 25), sideColor, onChanged));

        sgTracer.add(new BoolSetting.Builder()
            .name("tracer")
            .description("If tracer line is allowed to this block.")
            .defaultValue(true)
            .onModuleActivated(s -> s.set(tracer))
            .onChanged(on -> {
                if (tracer != on) {
                    tracer = on;
                    onChanged.run();
                }
            })
            .build()
        );

        sgTracer.add(colorSetting("tracer-color", "Color of tracer line.", new SettingColor(0, 255, 200, 125), tracerColor, onChanged));

        settings.onActivated();
        return settings;
    }

    private static ColorSetting colorSetting(String name, String description, SettingColor defaultValue, SettingColor target, Runnable onChanged) {
        return new ColorSetting.Builder()
            .name(name)
            .description(description)
            .defaultValue(defaultValue)
            .onModuleActivated(s -> s.get().set(target))
            .onChanged(color -> {
                if (!target.equals(color)) {
                    target.set(color);
                    onChanged.run();
                }
            })
            .build();
    }

    @Override
    public boolean isChanged() {
        return changed;
    }

    public void changed() {
        changed = true;
    }

    public void tickRainbow() {
        lineColor.update();
        sideColor.update();
        tracerColor.update();
    }

    @Override
    public ESPBlockData set(ESPBlockData value) {
        shapeMode = value.shapeMode;
        lineColor.set(value.lineColor);
        sideColor.set(value.sideColor);

        tracer = value.tracer;
        tracerColor.set(value.tracerColor);

        changed = value.changed;

        return this;
    }

    @Override
    public ESPBlockData copy() {
        return new ESPBlockData(shapeMode, new SettingColor(lineColor), new SettingColor(sideColor), tracer, new SettingColor(tracerColor));
    }

    @Override
    public NbtCompound toTag() {
        NbtCompound tag = new NbtCompound();

        tag.putString("shapeMode", shapeMode.name());
        tag.put("lineColor", lineColor.toTag());
        tag.put("sideColor", sideColor.toTag());

        tag.putBoolean("tracer", tracer);
        tag.put("tracerColor", tracerColor.toTag());

        tag.putBoolean("changed", changed);

        return tag;
    }

    @Override
    public ESPBlockData fromTag(NbtCompound tag) {
        shapeMode = ShapeMode.valueOf(tag.getString("shapeMode", ""));
        lineColor.fromTag(tag.getCompoundOrEmpty("lineColor"));
        sideColor.fromTag(tag.getCompoundOrEmpty("sideColor"));

        tracer = tag.getBoolean("tracer", false);
        tracerColor.fromTag(tag.getCompoundOrEmpty("tracerColor"));

        changed = tag.getBoolean("changed", false);

        return this;
    }
}
