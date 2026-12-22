package com.github.lordzintick;

import net.mcreator.preferences.PreferencesSection;
import net.mcreator.preferences.entries.BooleanEntry;

public class LuaCreatorPreferences extends PreferencesSection {
    public final BooleanEntry showReloadStats;

    public LuaCreatorPreferences(String preferencesIdentifier) {
        super(preferencesIdentifier);

        showReloadStats = addEntry(new BooleanEntry("showReloadStats", false));
    }

    @Override
    public String getSectionKey() {
        return "luacreator";
    }
}
