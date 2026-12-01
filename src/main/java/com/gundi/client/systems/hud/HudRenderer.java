/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud;

import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiBlur;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

import static com.gundi.client.GundiClient.mc;

/**
 * Draws HUD elements with GUI v2's {@link UiRenderer}, in its own pass after vanilla's GUI (see GameRendererMixin).
 *
 * <p>Elements draw in HUD units with their top-left at (0, 0): the pass translates to the element's position first.
 * One HUD unit is {@link #scale} framebuffer pixels (Minecraft's GUI scale times the HUD's own scale setting). Element
 * boxes ({@link HudBox}) stay in framebuffer pixels, so an element reports its size with {@link #setSize}.
 */
public class HudRenderer {
    public static final HudRenderer INSTANCE = new HudRenderer();

    public final UiRenderer r = UiRenderer.INSTANCE;
    private final Paint paint = new Paint();

    /** Framebuffer pixels per HUD unit, for this frame. */
    public double scale = 2;
    /** Seconds since the last frame. */
    public double delta;
    /** Whether glass (blur) can be drawn this frame. */
    public boolean glass;

    private HudRenderer() {}

    private HudElement current;

    // Items and player heads are drawn with vanilla's GUI renderer after the HUD pass, on top of the cards.
    private final List<Icon> icons = new ArrayList<>();
    private int iconCount;

    public void begin() {
        Hud hud = Hud.get();
        // Minecraft's GUI scale, so the HUD stays in proportion with the hotbar and chat.
        scale = Math.max(1, mc.getWindow().getScaleFactor()) * hud.getScale();
        delta = Utils.frameTime;

        int blur = hud.cardStyle() == Hud.CardStyle.Glass ? ThemeManager.get().effectiveBlur() : 0;
        glass = blur > 0;

        Utils.unscaledProjection();
        r.begin(scale, blur);
    }

    public void end() {
        r.end();
        Utils.scaledProjection();

        // A screen drawn after the HUD (the GUI) must blur a frame that includes the HUD, at its own strength.
        UiBlur.INSTANCE.invalidate();
    }

    /** Called by the pass before an element draws: (0, 0) becomes the element's top-left corner. */
    void beginElement(HudElement element) {
        current = element;
        r.pushTransform();
        r.translate(element.x / scale, element.y / scale);
    }

    void endElement() {
        r.popTransform();
        // Elements can overlap, so each one fully covers the ones drawn before it.
        r.flush();
    }

    /** Sets an element's box from a size in HUD units. */
    public void setSize(HudElement element, double width, double height) {
        element.setSize(Math.ceil(width * scale), Math.ceil(height * scale));
    }

    // Shortcuts

    public void rect(double x, double y, double w, double h, double radius, Color color) {
        r.rect(x, y, w, h, radius, color);
    }

    public Paint paint() {
        return paint;
    }

    public double text(String text, double x, double y, double size, UiFontWeight weight, Color color) {
        return r.text(text, x, y, size, weight, color);
    }

    public double textGradient(String text, double x, double y, double size, UiFontWeight weight, Color from, Color to) {
        return r.textGradient(text, x, y, size, weight, from, to);
    }

    public double textWidth(String text, double size, UiFontWeight weight) {
        return r.textWidth(text, size, weight);
    }

    public double lineHeight(double size, UiFontWeight weight) {
        return r.lineHeight(size, weight);
    }

    // Items and heads

    /**
     * Queues an item icon at (x, y) in the current element's HUD units, {@code size} HUD units square. It's drawn
     * after the HUD pass by vanilla's item renderer, so it ends up on top of every card. {@code alpha} below 0.5 skips it.
     */
    public void item(ItemStack stack, double x, double y, double size, boolean overlay) {
        if (stack == null || stack.isEmpty() || current == null || r.alpha() < 0.5) return;
        Icon icon = nextIcon();
        icon.stack = stack;
        icon.skin = null;
        icon.overlay = overlay;
        place(icon, x, y, size);
    }

    /** Queues a player's face, like {@link #item}. */
    public void head(SkinTextures skin, double x, double y, double size) {
        if (skin == null || current == null || r.alpha() < 0.05) return;
        Icon icon = nextIcon();
        icon.stack = null;
        icon.skin = skin;
        icon.alpha = r.alpha();
        place(icon, x, y, size);
    }

    public boolean hasIcons() {
        return iconCount > 0;
    }

    /** Draws and clears the queued icons. Called by GameRendererMixin right after the HUD pass. */
    public void drawIcons(DrawContext context) {
        double guiScale = mc.getWindow().getScaleFactor();
        Matrix3x2fStack matrices = context.getMatrices();

        for (int i = 0; i < iconCount; i++) {
            Icon icon = icons.get(i);
            double px = icon.x / guiScale, py = icon.y / guiScale, s = icon.size / guiScale;

            matrices.pushMatrix();
            matrices.translate((float) px, (float) py);

            if (icon.stack != null) {
                matrices.scale((float) (s / 16));
                context.drawItem(icon.stack, 0, 0);
                if (icon.overlay) context.drawStackOverlay(mc.textRenderer, icon.stack, 0, 0);
            } else {
                matrices.scale((float) (s / 8));
                int a = (int) Math.round(Math.max(0, Math.min(1, icon.alpha)) * 255);
                PlayerSkinDrawer.draw(context, icon.skin, 0, 0, 8, (a << 24) | 0xFFFFFF);
            }

            matrices.popMatrix();
            icon.stack = null;
            icon.skin = null;
        }

        iconCount = 0;
    }

    private Icon nextIcon() {
        if (iconCount == icons.size()) icons.add(new Icon());
        return icons.get(iconCount++);
    }

    private void place(Icon icon, double x, double y, double size) {
        icon.x = current.x + x * scale;
        icon.y = current.y + y * scale;
        icon.size = size * scale;
    }

    private static class Icon {
        ItemStack stack;
        SkinTextures skin;
        boolean overlay;
        double alpha = 1;
        /** Framebuffer pixels. */
        double x, y, size;
    }
}
