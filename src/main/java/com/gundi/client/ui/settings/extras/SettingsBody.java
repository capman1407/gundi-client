package com.gundi.client.ui.settings.extras;

import com.gundi.client.settings.SettingGroup;
import com.gundi.client.settings.Settings;
import com.gundi.client.ui.settings.SettingGroupSection;

/** All groups of a {@link Settings} (a waypoint's, a marker's), expanded, for a second page. */
public class SettingsBody extends Column {
    public SettingsBody(Settings settings) {
        spacing = 0;
        for (SettingGroup group : settings) {
            group.sectionExpanded = true;
            add(new SettingGroupSection(group));
        }
    }
}
