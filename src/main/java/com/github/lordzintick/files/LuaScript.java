package com.github.lordzintick.files;

import com.github.lordzintick.LuaScriptsWorkspacePanel;
import com.github.lordzintick.util.FileUtil;
import net.mcreator.ui.MCreator;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.JsePlatform;
import org.luaj.vm2.parser.LuaParser;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.ref.Reference;
import java.nio.file.Files;
import java.util.Optional;

public class LuaScript {
    private static Optional<Globals> STD_GLOBALS = Optional.empty();

    private final File scriptHandle;
    private Globals scriptGlobals;

    public LuaScript(File scriptHandle) {
        this.scriptHandle = scriptHandle;
        if (scriptHandle.getName().contains("Optional.empty")) {
            throw new RuntimeException("Found invalid file!!!");
        }
    }

    public void edit(MCreator mcreator) {
        LuaScriptsWorkspacePanel.openLuaEditorTab(mcreator, this);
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
        JLabel iconLabel = new JLabel(new ImageIcon(icon));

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

    private static void loadDefaultAPI(Globals globals, MCreator mcreator) {
        globals.add(CoerceJavaToLua.coerce(new MCreatorLuaAPI(mcreator)));
    }

    public void reloadScript(MCreator mCreator) {
        try (FileReader reader = new FileReader(scriptHandle)) {
            if (STD_GLOBALS.isEmpty()) STD_GLOBALS = Optional.of(JsePlatform.standardGlobals());

            Globals scriptGlobals = STD_GLOBALS.get();
            loadDefaultAPI(scriptGlobals, mCreator);

            LuaValue parsed = scriptGlobals.load(reader, trimmedName());
            parsed.call();

            this.scriptGlobals = scriptGlobals;
        } catch (IOException e) {
            throw new RuntimeException("Error when parsing lua script:", e);
        }
    }

    public void invoke(String name) {
        if (scriptGlobals == null) return;
        if (scriptGlobals.get(name).isnil()) return;
        scriptGlobals.get(name).call();
    }

    public void stop() {
        invoke("stop");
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
