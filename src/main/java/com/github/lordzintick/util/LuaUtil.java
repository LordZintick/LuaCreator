package com.github.lordzintick.util;

import com.github.lordzintick.LuaCreatorPlugin;
import net.mcreator.element.GeneratableElement;
import net.mcreator.element.ModElementType;
import net.mcreator.element.ModElementTypeLoader;
import net.mcreator.io.ResourcePointer;
import net.mcreator.io.TemplatesLoader;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.init.ImageMakerTexturesCache;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.LuaFunction;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.CoerceLuaToJava;
import net.mcreator.ui.workspace.resources.TextureType;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import javax.swing.*;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

public final class LuaUtil {
    private static final Logger LOG = LogManager.getLogger("Lua Script Util");

    private LuaUtil() {}

    private static final List<String> BLOCKED_FIELDS = List.of("modElement", "_elementName", "_elementType");

    public static LuaTable mutateMatching(MCreator mcreator, LuaFunction predicate, BiConsumer<GeneratableElement, LuaTable> mutator) {
        Workspace workspace = mcreator.getWorkspace();
        LuaTable updatedNames = new LuaTable();
        int matchIndex = 1;

        List<ModElement> snapshot = new ArrayList<>(workspace.getModElements());

        for (ModElement modElement : snapshot) {
            GeneratableElement element = modElement.getGeneratableElement();
            if (element == null) continue;

            LuaTable info = toLuaTable(element);
            info.set("_elementName", LuaValue.valueOf(modElement.getName()));
            info.set("_elementType", LuaValue.valueOf(modElement.getType().getRegistryName()));

            if (!predicate.call(info).toboolean() || modElement.isCodeLocked()) continue;

            mutator.accept(element, info);

            workspace.getModElementManager().storeModElement(element);
            workspace.getGenerator().generateElement(element);

            updatedNames.set(matchIndex++, LuaValue.valueOf(modElement.getName()));
        }

        if (matchIndex > 1) {
            workspace.markDirty();
            SwingUtilities.invokeLater(mcreator::reloadWorkspaceTabContents);
        }

        return updatedNames;
    }

    public static void forEach(LuaTable table, BiConsumer<LuaValue, LuaValue> consumer) {
        LuaValue k = LuaValue.NIL;
        while (true) {
            Varargs n = table.next(k);
            if ((k = n.arg1()).isnil()) break;

            LuaValue v = n.arg(2);
            consumer.accept(k, v);
        }
    }

    public static void editObjectFields(Object target, LuaTable table) {
        Class<?> type = target.getClass();

        for (LuaValue rawKey : table.keys()) {
            if (!rawKey.isstring()) continue;

            String name = rawKey.tojstring();
            if (BLOCKED_FIELDS.contains(name)) throw new IllegalArgumentException("Field is not writable from Lua: " + name);

            Field field = findPublicField(type, name);
            LuaValue rawVal = table.get(rawKey);

            try {
                Object converted = convertValue(rawVal, field);
                field.set(target, converted);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot set field: " + name, e);
            }
        }
    }

    private static Field findPublicField(Class<?> type, String name) {
        try {
            Field field = type.getField(name);
            int mods = field.getModifiers();
            if (Modifier.isStatic(mods) || Modifier.isFinal(mods)) throw new IllegalArgumentException("Field is static or final: " + name);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalArgumentException("Unknown property '" + name + "' on " + type.getSimpleName(), e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object convertValue(LuaValue val, Field field) {
        Class<?> fieldType = field.getType();

        if (val.isnil()) {
            if (fieldType.isPrimitive()) throw new IllegalArgumentException("Cannot assign nil to primitive: " + field.getName());
            return null;
        }

        if (fieldType.isEnum() && val.isstring()) return Enum.valueOf((Class<Enum>) fieldType, val.tojstring());

        if (List.class.isAssignableFrom(fieldType) && val.istable()) {
            LuaTable listTable = val.checktable();
            List<Object> out = new ArrayList<>();
            int len = listTable.length();
            for (int i = 1; i <= len; i++) {
                out.add(CoerceLuaToJava.coerce(listTable.get(i), Object.class));
            }
            return out;
        }

        return CoerceLuaToJava.coerce(val, fieldType);
    }

    public static ModElementType<?> resolveType(String name) {
        String formatted = name.trim().toLowerCase(Locale.ROOT);
        return ModElementTypeLoader.getModElementType(formatted);
    }

    public static GeneratableElement instantiateElement(ModElementType<?> type, ModElement modElement) {
        Class<? extends GeneratableElement> storageClass = type.getModElementStorageClass();
        if (storageClass == null) throw new IllegalArgumentException("ModElementType does not use a GeneratableElement storage class: " + type.getRegistryName());

        try {
            Constructor<? extends GeneratableElement> constructor = storageClass.getConstructor(ModElement.class);
            return constructor.newInstance(modElement);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not instantiate " + storageClass.getName() + " for type " + type.getRegistryName(), e);
        }
    }

    public static BufferedImage buildLayer(Workspace workspace, TextureType textureType, LuaTable layerDef, int width, int height) throws IOException {
        BufferedImage layer;
        LuaValue templateVal = layerDef.get("template");
        if (templateVal.isstring()) {
            ImageIcon img = resolveTemplateFile(templateVal.tojstring());
            layer = cloneArgb((BufferedImage) img.getImage());
        } else {
            layer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        }

        LuaValue colorVal = layerDef.get("color");
        if (!colorVal.isnil()) tintMultiply(layer, parseColor(colorVal));

        LuaValue fnVal = layerDef.get("transform");
        if (fnVal.isfunction()) applyPixelCallback(layer, fnVal.checkfunction());

        return layer;
    }

    private static ImageIcon resolveTemplateFile(String template) {
        String templatePath = template;
        templatePath = templatePath.endsWith(".png") ? templatePath : templatePath + ".png";
        templatePath = templatePath.startsWith("/") ? templatePath.substring(1) : templatePath;

        if (ImageMakerTexturesCache.CACHE.isEmpty()) ImageMakerTexturesCache.init();

        ResourcePointer pointer = new ResourcePointer("templates/textures/texturemaker/" + templatePath);
        //LOG.info("Loading template \"{}\"...", pointer.identifier);

        ImageIcon img = ImageMakerTexturesCache.CACHE.get(pointer);
        if (img != null) return img;

        throw new IllegalArgumentException("Template image not found: " + template);
    }

    public static BufferedImage cloneArgb(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return copy;
    }

    public static void drawOnto(BufferedImage target, BufferedImage layer) {
        Graphics2D g = target.createGraphics();
        g.setComposite(AlphaComposite.SrcOver);
        g.drawImage(layer, 0, 0, target.getWidth(), target.getHeight(), null);
        g.dispose();
    }

    private static void tintMultiply(BufferedImage img, Color tint) {
        float tr = tint.getRed() / 255f;
        float tg = tint.getGreen() / 255f;
        float tb = tint.getBlue() / 255f;
        float ta = tint.getAlpha() / 255f;

        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = Math.round(((argb >>> 24) & 0xFF) * ta);
                if (a == 0) {
                    img.setRGB(x, y, 0);
                    continue;
                }
                int r = Math.min(255, Math.round(((argb >>> 16) & 0xFF) * tr));
                int g = Math.min(255, Math.round(((argb >>> 8) & 0xFF) * tg));
                int b = Math.min(255, Math.round((argb & 0xFF) * tb));
                img.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
    }

    private static Color parseColor(LuaValue val) {
        if (val.isstring()) {
            String hex = val.tojstring().trim();
            if (hex.startsWith("#")) hex = hex.substring(1);

            if (hex.length() == 6) return new Color(Integer.parseInt(hex, 16), false);
            if (hex.length() == 8) return new Color((int) Long.parseLong(hex, 16), true);

            throw new IllegalArgumentException("Expected #RRGGBB or #AARRGGBB color: " + val.tojstring());
        }
        return new Color(val.toint(), true);
    }

    private static LuaTable getPixelContext(int w, int h, int x, int y, int a, int r, int g, int b) {
        LuaTable ctx = LuaTable.tableOf();

        ctx.set("w", w);
        ctx.set("h", h);
        ctx.set("x", x);
        ctx.set("y", y);
        ctx.set("a", a);
        ctx.set("r", r);
        ctx.set("g", g);
        ctx.set("b", b);

        return ctx;
    }

    private static void applyPixelCallback(BufferedImage img, LuaFunction fn) {
        int w = img.getWidth();
        int h = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;

                var res = fn.invoke(getPixelContext(w, h, x, y, a, r, g, b));
                if (res.arg1().isnil()) continue;
                int nr = clampByte(res.arg(1).optint(r));
                int ng = clampByte(res.arg(2).optint(g));
                int nb = clampByte(res.arg(3).optint(b));
                int na = clampByte(res.arg(4).optint(a));
                img.setRGB(x, y, (na << 24) | (nr << 16) | (ng << 8) | nb);
            }
        }
    }

    private static int clampByte(int v) {
        return Math.clamp(v, 0, 255);
    }

    public static LuaTable toLuaTable(Object target) {
        LuaTable out = new LuaTable();
        for (Field field : target.getClass().getFields()) {
            int mods = field.getModifiers();
            if (Modifier.isStatic(mods) || BLOCKED_FIELDS.contains(field.getName())) continue;

            try {
                out.set(field.getName(), toLuaValue(field.get(target)));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot read field: " + field.getName(), e);
            }
        }
        return out;
    }

    private static LuaValue toLuaValue(Object value) {
        switch (value) {
            case null -> {
                return LuaValue.NIL;
            }
            case Enum<?> e -> {
                return LuaValue.valueOf(e.name());
            }
            case List<?> list -> {
                LuaTable table = new LuaTable();
                for (int i = 0; i < list.size(); i++) {
                    table.set(i + 1, toLuaValue(list.get(i)));
                }
                return table;
            }
            default -> {}
        }
        return CoerceJavaToLua.coerce(value);
    }
}
