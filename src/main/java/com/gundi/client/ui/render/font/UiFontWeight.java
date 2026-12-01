package com.gundi.client.ui.render.font;

/** The bundled Inter weights. Each points at a TTF in assets/gundi-client/fonts/inter/. */
public enum UiFontWeight {
    REGULAR("Inter-Regular"),
    MEDIUM("Inter-Medium"),
    SEMIBOLD("Inter-SemiBold");

    final String file;

    UiFontWeight(String file) {
        this.file = file;
    }
}
