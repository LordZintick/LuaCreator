package com.github.lordzintick.lua;

import com.github.lordzintick.LuaCreatorPlugin;
import com.github.lordzintick.editor.LuaScriptsWorkspacePanel;
import com.github.lordzintick.util.DialogUtil;
import com.github.lordzintick.util.FileUtil;
import com.google.common.base.Supplier;
import com.google.common.base.Throwables;
import com.google.common.collect.ImmutableList;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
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
        SwingUtilities.invokeLater(() -> {
            JTextArea msgLabel = new JTextArea(35, 120);
            msgLabel.setText("\"" + script.name() + "\" has encountered a problem! Details:\n\n" + Throwables.getStackTraceAsString(error));
            msgLabel.setEditable(false);
            msgLabel.setLineWrap(true);
            msgLabel.setWrapStyleWord(true);
            msgLabel.setCaretPosition(0);

            JScrollPane msgPane = new JScrollPane(msgLabel);

            JOptionPane.showMessageDialog(mcreator, msgPane, "Script Error", JOptionPane.ERROR_MESSAGE);
        });
    }

    public void createNewScript(String name, String template) {
        File scriptFile = new File(FileUtil.getScriptsFolder(mcreator.getWorkspace()), name + ".lua");
        try {
            if (!scriptFile.createNewFile()) {
                throw new IOException("Could not create new file!");
            }
        } catch (IOException ex) {
            throw new RuntimeException("An error occurred when creating new script: ", ex);
        }

        try (FileWriter writer = new FileWriter(scriptFile)) {
            writer.write(template);
            LuaCreatorPlugin.getWorkspacePanel().reloadElements();
        } catch (IOException ex) {
            throw new RuntimeException("An error occurred when creating new script: ", ex);
        }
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

    public void reloadScripts(boolean showDetails, boolean showStatus) {
        File scriptsFolder = FileUtil.getScriptsFolder(workspace);
        if (!scriptsFolder.isDirectory()) return;
        LuaScriptsWorkspacePanel.setStatus("Reloading scripts...");
        long startTime = System.currentTimeMillis();

        cachedScripts.clear();

        int count = 0;
        for (File scriptFile : scriptsFolder.listFiles()) {
            String name = scriptFile.getName();
            if (name.endsWith(".lua")) {
                LuaScript script = new LuaScript(scriptFile);
                script.reloadScript(mcreator, this);

                cachedScripts.add(script);
                count++;
            }
        }

        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        String msg = "Lua Scripts reloaded in " + duration + "ms. \n" + count + " scripts loaded.";

        if (showStatus) LuaScriptsWorkspacePanel.setStatus(msg);
        if (showDetails)
            JOptionPane.showMessageDialog(mcreator, msg, "Reload Complete", JOptionPane.INFORMATION_MESSAGE);

        LOG.info(msg);
    }

    public List<LuaScript> getCachedScripts() {
        return ImmutableList.copyOf(cachedScripts);
    }

    public void runScript(LuaScript script, boolean showDetails) {
        if (!cachedScripts.contains(script)) return;
        if (script == null) return;
        LOG.info("Running script \"{}\"...", script.name());
        LuaScriptsWorkspacePanel.setStatus("Running \"" + script.name() + "\"...");
        long startTime = System.currentTimeMillis();

        script.reloadScript(mcreator, this);

        mcreator.getHistoryManager().importantCheckpoint("luacreator.before_script_run", script.name());

        ScriptStartEvent ev = new ScriptStartEvent(script);
        startListeners.forEach(l -> l.onStartScript(ev));

        try {
            script.invoke("run");
        } catch (Exception e) {
            showScriptError(mcreator, script, e);
            LuaScriptsWorkspacePanel.setStatus("");
        }

        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        String msg = "Execution of \"" + script.name() + "\" finished in " + duration + "ms.";

        if (showDetails)
            JOptionPane.showMessageDialog(mcreator, msg, "Script Execution Complete", JOptionPane.INFORMATION_MESSAGE);

        LuaScriptsWorkspacePanel.setStatus(msg);
        LOG.info(msg);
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
