package com.gundi.client.ui.theme;

import com.gundi.client.utils.render.color.Color;

/**
 * Every color, size and timing GUI v2 uses ("design tokens"). Components read from here; nothing is hard-coded.
 * The defaults are the "Gundi Glass" theme. Fields are saved to JSON by name, so renaming one resets it to default.
 *
 * <p>Sizes are in UI units, times in seconds.
 */
public final class Theme {
    // Colors
    public Color accent = new Color(123, 77, 216);
    public Color accent2 = new Color(176, 108, 255);
    public Color panel = new Color(20, 20, 28, 178);
    public Color panelHeader = new Color(27, 27, 38, 204);
    public Color surface = new Color(46, 46, 60, 230);
    public Color rowHover = new Color(255, 255, 255, 15);
    public Color rowEnabled = new Color(123, 77, 216, 46);
    public Color selection = selectionFor(rowEnabled);
    public Color border = new Color(255, 255, 255, 20);
    public Color borderFocused = new Color(123, 77, 216, 128);
    public Color sheenTop = new Color(255, 255, 255, 15);
    public Color text = new Color(255, 255, 255);
    public Color textDim = new Color(160, 160, 180);
    public Color textFaint = new Color(106, 106, 128);
    public Color shadow = new Color(0, 0, 0, 115);
    public Color screenDim = new Color(0, 0, 0, 89);
    public Color danger = new Color(229, 72, 77);

    // Shape and spacing
    public double windowRadius = 10;
    public double rowRadius = 6;
    public double controlRadius = 5;
    public double padding = 8;
    public double rowHeight = 22;
    public double rowHeightWithDescription = 32;
    public double windowWidth = 140;
    public double windowWidthWithDescription = 170;
    public double shadowBlur = 18;
    public double shadowOffsetY = 6;
    public double borderWidth = 1;
    public double focusRingWidth = 1.5;

    // Type
    public double titleSize = 13;
    public double moduleSize = 11;
    public double descriptionSize = 9;
    public double badgeSize = 9;
    public double bodySize = 10;

    // Effects
    public int blurStrength = 8;
    public boolean performanceMode = false;
    /** 0 none, 1 animated gradient, 2 particles. */
    public int backgroundEffect = 1;
    public int particleCount = 70;
    public double particleSpeed = 1;
    public boolean vignette = true;
    public boolean cursorGlow = true;

    // ClickGUI
    /** Screen pixels per UI unit for the client GUI, independent of Minecraft's own GUI scale. */
    public double guiScale = 2;
    public boolean showDescriptions = false;
    public boolean showKeybinds = true;
    public boolean categoryIcons = true;
    public boolean windowSnapping = true;
    /** Module lists: false scrolls long lists, true splits them into columns so every module shows at once. */
    public boolean fitAllModules = false;
    public double snapGrid = 8;
    public double snapDistance = 6;
    public double headerHeight = 24;
    public double topBarHeight = 26;
    public double rippleTime = 0.4;
    public double glowPulseTime = 0.3;
    public double rowStagger = 0.015;
    public double windowSlide = 10;

    // Animation
    /** 0 is off (instant), otherwise 0.5 to 2. */
    public double animationSpeed = 1;
    public double hoverTime = 0.12;
    public double openTime = 0.25;
    public double closeTime = 0.18;
    public double fadeTime = 0.15;
    public double tooltipDelay = 0.45;
    public double tooltipTime = 0.12;
    public double layerTime = 0.16;
    public double staggerGap = 0.035;
    public double hoverNudge = 2;

    // Search, toasts and configs
    public double searchWidth = 440;
    public double searchResultHeight = 28;
    public int searchVisibleResults = 8;
    /** How far down the screen the search bar sits, as a fraction of the screen height. */
    public double searchTop = 0.2;
    public int searchHistorySize = 6;
    public double toastTime = 2;
    public double toastFadeTime = 0.25;
    public double toastHeight = 24;
    public double toastBottom = 20;
    public double flashTime = 0.9;
    public double pageTime = 0.2;
    public double pageSlide = 8;
    public double configsWidth = 420;

    // Sounds
    public boolean sounds = true;
    /** 0 to 1, on top of Minecraft's master volume. */
    public double soundVolume = 0.6;

    // Scrolling
    public double scrollStep = 28;
    public double scrollbarWidth = 3;
    public double scrollbarHideDelay = 0.8;
    public double scrollFadeSize = 12;

    /** Blur strength to use this frame: 0 when blur is off or performance mode is on. */
    public int effectiveBlur() {
        return performanceMode ? 0 : blurStrength;
    }

    public int effectiveBackground() {
        return performanceMode && backgroundEffect == 2 ? 1 : backgroundEffect;
    }

    /**
     * The selection color that goes with an enabled-row color: the same color, twice as strong. Used by the presets,
     * and for saved themes from before the selection color existed.
     */
    public static Color selectionFor(Color rowEnabled) {
        return new Color(rowEnabled.r, rowEnabled.g, rowEnabled.b, Math.min(255, rowEnabled.a * 2));
    }
}
