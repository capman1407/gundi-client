package com.gundi.client.ui.settings.editors;

import com.gundi.client.settings.ColorListSetting;
import com.gundi.client.ui.components.ColorPicker;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.DeleteButton;
import com.gundi.client.utils.render.color.SettingColor;

import java.util.ArrayList;
import java.util.List;

/** A color list edited in place: "Color N" with a swatch (the usual picker) and a delete button, then "+ Add". */
public class ColorListEditor extends Component {
    private static final double ROW_H = 18, ROW_GAP = 3, DELETE = 15;

    private final ColorListSetting setting;
    private final List<ColorPicker> pickers = new ArrayList<>();
    private final List<DeleteButton> deletes = new ArrayList<>();
    private final ButtonRow add;

    public ColorListEditor(ColorListSetting setting) {
        this.setting = setting;
        this.add = add(new ButtonRow().button(() -> "+ Add", () -> {
            setting.get().add(new SettingColor());
            setting.onChanged();
        }, null));
        rebuild();
    }

    private void rebuild() {
        for (ColorPicker p : pickers) remove(p);
        for (DeleteButton d : deletes) remove(d);
        pickers.clear();
        deletes.clear();

        List<SettingColor> list = setting.get();
        for (int i = 0; i < list.size(); i++) {
            int index = i;
            pickers.add(add(new ColorPicker(() -> index < setting.get().size() ? setting.get().get(index) : new SettingColor(), color -> {
                if (index < setting.get().size()) {
                    setting.get().get(index).set(color);
                    setting.onChanged();
                }
            }, true)));
            deletes.add(add(new DeleteButton(DELETE, () -> {
                if (index < setting.get().size()) {
                    setting.get().remove(index);
                    setting.onChanged();
                }
            })));
        }
        height = preferredHeight();
    }

    private double preferredHeight() {
        return pickers.size() * (ROW_H + ROW_GAP) + add.height;
    }

    @Override
    public void layout() {
        if (setting.get().size() != pickers.size()) rebuild();

        double cy = y;
        for (int i = 0; i < pickers.size(); i++) {
            DeleteButton delete = deletes.get(i);
            double dw = delete.preferredWidth();
            delete.bounds(x + width - dw, cy + (ROW_H - DELETE) / 2, dw, DELETE);
            ColorPicker picker = pickers.get(i);
            picker.bounds(x + width - dw - 6 - picker.width, cy + (ROW_H - picker.height) / 2, picker.width, picker.height);
            cy += ROW_H + ROW_GAP;
        }
        add.bounds(x, cy, width, add.height);
        height = preferredHeight();
        super.layout();
    }

    @Override
    protected void draw(UiRenderer r) {
        var t = theme();
        double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
        for (int i = 0; i < pickers.size(); i++) {
            r.text("Color " + (i + 1), x + 2, y + i * (ROW_H + ROW_GAP) + (ROW_H - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, t.textDim);
        }
    }
}
