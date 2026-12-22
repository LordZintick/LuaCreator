package com.github.lordzintick;

import com.github.lordzintick.editor.LuaScriptsWorkspacePanel;
import com.github.lordzintick.editor.MCreatorLuaTokenMaker;
import com.github.lordzintick.util.FileUtil;
import net.mcreator.io.UserFolderManager;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.PluginLoader;
import net.mcreator.plugin.events.workspace.MCreatorClosedEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.preferences.PreferencesManager;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;
import org.fife.ui.rsyntaxtextarea.AbstractTokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.TokenMaker;
import org.fife.ui.rsyntaxtextarea.TokenMakerFactory;

import javax.swing.*;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public class LuaCreatorPlugin extends JavaPlugin {
    private static AtomicReference<LuaScriptsWorkspacePanel> scriptsWorkspacePanel = new AtomicReference<>();
    private static LuaCreatorPreferences prefs;

    public LuaCreatorPlugin(Plugin plugin) {
        super(plugin);

        ensureLuaTemplatesFolderExists();

        prefs = new LuaCreatorPreferences("luacreator");

        AbstractTokenMakerFactory tokenFactory = (AbstractTokenMakerFactory) TokenMakerFactory.getDefaultInstance();
        tokenFactory.putMapping("text/mcreator-lua", MCreatorLuaTokenMaker.class.getName(),
                MCreatorLuaTokenMaker.class.getClassLoader());

        addListener(MCreatorLoadedEvent.class, event -> {
            FileUtil.updateScriptTemplates();
            scriptsWorkspacePanel.set(new LuaScriptsWorkspacePanel(event.getMCreator()));

            event.getMCreator().getWorkspacePanel().addVerticalTab("Scripts", scriptsWorkspacePanel.get());
        });
    }

    public static LuaScriptsWorkspacePanel getWorkspacePanel() {return scriptsWorkspacePanel.get();}
    public static LuaCreatorPreferences getPrefs() {return prefs;}

    private void ensureLuaTemplatesFolderExists() {
        File luaTemplatesDir = UserFolderManager.getFileFromUserFolder("templates/lua_scripts");
        if (!luaTemplatesDir.exists()) {
            luaTemplatesDir.mkdirs();
        }
    }
}
