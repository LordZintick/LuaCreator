package com.github.lordzintick.util;

import net.mcreator.element.GeneratableElement;
import net.mcreator.element.ModElementType;
import net.mcreator.element.ModElementTypeLoader;
import net.mcreator.generator.mapping.MappableElement;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.CoerceLuaToJava;
import net.mcreator.ui.workspace.resources.TextureType;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.Array;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.swing.*;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.*;

public final class LuaUtil {
    private static final Logger LOG = LogManager.getLogger("Lua Utilities");

    private LuaUtil() {}

    public static final List<String> BLOCKED_FIELDS = List.of("modElement", "_elementName", "_elementType", "override");

    public static PrintStream toPrintStream(Logger logger, Level level) {
        OutputStream out = new OutputStream() {
            private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) {
                buffer.write(b);
            }

            @Override
            public synchronized void write(byte[] b, int off, int len) {
                buffer.write(b, off, len);
            }

            @Override
            public synchronized void flush() {
                if (buffer.size() == 0) {
                    return;
                }
                String line = buffer.toString(StandardCharsets.UTF_8)
                        .replaceAll("\\R\\z", "");
                buffer.reset();
                if (!line.isEmpty()) {
                    logger.log(level, line);
                }
            }

            @Override
            public void close() {
                flush();
            }
        };

        return new PrintStream(out, true, StandardCharsets.UTF_8);
    }

    public static LuaTable getModElementInfo(ModElement modElement, GeneratableElement element) {
        LuaTable info = toLuaTable(element);
        info.set("_elementName", LuaValue.valueOf(modElement.getName()));
        info.set("_elementType", LuaValue.valueOf(modElement.getType().getRegistryName()));
        return info;
    }

    public static LuaTable forEachModElement(Workspace workspace, BiFunction<ModElement, GeneratableElement, Boolean> predicate) {
        LuaTable matchTable = new LuaTable();
        int matchIndex = 1;

        List<ModElement> snapshot = new ArrayList<>(workspace.getModElements());

        for (ModElement modElement : snapshot) {
            GeneratableElement element = modElement.getGeneratableElement();
            if (element == null) continue;

            if (!predicate.apply(modElement, element)) continue;
            matchTable.set(matchIndex++, modElement.getName());
        }

        return matchTable;
    }

    public static LuaTable removeMatching(MCreator mcreator, LuaFunction predicate) {
        Workspace workspace = mcreator.getWorkspace();
        LuaTable removed = forEachModElement(workspace, (mel, gel) -> {
            LuaTable info = getModElementInfo(mel, gel);
            boolean remove = predicate.call(info).checkboolean();
            if (remove) {
                workspace.removeModElement(mel);
            }

            return remove;
        });

        if (removed.length() > 0) {
            workspace.markDirty();
            SwingUtilities.invokeLater(mcreator::reloadWorkspaceTabContents);
        }

        return removed;
    }

    public static LuaTable getMatching(MCreator mcreator, LuaFunction predicate) {
        return forEachModElement(mcreator.getWorkspace(), (mel, gel) -> {
            LuaTable info = getModElementInfo(mel, gel);
            return predicate.call(info).checkboolean();
        });
    }

    public static LuaTable mutateMatching(MCreator mcreator, LuaFunction predicate, BiConsumer<GeneratableElement, LuaTable> mutator) {
        Workspace workspace = mcreator.getWorkspace();
        LuaTable updated = forEachModElement(workspace, (mel, gel) -> {
            LuaTable info = getModElementInfo(mel, gel);
            boolean mutate = predicate.call(info).checkboolean() && !mel.isCodeLocked();
            if (mutate) {
                mutator.accept(gel, info);

                workspace.getModElementManager().storeModElement(gel);
                workspace.getModElementManager().storeModElementPicture(gel);
                workspace.getGenerator().generateElement(gel);
            }

            return mutate;
        });

        if (updated.length() > 0) {
            workspace.markDirty();
            SwingUtilities.invokeLater(mcreator::reloadWorkspaceTabContents);
        }

        return updated;
    }

    public static void forEach(LuaTable table, BiConsumer<LuaValue, LuaValue> consumer) {
        if (table.isnil()) return;

        LuaValue k = LuaValue.NIL;
        while (true) {
            Varargs n = table.next(k);
            if ((k = n.arg1()).isnil()) break;

            LuaValue v = n.arg(2);
            consumer.accept(k, v);
        }
    }

    public static ModElementType<?> resolveType(String name) {
        String formatted = name.trim().toLowerCase(Locale.ROOT);
        return ModElementTypeLoader.getModElementType(formatted);
    }

    public static GeneratableElement instantiateElement(MCreator mcreator, ModElementType<?> type, ModElement modElement) {
        return type.getModElementGUI(mcreator, modElement, false)
                .getElementFromGUI();
    }

    public static BufferedImage buildLayer(Workspace workspace, TextureType textureType, LuaTable layerDef, int width, int height) throws IOException {
        BufferedImage layer;
        LuaValue templateVal = layerDef.get("template");
        LuaValue baseVal = layerDef.get("base");

        if (templateVal.isstring()) {
            LOG.debug("Getting template \"{}\"", templateVal.tojstring());
            ImageIcon img = resolveTemplateFile(templateVal.tojstring());
            layer = cloneArgb((BufferedImage) img.getImage());
        } else if (baseVal.isstring()) {
            File baseFile = workspace.getFolderManager().getTextureFile(baseVal.tojstring(), textureType);
            if (!baseFile.isFile()) throw new IllegalArgumentException("Base texture not found: " + baseVal.tojstring());

            layer = cloneArgb(ImageIO.read(baseFile));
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
        try {
            BufferedImage templateImg = FileUtil.getTemplateByName(template);
            LOG.debug("Template is null? {}", templateImg == null);
            if (templateImg == null) throw new IllegalArgumentException("Template not found: \"" + template + "\"");

            return new ImageIcon(templateImg);
        } catch (FileNotFoundException e) {
            throw new IllegalArgumentException("Template not found: \"" + template + "\"");
        } catch (IOException e) {
            throw new RuntimeException("An error occurred when loading template:", e);
        }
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

    public static Color parseColor(LuaValue val) {
        if (val.isnil()) return Color.WHITE;

        if (val.isstring()) {
            String hex = val.tojstring().trim();
            if (hex.startsWith("#")) hex = hex.substring(1);

            if (hex.length() == 6) return new Color(Integer.parseInt(hex, 16), false);
            if (hex.length() == 8) return new Color((int) Long.parseLong(hex, 16), true);

            throw new IllegalArgumentException("Expected #RRGGBB or #AARRGGBB color: " + val.tojstring());
        } else if (val.istable()) {
            LuaTable tbl = val.checktable();
            int len = tbl.keys().length;
            if (len < 3 || len > 4) throw new IllegalArgumentException("Color tables need 3 or 4 elements! The one provided has " + len + ".");

            return new Color(tbl.get("r").checkint(), tbl.get("g").checkint(), tbl.get("b").checkint(), tbl.get("a").optint(255));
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
                int nr = clampByte(res.arg(1).optint(a));
                int ng = clampByte(res.arg(2).optint(r));
                int nb = clampByte(res.arg(3).optint(g));
                int na = clampByte(res.arg(4).optint(b));
                img.setRGB(x, y, (na << 24) | (nr << 16) | (ng << 8) | nb);
            }
        }
    }

    public static Cursor getCursorByName(String name) {
        if (name == null) return Cursor.getDefaultCursor();

        String normalized = name.trim().toUpperCase().replace("_CURSOR", "");

        int type = switch (normalized) {
            case "CROSSHAIR" -> Cursor.CROSSHAIR_CURSOR;
            case "TEXT"      -> Cursor.TEXT_CURSOR;
            case "WAIT"      -> Cursor.WAIT_CURSOR;
            case "HAND"      -> Cursor.HAND_CURSOR;
            case "MOVE"      -> Cursor.MOVE_CURSOR;
            case "N_RESIZE"  -> Cursor.N_RESIZE_CURSOR;
            case "S_RESIZE"  -> Cursor.S_RESIZE_CURSOR;
            case "E_RESIZE"  -> Cursor.E_RESIZE_CURSOR;
            case "W_RESIZE"  -> Cursor.W_RESIZE_CURSOR;
            case "NE_RESIZE" -> Cursor.NE_RESIZE_CURSOR;
            case "NW_RESIZE" -> Cursor.NW_RESIZE_CURSOR;
            case "SE_RESIZE" -> Cursor.SE_RESIZE_CURSOR;
            case "SW_RESIZE" -> Cursor.SW_RESIZE_CURSOR;
            default          -> Cursor.DEFAULT_CURSOR;
        };

        return Cursor.getPredefinedCursor(type);
    }

    public static LuaTable getMouseContext(MouseEvent e) {
        LuaTable context = new LuaTable();

        context.set("button", e.getButton());
        context.set("count", e.getClickCount());
        context.set("x", e.getLocationOnScreen().getX());
        context.set("y", e.getLocationOnScreen().getY());
        context.set("control", LuaBoolean.valueOf(e.isControlDown()));
        context.set("shift", LuaBoolean.valueOf(e.isShiftDown()));
        context.set("alt", LuaBoolean.valueOf(e.isAltDown()));

        return context;
    }

    private static int clampByte(int v) {
        return Math.clamp(v, 0, 255);
    }

    public static <T> T[] toArray(LuaTable table, Function<LuaValue, T> mapper, IntFunction<T[]> arrayGenerator) {
        int length = table.rawlen();
        T[] result = arrayGenerator.apply(length);

        for (int i = 1; i <= length; i++) {
            LuaValue item = table.get(i);
            result[i - 1] = mapper.apply(item);
        }

        return result;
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

    private static LuaValue toLuaArray(Object value) {
        if (value == null || !value.getClass().isArray()) return LuaValue.NIL;

        LuaTable table = new LuaTable();
        int length = Array.getLength(value);

        for (int i = 0; i < length; i++) {
            Object elem = Array.get(value, i);
            LuaValue luaVal = toLuaValue(elem);
            table.set(i + 1, luaVal);
        }

        return table;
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
            case MappableElement mappable -> {
                return LuaString.valueOf(mappable.getUnmappedValue());
            }
            default -> {}
        }
        if (value.getClass().isArray()) {
            return toLuaArray(value);
        }
        return CoerceJavaToLua.coerce(value);
    }

    public static Object toJavaObject(LuaValue val) {
        if (val == null || val.isnil()) return null;

        if (val.istable()) {
            LuaTable table = val.checktable();
            if (isArray(table)) {
                List<Object> list = new ArrayList<>();
                for (int i = 1; i <= table.rawlen(); i++) {
                    list.add(toJavaObject(table.get(i)));
                }
                return list;
            } else {
                Map<Object, Object> map = new LinkedHashMap<>();
                forEach(table, (k, v) -> map.put(toJavaObject(k), toJavaObject(v)));
                return map;
            }
        }

        return CoerceLuaToJava.coerce(val, Object.class);
    }

    private static boolean isArray(LuaTable table) {
        int length = table.rawlen();
        if (length == 0) return false;

        AtomicInteger count = new AtomicInteger();
        forEach(table, (_, _) -> count.getAndIncrement());
        return count.get() == length;
    }
}
