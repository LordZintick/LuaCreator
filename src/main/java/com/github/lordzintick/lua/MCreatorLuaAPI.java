package com.github.lordzintick.lua;

import com.github.lordzintick.util.DialogUtil;
import com.github.lordzintick.util.ElementConfigurator;
import com.github.lordzintick.util.FileUtil;
import com.github.lordzintick.util.LuaUtil;
import net.mcreator.element.GeneratableElement;
import net.mcreator.element.ModElementType;
import net.mcreator.element.parts.TabEntry;
import net.mcreator.io.UserFolderManager;
import net.mcreator.minecraft.ElementUtil;
import net.mcreator.minecraft.TagType;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.JColor;
import net.mcreator.ui.minecraft.MCItemHolder;
import net.mcreator.ui.minecraft.TabListField;
import net.mcreator.ui.workspace.resources.TextureType;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.CoerceLuaToJava;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;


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

    public static List<String> getAPIFuncNames() {
        Class<MCreatorLuaAPI> api = MCreatorLuaAPI.class;
        ArrayList<String> names = new ArrayList<>();

        for (Method method : api.getMethods()) {
            if (Modifier.isPrivate(method.getModifiers())) continue;
            names.add(method.getName());
        }

        return Collections.unmodifiableList(names);
    }

    public LuaValue openInputDialog(String prompt, String title) {
        return openDialog(() -> DialogUtil.showDialog(() -> DialogUtil.textField(mcreator, title, prompt, List.of()), LuaValue::valueOf));
    }

    public LuaValue openNumberPicker(String prompt, String title, double value, double min, double max, double stepSize) {
        return openDialog(() -> DialogUtil.showDialog(() -> DialogUtil.numberField(mcreator, title, prompt, value, min, max, stepSize), LuaValue::valueOf));
    }

    public LuaTable openComplexInputDialog(String title, LuaTable inputs) {
        LuaTable result = LuaTable.tableOf();
        List<DialogUtil.InputComponent<?, ?>> inputComponents = new ArrayList<>();

        LuaUtil.forEach(inputs, (k, v) -> {
            if (!v.istable() && !v.isstring()) return;
            DialogUtil.InputComponent<?, ?> input = parseInput(v);
            inputComponents.add(input);
        });

        List<Object> dialogResults = DialogUtil.openGenericInputDialog(mcreator, title, inputComponents.toArray(DialogUtil.InputComponent[]::new));
        AtomicInteger i = new AtomicInteger(1);
        dialogResults.forEach(obj -> {
            result.set(i.get(), CoerceJavaToLua.coerce(obj));
            i.getAndIncrement();
        });

        return result;
    }

    private DialogUtil.InputComponent<?, ?> nestedComponent(JComponent comp, LuaValue input) {
        LuaValue childrenVal = input.get("children");
        List<DialogUtil.InputComponent<?, ?>> children = new ArrayList<>();
        if (!(childrenVal.isnil() || childrenVal.istable())) throw new IllegalArgumentException("Expected nil or table for \"children,\" got " + childrenVal.typename());
        LuaUtil.forEach(childrenVal.checktable(), (_, v) -> {
            children.add(parseInput(v));
        });
        children.forEach(ic -> comp.add(ic.uiComp()));

        return new DialogUtil.InputComponent<>(comp, _ -> {
            LuaTable inputs = new LuaTable();
            children.forEach(ic -> inputs.add(CoerceJavaToLua.coerce(ic.get())));
            return inputs;
        });
    }

    private DialogUtil.InputComponent<?, ?> parseInput(LuaValue input) {
        String type = input.istable() ? input.get("type").checkjstring() : input.tojstring();

        return switch (type) {
            case "label" -> new DialogUtil.InputComponent<>(new JLabel(input.get("text").checkjstring()));
            case "text_input" -> new DialogUtil.InputComponent<>(new JTextField(input.get("text").optjstring("")), JTextField::getText);
            case "number" -> new DialogUtil.InputComponent<>(new JSpinner(
                    new SpinnerNumberModel(
                            input.get("value").optdouble(0),
                            input.get("min").optdouble(0),
                            input.get("max").optdouble(100),
                            input.get("step").optdouble(1))
            ), JSpinner::getValue);
            case "creative_tabs" -> new DialogUtil.InputComponent<>(new TabListField(mcreator), l -> l.getListElements().stream().map(TabEntry::getMappedValue).toList());
            case "item" -> new DialogUtil.InputComponent<>(new MCItemHolder(mcreator, ElementUtil::loadBlocksAndItems), h -> h.getBlock().getMappedValue());
            case "block" -> new DialogUtil.InputComponent<>(new MCItemHolder(mcreator, ElementUtil::loadBlocks), h -> h.getBlock().getMappedValue());
            case "color" -> new DialogUtil.InputComponent<>(new JColor(mcreator, false, false), c -> {
                Color color = c.getColor();
                LuaTable colTbl = LuaTable.tableOf();

                colTbl.set("r", color.getRed());
                colTbl.set("g", color.getGreen());
                colTbl.set("b", color.getBlue());
                colTbl.set("a", color.getAlpha());
                return colTbl;
            });
            case "checkbox" -> new DialogUtil.InputComponent<>(new JCheckBox(input.get("label").optjstring(""), input.get("checked").optboolean(false)), JCheckBox::isSelected);
            case "dropdown" -> {
                LuaValue itemsVal = input.get("items");
                List<String> items = new ArrayList<>();
                if (!(itemsVal.isnil() || itemsVal.istable())) throw new IllegalArgumentException("Expected nil or table for \"items,\" got " + itemsVal.typename());
                LuaUtil.forEach(itemsVal.checktable(), (_, v) -> {
                    if (!v.isstring()) return;
                    items.add(v.tojstring());
                });

                yield new DialogUtil.InputComponent<>(new JComboBox<>(items.toArray(String[]::new)), JComboBox::getSelectedItem);
            }
            case "panel" -> nestedComponent(new JPanel(new FlowLayout()), input);
            case "scroll_panel" -> nestedComponent(new JScrollPane(), input);
            case "button" -> {
                LuaValue onClick = input.get("onclick");
                JButton button = new JButton(input.get("text").optjstring("Button"));
                button.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (onClick.isfunction()) {
                            onClick.call(LuaUtil.getMouseContext(e));
                        }
                    }
                });
                button.setCursor(LuaUtil.getCursorByName(input.get("cursor").optjstring(null)));

                yield new DialogUtil.InputComponent<>(button);
            }
            default -> new DialogUtil.InputComponent<>(new JSeparator(JSeparator.HORIZONTAL));
        };
    }

    private <V extends LuaValue> LuaValue openDialog(Supplier<V> dialoger) {
        if (SwingUtilities.isEventDispatchThread()) return dialoger.get();

        AtomicReference<V> result = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() ->
                    result.set(dialoger.get()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return LuaValue.NIL;
        } catch (InvocationTargetException e) {
            throw new RuntimeException("Failed to show dialog:", e.getCause());
        }

        return result.get();
    }


    public LuaBoolean hasModElement(String name) {
        return LuaBoolean.valueOf(workspace.containsModElement(name));
    }

    public LuaValue getModElementConfig(String name) {
        String normalname = name.trim().replace("CUSTOM:", "");
        if (!workspace.containsModElement(normalname)) return LuaValue.NIL;

        ModElement elem = workspace.getModElementByName(normalname);
        if (elem == null) return LuaValue.NIL;
        GeneratableElement generatable = elem.getGeneratableElement();

        return LuaUtil.getModElementInfo(elem, generatable);
    }

    public LuaBoolean hasTextureTemplate(String name) {
        try {
            return LuaBoolean.valueOf(FileUtil.getTemplateByName(name) != null);
        } catch (IOException e) {
            return LuaBoolean.FALSE;
        }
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
            } else throw new IllegalArgumentException("Mod element \"" + name + "\" already exists!");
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

    public LuaValue removeElement(String name) {
        if (!workspace.containsModElement(name)) return LuaValue.NIL;
        ModElement elem = workspace.getModElementByName(name);
        if (elem == null) return LuaValue.NIL;

        workspace.removeModElement(elem);
        return LuaString.valueOf(name);
    }

    public LuaValue removeMatching(LuaFunction predicate) {
        if (predicate.isnil()) return LuaValue.NIL;

        return LuaUtil.removeMatching(mcreator, predicate);
    }

    public LuaValue getMatching(LuaFunction predicate) {
        if (predicate.isnil()) return LuaValue.NIL;

        return LuaUtil.getMatching(mcreator, predicate);
    }

    public LuaValue editMatching(LuaFunction predicate, LuaValue patch) {
        if (patch.isnil()) return LuaValue.NIL;

        return LuaUtil.mutateMatching(mcreator, predicate, (element, info) -> {
            LuaValue patchTable = patch.istable() ? patch : patch.call(info);
            ElementConfigurator.setFromTable(element, patchTable.checktable(), mcreator);
        });
    }

    public void showMessage(String message, String title, String type) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(mcreator, message, title == null ? "Message" : title, typeFromString(type)));
    }

    private int typeFromString(String type) {
        return switch (type) {
            case "info", "information" -> JOptionPane.INFORMATION_MESSAGE;
            case "warn", "warning" -> JOptionPane.WARNING_MESSAGE;
            case "error" -> JOptionPane.ERROR_MESSAGE;
            case "question" -> JOptionPane.QUESTION_MESSAGE;
            default -> JOptionPane.PLAIN_MESSAGE;
        };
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

    public LuaString getWorkspaceFolder() {
        return LuaString.valueOf(workspace.getWorkspaceFolder().getAbsolutePath());
    }

    public LuaString getUserHome() {
        return LuaString.valueOf(FileUtil.getUserHome().toString());
    }

    public LuaString getScriptsFolder() {
        return LuaString.valueOf(FileUtil.getScriptsFolder(workspace).getAbsolutePath());
    }

    public LuaValue createTag(String type, String identifier, LuaTable values) {
        TagElement tag = new TagElement(TagType.valueOf(type.trim().toUpperCase(Locale.ROOT)), identifier);

        workspace.addTagElement(tag);
        if (values.istable()) {
            ArrayList<TagElement.Entry> entries = workspace.getTagElements()
                    .computeIfAbsent(tag, _ -> new ArrayList<>());

            LuaUtil.forEach(values, (_, v) -> entries.add(TagElement.Entry.unmanaged(v.checkjstring())));
        }
        workspace.markDirty();

        return LuaString.valueOf(identifier);
    }

    public LuaValue addLangEntry(String key, String translation, LuaValue language) {
        LinkedHashMap<String, String> langMap;
        if (language.isstring()) {
            langMap = workspace.getLanguageMap().get(language.tojstring());
        } else {
            langMap = workspace.getLanguageMap().get("en_us");
        }

        String prevVal = langMap.put(key, translation);
        workspace.markDirty();
        return prevVal == null ? LuaValue.NIL : LuaString.valueOf(prevVal);
    }

    public LuaValue createSound(String name, String category, LuaValue sounds, LuaValue subtitle) {
        if (!sounds.istable()) return LuaValue.NIL;

        List<String> soundList = new ArrayList<>();
        LuaUtil.forEach(sounds.checktable(), (_, v) -> {
            if (!v.isstring()) return;
            soundList.add(v.tojstring());
        });

        SoundElement sound = new SoundElement(name, soundList, category, subtitle.isnil() ? null : subtitle.tojstring());
        workspace.addSoundElement(sound);
        workspace.markDirty();

        return LuaString.valueOf(name);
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
