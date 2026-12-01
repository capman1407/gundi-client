package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;

/**
 * A small modal "are you sure?" box with a title, a message, Cancel and a confirm button. Esc or clicking outside
 * cancels; Enter confirms.
 */
public class ConfirmDialog extends Layer {
    private static final double WIDTH = 280, PAD = 14, BUTTON_GAP = 6, MESSAGE_GAP = 6;

    private final String title, message;
    private final Panel panel = add(new Panel());
    private final Button cancel, confirm;
    private final Runnable onConfirm;

    public ConfirmDialog(String title, String message, String confirmText, Runnable onConfirm) {
        this.title = title;
        this.message = message;
        this.onConfirm = onConfirm;
        this.modal = true;
        this.closeOnOutsideClick = true;

        cancel = panel.add(new Button("Cancel", this::close));
        confirm = panel.add(new Button(confirmText, this::confirm));
        confirm.primary = true;
    }

    private void confirm() {
        if (isClosing()) return;
        close();
        onConfirm.run();
    }

    @Override
    public void layout() {
        Theme t = theme();
        UiRenderer r = UiRenderer.INSTANCE;
        UiScreen screen = screen();
        double sw = screen != null ? screen.uiWidth() : WIDTH, sh = screen != null ? screen.uiHeight() : 200;

        double titleH = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
        double msgH = r.lineHeight(t.bodySize, UiFontWeight.REGULAR);
        double h = PAD + titleH + MESSAGE_GAP + msgH + PAD + t.rowHeight + PAD;
        double w = Math.max(WIDTH, r.textWidth(message, t.bodySize, UiFontWeight.REGULAR) + PAD * 2);

        panel.bounds((sw - w) / 2, (sh - h) / 2, w, h);

        double bw = Math.max(cancel.preferredWidth(), confirm.preferredWidth());
        double by = panel.y + h - PAD - t.rowHeight;
        confirm.bounds(panel.x + w - PAD - bw, by, bw, t.rowHeight);
        cancel.bounds(confirm.x - BUTTON_GAP - bw, by, bw, t.rowHeight);

        if (screen != null && screen.focused() == null && !isClosing()) confirm.requestFocus();

        super.layout();
    }

    @Override
    protected void draw(UiRenderer r) {
        // The panel draws as a child; the text goes over it in drawOver.
    }

    @Override
    protected void drawOver(UiRenderer r) {
        Theme t = theme();
        double titleH = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
        r.text(title, panel.x + PAD, panel.y + PAD, t.titleSize, UiFontWeight.SEMIBOLD, t.text);
        r.text(message, panel.x + PAD, panel.y + PAD + titleH + MESSAGE_GAP, t.bodySize, UiFontWeight.REGULAR, t.textDim);
    }

    /** Enter confirms through the focused confirm button; moving focus away is cleaned up on close. */
    @Override
    public void close() {
        UiScreen screen = screen();
        super.close();
        if (screen != null && (screen.focused() == confirm || screen.focused() == cancel)) screen.focus(null);
    }
}
