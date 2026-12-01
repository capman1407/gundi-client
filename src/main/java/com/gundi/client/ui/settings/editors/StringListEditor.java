package com.gundi.client.ui.settings.editors;

import com.gundi.client.settings.StringListSetting;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.DeleteButton;

import java.util.ArrayList;
import java.util.List;

/** A string list edited in place: a text field per entry with a delete button, and "+ Add" at the bottom. */
public class StringListEditor extends Component {
    private static final double ROW_GAP = 3, DELETE = 15;

    private final StringListSetting setting;
    private final List<TextField> fields = new ArrayList<>();
    private final List<DeleteButton> deletes = new ArrayList<>();
    private final ButtonRow add;

    public StringListEditor(StringListSetting setting) {
        this.setting = setting;
        this.add = add(new ButtonRow().button(() -> "+ Add", () -> {
            setting.get().add("");
            setting.onChanged();
            rebuild();
            if (!fields.isEmpty()) fields.get(fields.size() - 1).requestFocus();
        }, null));
        rebuild();
    }

    private void rebuild() {
        for (TextField f : fields) remove(f);
        for (DeleteButton d : deletes) remove(d);
        fields.clear();
        deletes.clear();

        List<String> list = setting.get();
        for (int i = 0; i < list.size(); i++) {
            int index = i;
            TextField field = add(new TextField(list.get(i)));
            field.placeholder = "Empty";
            if (setting.filter != null) field.filter = setting.filter::filter;
            field.onChange = text -> {
                if (index < setting.get().size()) {
                    setting.get().set(index, text);
                    setting.onChanged();
                }
            };
            fields.add(field);

            deletes.add(add(new DeleteButton(DELETE, () -> {
                if (index < setting.get().size()) {
                    setting.get().remove(index);
                    setting.onChanged();
                }
                rebuild();
            })));
        }
        height = preferredHeight();
    }

    private double preferredHeight() {
        return fields.size() * (TextField.HEIGHT + ROW_GAP) + add.height;
    }

    @Override
    public void layout() {
        // The list can change elsewhere (reset, a command): follow it.
        List<String> list = setting.get();
        if (list.size() != fields.size()) rebuild();

        double cy = y;
        for (int i = 0; i < fields.size(); i++) {
            TextField field = fields.get(i);
            if (!field.isFocused() && !field.getText().equals(list.get(i))) field.setText(list.get(i));

            DeleteButton delete = deletes.get(i);
            double dw = delete.preferredWidth();
            delete.bounds(x + width - dw, cy + (TextField.HEIGHT - DELETE) / 2, dw, DELETE);
            field.bounds(x, cy, width - dw - 4, TextField.HEIGHT);
            cy += TextField.HEIGHT + ROW_GAP;
        }
        add.bounds(x, cy, width, add.height);
        height = preferredHeight();
        super.layout();
    }
}
