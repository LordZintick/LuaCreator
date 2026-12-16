package com.github.lordzintick.files;

import com.github.lordzintick.LuaCreatorPlugin;
import com.github.lordzintick.util.FileUtil;
import com.google.common.collect.ImmutableList;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ScriptsManager {
    private final ArrayList<LuaScript> cachedScripts = new ArrayList<>();
    private final Workspace workspace;

    private LuaScript runningScript;
    private Thread scriptThread;

    public ScriptsManager(Workspace workspace) {
        this.workspace = workspace;
    }

    public void reloadScripts(MCreator mCreator) {
        File scriptsFolder = FileUtil.getScriptsFolder(workspace);
        if (!scriptsFolder.isDirectory()) return;
        stopRunningScript();

        cachedScripts.clear();

        for (File scriptFile : scriptsFolder.listFiles()) {
            String name = scriptFile.getName();
            if (name.endsWith(".lua")) {
                LuaScript script = new LuaScript(scriptFile);
                script.reloadScript(mCreator);

                cachedScripts.add(script);
            }
        }
    }

    public List<LuaScript> getCachedScripts() {
        return ImmutableList.copyOf(cachedScripts);
    }

    public void stopRunningScript() {
        if (!isRunningScript()) return;

        scriptThread.interrupt();
        scriptThread = null;

        runningScript.stop();
        runningScript = null;
    }

    public void runScript(LuaScript script) {
        if (!cachedScripts.contains(script)) return;
        if (runningScript == script) return;
        if (script == null) return;
        if (runningScript != null) stopRunningScript();

        scriptThread = new Thread(() -> {
            script.invoke("start");

            while (!scriptThread.isInterrupted()) {
                script.invoke("loop");
            }
        });
        scriptThread.start();
        runningScript = script;
    }

    public LuaScript getRunningScript() {return runningScript;}
    public boolean isRunningScript() {return runningScript != null && scriptThread != null;}
}
