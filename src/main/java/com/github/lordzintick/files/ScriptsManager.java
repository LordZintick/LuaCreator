package com.github.lordzintick.files;

import com.github.lordzintick.util.FileUtil;
import com.google.common.base.Throwables;
import com.google.common.collect.ImmutableList;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;

import javax.swing.*;
import java.io.File;
import java.util.ArrayList;
import java.util.EventListener;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ScriptsManager {
    private final ArrayList<LuaScript> cachedScripts = new ArrayList<>();
    private final MCreator mcreator;
    private final Workspace workspace;

    private LuaScript runningScript;
    private Thread scriptThread;

    private List<ScriptStopListener> stopListeners = new CopyOnWriteArrayList<>();

    public ScriptsManager(MCreator mcreator) {
        this.mcreator = mcreator;
        this.workspace = mcreator.getWorkspace();
    }

    public void addScriptStopListener(ScriptStopListener listener, ScriptStopEvent.Phase phase) {
        stopListeners.add(e -> {
            if (e.phase != phase) return;
            listener.onStopScript(e);
        });
    }

    public void reloadScripts() {
        File scriptsFolder = FileUtil.getScriptsFolder(workspace);
        if (!scriptsFolder.isDirectory()) return;
        stopRunningScript();

        cachedScripts.clear();

        for (File scriptFile : scriptsFolder.listFiles()) {
            String name = scriptFile.getName();
            if (name.endsWith(".lua")) {
                LuaScript script = new LuaScript(scriptFile);
                script.reloadScript(mcreator);

                cachedScripts.add(script);
            }
        }
    }

    public List<LuaScript> getCachedScripts() {
        return ImmutableList.copyOf(cachedScripts);
    }

    private void showScriptError(LuaScript script, Throwable error) {
        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(mcreator, "\"" + script.name() + "\" has encountered a problem! Details:\n\n" + Throwables.getStackTraceAsString(error), "Script Error", JOptionPane.ERROR_MESSAGE));
    }

    public void stopRunningScript() {
        if (!isRunningScript()) return;

        stopListeners.forEach(e ->
                e.onStopScript(new ScriptStopEvent(runningScript, ScriptStopEvent.Phase.PRE)));

        scriptThread.interrupt();
        scriptThread = null;

        stopListeners.forEach(e ->
                e.onStopScript(new ScriptStopEvent(runningScript, ScriptStopEvent.Phase.MID)));

        try {
            runningScript.stop();

            stopListeners.forEach(e ->
                    e.onStopScript(new ScriptStopEvent(runningScript, ScriptStopEvent.Phase.POST)));
        } catch (Exception e) {
            showScriptError(runningScript, e);
        }
        runningScript = null;
    }

    public void runScript(LuaScript script, MCreator mcreator) {
        if (!cachedScripts.contains(script)) return;
        if (runningScript == script) return;
        if (script == null) return;
        if (runningScript != null) stopRunningScript();

        scriptThread = new Thread(() -> {
            try {
                script.invoke("start");

                while (!scriptThread.isInterrupted()) {
                    script.invoke("loop");
                }
            } catch (Exception e) {
                showScriptError(script, e);
                stopRunningScript();
            }
        });
        scriptThread.start();
        runningScript = script;
    }

    public LuaScript getRunningScript() {return runningScript;}
    public boolean isRunningScript() {return runningScript != null && scriptThread != null;}

    public record ScriptStopEvent(LuaScript script, Phase phase) {
        public enum Phase {
            PRE, MID, POST
        }
    }
    @FunctionalInterface
    public interface ScriptStopListener extends EventListener {
        void onStopScript(ScriptStopEvent e);
    }
}
