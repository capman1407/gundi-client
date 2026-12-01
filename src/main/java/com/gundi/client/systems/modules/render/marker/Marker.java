/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.render.marker;

import com.gundi.client.events.render.Render3DEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.settings.extras.ModuleExtras;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.ListRow;
import com.gundi.client.ui.settings.extras.ItemList;
import com.gundi.client.ui.settings.extras.SettingsBody;
import com.gundi.client.ui.render.UiIcons;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

import java.util.ArrayList;

public class Marker extends Module {
    private final MarkerFactory factory = new MarkerFactory();
    private final ArrayList<BaseMarker> markers = new ArrayList<>();

    public Marker() {
        super(Categories.Render, "marker", "Renders shapes. Useful for large scale projects");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        for (BaseMarker marker : markers) {
            if (marker.isVisible()) marker.tick();
        }
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        for (BaseMarker marker : markers) {
            if (marker.isVisible()) marker.render(event);
        }
    }

    @Override
    public NbtCompound toTag() {
        NbtCompound tag = super.toTag();

        NbtList list = new NbtList();
        for (BaseMarker marker : markers) {
            NbtCompound mTag = new NbtCompound();
            mTag.putString("type", marker.getTypeName());
            mTag.put("marker", marker.toTag());

            list.add(mTag);
        }

        tag.put("markers", list);
        return tag;
    }

    @Override
    public Module fromTag(NbtCompound tag) {
        super.fromTag(tag);

        markers.clear();
        NbtList list = tag.getListOrEmpty("markers");

        for (NbtElement tagII : list) {
            NbtCompound tagI = (NbtCompound) tagII;

            String type = tagI.getString("type", "");
            BaseMarker marker = factory.createMarker(type);

            if (marker != null) {
                NbtCompound markerTag = (NbtCompound) tagI.get("marker");
                if (markerTag != null) marker.fromTag(markerTag);

                markers.add(marker);
            }
        }

        return this;
    }

    @Override
    public ModuleExtras extras() {
        return new ModuleExtras("Markers").content(ctx -> {
            ButtonRow add = new ButtonRow();
            for (String type : factory.getNames()) {
                add.button(() -> "Add " + type, () -> markers.add(factory.createMarker(type)), "Add a " + type + " marker in this dimension");
            }

            return new Column(
                new ItemList<>(() -> markers, marker -> new ListRow(() -> marker.name.get())
                    .subtitle(() -> marker.getDimension().toString())
                    .tooltip(marker.description.get().isEmpty() ? null : marker.description.get())
                    .toggle(UiIcons::eye, marker::isActive, marker::toggle, "Shown: click to hide", "Hidden: click to show")
                    .action(UiIcons::pencil, "Edit", () -> ctx.openPage(marker.name.get(), () -> new SettingsBody(marker.settings)))
                    .delete(() -> {
                        markers.remove(marker);
                        marker.settings.unregisterColorSettings();
                    }), "No markers yet."),
                add
            );
        });
    }

}
