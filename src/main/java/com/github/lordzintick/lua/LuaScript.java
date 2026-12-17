package com.github.lordzintick.lua;

import com.github.lordzintick.LuaCreatorPlugin;
import com.github.lordzintick.editor.LuaScriptsWorkspacePanel;
import com.github.lordzintick.util.FileUtil;
import com.github.lordzintick.util.LuaUtil;
import net.mcreator.ui.MCreator;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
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
    public static Optional<Globals> STD_GLOBALS = Optional.empty();
    private static final Logger SCRIPT_LOG = LogManager.getLogger("Script Output");

    private final File scriptHandle;
    private Globals scriptGlobals;
    public boolean started = false;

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

    public JPanel createDisplay(MCreator mcreator) {
        JPanel panel = new JPanel(new BorderLayout());

        BufferedImage icon = FileUtil.getImageResource("/img/script.png");
        JLabel iconLabel = new JLabel(FileUtil.scaleIcon(new ImageIcon(icon), 2.5));

        JLabel label = new JLabel(trimmedName());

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

    public void reloadScript(MCreator mcreator, ScriptsManager scriptsManager) {
        try (FileReader reader = new FileReader(scriptHandle)) {
            if (STD_GLOBALS.isEmpty()) STD_GLOBALS = Optional.of(JsePlatform.standardGlobals());

            Globals scriptGlobals = STD_GLOBALS.get();
            scriptGlobals.STDOUT = LuaUtil.toPrintStream(SCRIPT_LOG, Level.INFO);
            scriptGlobals.STDERR = LuaUtil.toPrintStream(SCRIPT_LOG, Level.ERROR);

            loadDefaultAPI(scriptGlobals, mcreator, scriptsManager);

            LuaValue parsed = scriptGlobals.load(reader, trimmedName());
            parsed.call();

            this.scriptGlobals = scriptGlobals;
        } catch (IOException e) {
            throw new RuntimeException("Error when parsing lua script:", e);
        }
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

    public void stop() {
        invoke("stop");
        started = false;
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
