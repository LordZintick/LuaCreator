package com.github.lordzintick.lua;

import com.github.lordzintick.util.ElementConfigurator;
import com.github.lordzintick.util.LuaUtil;
import net.mcreator.element.GeneratableElement;
import net.mcreator.element.ModElementType;
import net.mcreator.minecraft.TagType;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.workspace.resources.TextureType;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import net.mcreator.workspace.elements.TagElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.LuaFunction;
import org.luaj.vm2.LuaString;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;


public class MCreatorLuaAPI {
    private static final Logger LOG = LogManager.getLogger("Lua Scripts");

    private final MCreator mcreator;
    private final Workspace workspace;
    private final ScriptsManager scriptsManager;

    public MCreatorLuaAPI(MCreator mcreator, ScriptsManager scriptsManager) {
        this.mcreator = mcreator;
        workspace = mcreator.getWorkspace();
        this.scriptsManager = scriptsManager;
    }

    public void runScript(String name, String methodName) {
        Optional<LuaScript> script = scriptsManager.getScript(name);

        script.ifPresent(s -> s.invoke(methodName));
    }

    public LuaValue addElement(String typeName, String name, LuaTable config) {
        ModElement existing = workspace.getModElementByName(name);
        if (existing != null) {
            LuaValue override = config.get("override");

            if (!override.isnil() && override.checkboolean()) {
                workspace.removeModElement(existing);
            } else {
                throw new IllegalArgumentException("Mod element \"" + name + "\" already exists!");
            }
        }

        ModElementType<?> type = LuaUtil.resolveType(typeName);
        ModElement elementRef = new ModElement(workspace, name, type);
        GeneratableElement element = LuaUtil.instantiateElement(mcreator, type, elementRef);

        if (config != null && !config.isnil()) ElementConfigurator.setFromTable(element, config, mcreator);

        workspace.getModElementManager().storeModElementPicture(element);
        workspace.addModElement(elementRef);
        workspace.getGenerator().generateElement(element);
        workspace.getModElementManager().storeModElement(element);
        workspace.markDirty();

        SwingUtilities.invokeLater(mcreator::reloadWorkspaceTabContents);
        return LuaString.valueOf(elementRef.getName());
    }

    public LuaTable editMatching(LuaFunction predicate, LuaValue patch) {
        if (patch.isnil()) return (LuaTable) LuaValue.NIL;

        return LuaUtil.mutateMatching(mcreator, predicate, (element, info) -> {
            LuaValue patchTable = patch.istable() ? patch : patch.call(info);
            ElementConfigurator.setFromTable(element, patchTable.checktable(), mcreator);
        });
    }

    public void showMessage(String message, String type, String title) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(mcreator, message, title == null ? "Message" : title,
                switch (type.toLowerCase(Locale.ROOT)) {
                    case "info", "information" -> JOptionPane.INFORMATION_MESSAGE;
                    case "warn", "warning" -> JOptionPane.WARNING_MESSAGE;
                    case "error" -> JOptionPane.ERROR_MESSAGE;
                    case "question" -> JOptionPane.QUESTION_MESSAGE;
                    default -> JOptionPane.PLAIN_MESSAGE;
                }));
    }

    public void info(String msg) {
        LOG.info(msg);
    }

    public void warn(String msg) {
        LOG.warn(msg);
    }

    public void error(String msg) {
        LOG.error(msg);
    }

    public LuaValue createTag(String type, String identifier, LuaTable values) {
        TagElement tag = new TagElement(TagType.valueOf(type.trim().toUpperCase(Locale.ROOT)), identifier);

        workspace.addTagElement(tag);
        if (values.istable()) {
            ArrayList<TagElement.Entry> entries = workspace.getTagElements()
                    .computeIfAbsent(tag, _ -> new ArrayList<>());

            LuaUtil.forEach(values, (_, v) -> entries.add(TagElement.Entry.managed(v.checkjstring())));
        }
        workspace.markDirty();

        return LuaString.valueOf(identifier);
    }

    public LuaValue createTexture(String textureTypeName, String name, LuaTable opts) throws IOException {
        Workspace workspace = mcreator.getWorkspace();
        TextureType textureType = TextureType.valueOf(textureTypeName.trim().toUpperCase(Locale.ROOT));

        int width = opts.get("width").optint(16);
        int height = opts.get("height").optint(16);

        BufferedImage canvas;
        LuaValue baseVal = opts.get("base");
        if (baseVal.isstring()) {
            File baseFile = workspace.getFolderManager().getTextureFile(baseVal.tojstring(), textureType);
            if (!baseFile.isFile()) throw new IllegalArgumentException("Base texture not found: " + baseVal.tojstring());

            canvas = LuaUtil.cloneArgb(ImageIO.read(baseFile));
            width = canvas.getWidth();
            height = canvas.getHeight();
        } else {
            canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        }

        LuaValue layersVal = opts.get("layers");
        if (layersVal.istable()) {
            LuaTable layers = layersVal.checktable();
            int count = layers.length();
            for (int i = 1; i <= count; i++) {
                LuaTable layerDef = layers.get(i).checktable();
                BufferedImage layerImg = LuaUtil.buildLayer(workspace, textureType, layerDef, width, height);
                LuaUtil.drawOnto(canvas, layerImg);
            }
        }

        File outFile = workspace.getFolderManager().getTextureFile(name, textureType);
        File parent = outFile.getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("Could not create texture directory: " + parent);

        ImageIO.write(canvas, "PNG", outFile);

        workspace.markDirty();
        SwingUtilities.invokeLater(mcreator::reloadWorkspaceTabContents);
        return LuaValue.valueOf(name);
    }
}
