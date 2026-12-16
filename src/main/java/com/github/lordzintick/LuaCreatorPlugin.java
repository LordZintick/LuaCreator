package com.github.lordzintick;

import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorClosedEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;
import net.mcreator.ui.workspace.WorkspacePanel;
import net.mcreator.workspace.Workspace;

import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

public class LuaCreatorPlugin extends JavaPlugin {
    public LuaCreatorPlugin(Plugin plugin) {
        super(plugin);

        AtomicReference<LuaScriptsWorkspacePanel> scriptsWorkspacePanel = new AtomicReference<>();

        addListener(MCreatorLoadedEvent.class, event -> {
            AbstractMainWorkspacePanel workspacePanel = event.getMCreator().getWorkspacePanel();

            scriptsWorkspacePanel.set(new LuaScriptsWorkspacePanel(workspacePanel));
            workspacePanel.addVerticalTab("Scripts", scriptsWorkspacePanel.get());
        });

        addListener(MCreatorClosedEvent.class, _ -> {
            if (scriptsWorkspacePanel.get() == null) return;
            scriptsWorkspacePanel.get().close();
        });
    }
}
