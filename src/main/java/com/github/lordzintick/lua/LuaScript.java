package com.github.lordzintick.lua;

import com.github.lordzintick.LuaCreatorPlugin;
import com.github.lordzintick.editor.LuaScriptsWorkspacePanel;
import com.github.lordzintick.util.FileUtil;
import com.github.lordzintick.util.LuaUtil;
import net.mcreator.ui.MCreator;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.*;
import org.luaj.vm2.lib.DebugLib;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.JsePlatform;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public class LuaScript {
    private static final Logger SCRIPT_LOG = LogManager.getLogger("Script Output");
    public static final int MAX_INSTRUCTIONS = 100000;

    private final File scriptHandle;
    private Globals scriptGlobals;
    public boolean started = false;
    private boolean isErrored = false;

    public LuaScript(File scriptHandle) {
        this.scriptHandle = scriptHandle;
    }

    public void edit(MCreator mcreator) {
        LuaCreatorPlugin.getWorkspacePanel().openLuaEditorTab(mcreator, this);
    }

    public void rename(String newName) {
        Path path = scriptHandle.toPath();
        try {
            Files.move(path, path.resolveSibling(newName));
        } catch (IOException e) {
            throw new RuntimeException("An error occurred when renaming lua script:", e);
        }
    }

    public void write(String newContents) {
        try (FileWriter writer = new FileWriter(scriptHandle)) {
            writer.write(newContents);
        } catch (IOException e) {
            throw new RuntimeException("An error occurred when writing lua script:", e);
        }
    }

    public String read() {
        try (FileReader reader = new FileReader(scriptHandle)) {
            return reader.readAllAsString();
        } catch (IOException e) {
            throw new RuntimeException("An error occurred when reading lua script:", e);
        }
    }

    public ImageIcon getIcon() {
        BufferedImage icon = isErrored ? FileUtil.getImageResource("/img/error_script.png") : FileUtil.getImageResource("/img/script.png");
        return new ImageIcon(icon);
    }

    public JPanel createDisplay(MCreator mcreator) {
        JPanel panel = new JPanel(new BorderLayout());

        JLabel iconLabel = new JLabel(FileUtil.scaleIcon(getIcon(), 2.5));

        JLabel label = new JLabel(trimmedName(), SwingConstants.CENTER);

        panel.add(iconLabel, BorderLayout.CENTER);
        panel.add(label, BorderLayout.SOUTH);

        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    edit(mcreator);
                }
            }
        });
        panel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        return panel;
    }

    public String trimmedName() {
        return scriptHandle.getName().replace(".lua", "");
    }

    public String name() {
        return scriptHandle.getName();
    }

    private static void loadDefaultAPI(Globals globals, MCreator mcreator, ScriptsManager scriptsManager) {
        globals.set("mcreator", CoerceJavaToLua.coerce(new MCreatorLuaAPI(mcreator, scriptsManager)));
    }

    public long reloadScript(MCreator mcreator, ScriptsManager scriptsManager) {
        long startTime = System.currentTimeMillis();

        isErrored = false;
        try (FileReader reader = new FileReader(scriptHandle)) {
            Globals scriptGlobals = JsePlatform.standardGlobals();
            scriptGlobals.STDOUT = LuaUtil.toPrintStream(SCRIPT_LOG, Level.INFO);
            scriptGlobals.STDERR = LuaUtil.toPrintStream(SCRIPT_LOG, Level.ERROR);
            scriptGlobals.get("package").set("path", LuaString.valueOf(FileUtil.getScriptsPath(mcreator.getWorkspace())));

            scriptGlobals.load(new DebugLib() {
                private int count = 0;

                @Override
                public void onInstruction(int pc, Varargs v, int top) {
                    count++;
                    if (count > MAX_INSTRUCTIONS) {
                        throw new LuaError("Script exceeded maximum instruction limit.");
                    }
                    super.onInstruction(pc, v, top);
                }
            });
            scriptGlobals.set("debug", LuaValue.NIL);


            loadDefaultAPI(scriptGlobals, mcreator, scriptsManager);

            LuaValue parsed = scriptGlobals.load(reader, trimmedName());
            parsed.call();

            this.scriptGlobals = scriptGlobals;
        } catch (IOException e) {
            throw new RuntimeException("Error when parsing lua script:", e);
        } catch (Exception e) {
            ScriptsManager.showScriptError(mcreator, this, new RuntimeException("An error occurred when parsing script file: " + e.getMessage(), e));
            isErrored = true;
        }

        long endTime = System.currentTimeMillis();
        return endTime - startTime;
    }

    public boolean has(String name) {
        if (scriptGlobals == null) return false;
        return !scriptGlobals.get(name).isnil();
    }

    public void invoke(String name) {
        if (scriptGlobals == null) {
            ScriptsManager.LOG.warn("Script globals is null! Make sure to reload the script!");
            return;
        }
        if (scriptGlobals.get(name).isnil()) {
            ScriptsManager.LOG.warn("Undefined function \"{}\"", name);
            return;
        }
        LuaValue val = scriptGlobals.get(name);
        val.call();
    }

    public boolean delete() {
        try {
            Files.delete(scriptHandle.toPath());
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
