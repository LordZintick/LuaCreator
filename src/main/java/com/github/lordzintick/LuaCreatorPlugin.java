package com.github.lordzintick;

import com.github.lordzintick.editor.LuaScriptsWorkspacePanel;
import com.github.lordzintick.util.FileUtil;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorClosedEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;

import javax.swing.*;
import java.util.concurrent.atomic.AtomicReference;

public class LuaCreatorPlugin extends JavaPlugin {
    private static AtomicReference<LuaScriptsWorkspacePanel> scriptsWorkspacePanel = new AtomicReference<>();

    public LuaCreatorPlugin(Plugin plugin) {
        super(plugin);

        addListener(MCreatorLoadedEvent.class, event -> {
            scriptsWorkspacePanel.set(new LuaScriptsWorkspacePanel(event.getMCreator()));

            event.getMCreator().getWorkspacePanel().addVerticalTab("Scripts", scriptsWorkspacePanel.get());
        });
    }

    public static LuaScriptsWorkspacePanel getWorkspacePanel() {return scriptsWorkspacePanel.get();}
}
