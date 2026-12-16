package com.github.lordzintick;

import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;
import net.mcreator.ui.workspace.WorkspacePanel;

public class LuaCreatorPlugin extends JavaPlugin {
    public LuaCreatorPlugin(Plugin plugin) {
        super(plugin);

        addListener(MCreatorLoadedEvent.class, event -> {
            AbstractMainWorkspacePanel workspacePanel = event.getMCreator().getWorkspacePanel();
            workspacePanel.add(new LuaScriptsWorkspacePanel(workspacePanel));
        });
    }
}
