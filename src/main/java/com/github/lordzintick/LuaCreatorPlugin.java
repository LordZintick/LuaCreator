package com.github.lordzintick;

import com.github.lordzintick.editor.LuaScriptsWorkspacePanel;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorClosedEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;

import java.util.concurrent.atomic.AtomicReference;

public class LuaCreatorPlugin extends JavaPlugin {
    private static AtomicReference<LuaScriptsWorkspacePanel> scriptsWorkspacePanel = new AtomicReference<>();

    public LuaCreatorPlugin(Plugin plugin) {
        super(plugin);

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

    public static LuaScriptsWorkspacePanel getWorkspacePanel() {return scriptsWorkspacePanel.get();}
}
