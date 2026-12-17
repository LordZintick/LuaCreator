package com.github.lordzintick.files;

import com.github.lordzintick.util.LuaUtil;
import net.mcreator.element.GeneratableElement;
import net.mcreator.element.ModElementType;
import net.mcreator.element.ModElementTypeLoader;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.workspace.resources.TextureType;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.luaj.vm2.LuaFunction;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.CoerceLuaToJava;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


public class MCreatorLuaAPI {
    private final MCreator mcreator;
    private final Workspace workspace;

    public MCreatorLuaAPI(MCreator mcreator) {
        this.mcreator = mcreator;
        workspace = mcreator.getWorkspace();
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
        GeneratableElement element = LuaUtil.instantiateElement(type, elementRef);

        if (config != null && !config.isnil()) // TODO: Re-implement field editing using ElementConfigurators

        workspace.getModElementManager().storeModElement(element);
        workspace.addModElement(elementRef);
        workspace.getGenerator().generateElement(element);
        workspace.markDirty();

        SwingUtilities.invokeLater(mcreator::reloadWorkspaceTabContents);
        return CoerceJavaToLua.coerce(elementRef.getName());
    }

    public LuaTable editMatching(LuaFunction predicate, LuaValue patch) {
        if (patch.isnil()) return (LuaTable) LuaValue.NIL;

        return LuaUtil.mutateMatching(mcreator, predicate, (element, info) -> {
            LuaValue patchTable = patch.istable() ? patch : patch.call(info);
            if (!patchTable.istable()) return;

            LuaUtil.editObjectFields(element, patchTable.checktable());
        });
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
