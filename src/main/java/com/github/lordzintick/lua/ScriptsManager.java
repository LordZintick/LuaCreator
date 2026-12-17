package com.github.lordzintick.lua;

import com.github.lordzintick.util.FileUtil;
import com.google.common.base.Throwables;
import com.google.common.collect.ImmutableList;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.io.File;
import java.util.ArrayList;
import java.util.EventListener;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

public class ScriptsManager {
    public static final Logger LOG = LogManager.getLogger("Lua Script Manager");

    private final ArrayList<LuaScript> cachedScripts = new ArrayList<>();
    private final MCreator mcreator;
    private final Workspace workspace;

    private List<ScriptStopListener> stopListeners = new CopyOnWriteArrayList<>();
    private List<ScriptStartListener> startListeners = new CopyOnWriteArrayList<>();

    public ScriptsManager(MCreator mcreator) {
        this.mcreator = mcreator;
        this.workspace = mcreator.getWorkspace();
    }

    public static void showScriptError(MCreator mcreator, LuaScript script, Throwable error) {
        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(mcreator, "\"" + script.name() + "\" has encountered a problem! Details:\n\n" + Throwables.getStackTraceAsString(error), "Script Error", JOptionPane.ERROR_MESSAGE));
    }

    public void addScriptStopListener(ScriptStopListener listener, ScriptStopEvent.Phase phase) {
        stopListeners.add(e -> {
            if (e.phase != phase) return;
            listener.onStopScript(e);
        });
    }

    public void addScriptStartListener(ScriptStartListener listener) {
        startListeners.add(listener);
    }

    public Optional<LuaScript> getScript(String name) {
        return cachedScripts.stream()
                .filter(s -> s.name().equals(name))
                .findFirst();
    }

    public void reloadScripts() {
        File scriptsFolder = FileUtil.getScriptsFolder(workspace);
        if (!scriptsFolder.isDirectory()) return;

        cachedScripts.clear();

        for (File scriptFile : scriptsFolder.listFiles()) {
            String name = scriptFile.getName();
            if (name.endsWith(".lua")) {
                LuaScript script = new LuaScript(scriptFile);
                script.reloadScript(mcreator, this);

                cachedScripts.add(script);
            }
        }
    }

    public List<LuaScript> getCachedScripts() {
        return ImmutableList.copyOf(cachedScripts);
    }

    public void runScript(LuaScript script) {
        if (!cachedScripts.contains(script)) {
            LOG.warn("Script is not cached!");
            return;
        }
        if (script == null) {
            LOG.warn("Can't run a null script!");
            return;
        }
        LOG.info("Running script \"{}\"...", script.name());

        // For later
        //mcreator.getHistoryManager()
        //        .checkpoint("Before running lua script " + script.name());

        ScriptStartEvent ev = new ScriptStartEvent(script);
        startListeners.forEach(l -> l.onStartScript(ev));

        try {
            script.invoke("run");
        } catch (Exception e) {
            showScriptError(mcreator, script, e);
        }
    }

    public record ScriptStopEvent(LuaScript script, Phase phase) {
        public enum Phase {
            PRE, MID, POST
        }
    }
    @FunctionalInterface
    public interface ScriptStopListener extends EventListener {
        void onStopScript(ScriptStopEvent e);
    }

    public record ScriptStartEvent(LuaScript script) {}
    @FunctionalInterface
    public interface ScriptStartListener extends EventListener {
        void onStartScript(ScriptStartEvent e);
    }
}
