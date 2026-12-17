package com.github.lordzintick.editor;

import com.github.lordzintick.lua.LuaScript;
import com.github.lordzintick.lua.ScriptsManager;
import com.github.lordzintick.util.DialogUtil;
import com.github.lordzintick.util.FileUtil;
import com.github.lordzintick.util.Validator;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.MCreatorTabs;
import net.mcreator.ui.init.UIRES;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;
import net.mcreator.ui.workspace.AbstractWorkspacePanel;
import net.mcreator.workspace.Workspace;
import org.apache.commons.lang3.tuple.Pair;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.jspecify.annotations.NonNull;

import javax.swing.*;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public class LuaScriptsWorkspacePanel extends AbstractWorkspacePanel {
    public final ScriptsManager scriptsManager;

    private final JPanel scriptsArea;

    private String searchTerm = "";
    private final AtomicReference<LuaScript> selectedScript = new AtomicReference<>();

    private static final Map<String, String> TEMPLATES = new HashMap<>();

    static {
        TEMPLATES.put("Default", """
                                function run()
                                    -- This is run when the script starts.
                                end
                                
                                function stop()
                                    -- This is run when the script is stopped by the user.
                                end
                                """);

        TEMPLATES.put("Empty", "");
        TEMPLATES.put("Demo: Texture Creation", """
               function run()
                   local texName = mcreator:createTexture( -- This function creates a new texture. This returns the name if successful.
                  \s
                       "item", -- The type of texture, e.g. "item," "block," "screen," etc.
                       "red_ingot", -- The name of the texture. Only use lowercase letters.
                      \s
                       { -- This is a table configuring the image.
                           width = 16, height = 16, -- The width and height default to 16, but you can also define them manually.
                          \s
                           -- A base texture can be defined like this: base = "<texture name>".
                           -- This will clone the base texture and then apply the layers on top of it.
                          \s
                           layers = { -- This list defines the layers to create or add to the base texture.
                               { -- Here's a sample layer object.
                                   template = "ingot_bright", -- Here you can define a template to recolor. This is optional.
                                   color = "#FF0000", -- You can specify a #RRGGBB hex color or a #AARRGGBB hex color to color the template.
                                  \s
                                   -- You can also change the pixels in the image manually using this property:
                                   -- transform = function(context) ...
                                   -- The context object has fields for the width (w) and height (h) of the image,
                                   -- the x and y of the pixel, and the a, r, g, and b values.
                                   -- This function returns a 4-element list containing the a, r, g, and b values. Example: {255, 255, 0, 0}.
                               }
                           }
                       }
                   )
                   mcreator:showMessage("Added new texture: '" .. texName .. "'", "info", "Texture Creation Complete") -- This shows a dialog box
               end
              \s""");
        TEMPLATES.put("Demo: Element Creation", """
                function run()
                    local elemName = mcreator:addElement( -- This adds a new element to the workspace. This returns the name of the element if successful.
                        "item", -- This is the type name of the element, such as "item," "block," "livingentity," etc.
                                -- These are exactly as defined in the ModElementTypeLoader, so they don't have any underscores.
                        "RedIngot", -- This is the name of the new element, exactly as you would type it in the "new element" dialog.
                        { -- This table is how you configure the mod element; this uses reflection to dynamically set object fields, so you may want to inspect the source code first.
                          override = true, -- This is the only manually-set value. If this is true, an element with the same name will be deleted and this one will override it.
                                           -- If this is false, it will cause an error if a mod element with the same name already exists.
                         \s
                          name = "Red Ingot",
                          texture = "red_ingot", -- All types that extend MappableElement just need a string ID for the element.
                          creativeTabs = { -- Lists can be defined, too.
                            "MATERIALS" -- This is the "Ingredients" tab. All tab names are all caps, but custom tabs are like this: CUSTOM:MyCustomTab
                          }
                        }
                    )
                    mcreator:showMessage("Added new element '" .. elemName .. "'", "info", "Mod Element Creation Complete") -- This shows a dialog box
                end
               \s""");
        TEMPLATES.put("Demo: Edit Elements", """
                function run()
                    local changed = mcreator:editMatching( -- This finds all mod elements that meet a certain predicate and edits their values. This returns a list of changed mod elements.
                        function(info) -- This is the predicate function. If this returns true, an element will be edited. If false, the element will be skipped.
                            -- The info object holds a table of all of the element's fields, which depend on what type of element it is.
                            -- It also holds "_elementName" and "_elementType" entries for the element's name and type, respectively.
                            return true
                        end,
                        function(info) -- This function is the patcher function. It should returns a table of values with idential format to the one used in mcreator:addElement(), albeit without the "override" field.
                            -- The info object holds the same values as the predicate info object.
                            -- Example: this adds "Super" to the beginning of the mod element's name.
                            return {
                                name = "Super " .. info.name
                            }
                        end
                    )
                    mcreator:showMessage("Modified " .. #changed .. " mod elements.", "info", "Edit Complete") -- This shows a dialog box
                end
                """);
    }

    public LuaScriptsWorkspacePanel(AbstractMainWorkspacePanel workspacePanel) {
        super(workspacePanel);
        scriptsManager = new ScriptsManager(workspacePanel.getMCreator());

        JPanel toolbar = new JPanel(new BorderLayout());
        JPanel leftBar = new JPanel(new FlowLayout());
        JPanel midBar = new JPanel(new FlowLayout());
        JPanel rightBar = new JPanel(new FlowLayout());

        JButton reloadButton = createReloadButton();
        leftBar.add(reloadButton);

        leftBar.add(new JSeparator(JSeparator.VERTICAL));

        JButton newScriptButton = createNewScriptButton();
        leftBar.add(newScriptButton);

        JButton editScriptButton = createEditScriptButton();
        leftBar.add(editScriptButton);


        JButton renameScriptButton = createRenameScriptButton();
        midBar.add(renameScriptButton);

        JButton deleteScriptButton = createDeleteScriptButton();
        midBar.add(deleteScriptButton);

        toolbar.add(new JSeparator(SwingConstants.VERTICAL));

        JButton runScriptButton = createRunScriptButton();
        midBar.add(runScriptButton);

        toolbar.add(leftBar, BorderLayout.WEST);
        toolbar.add(midBar, BorderLayout.CENTER);
        toolbar.add(rightBar, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);


        scriptsArea = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JScrollPane scrollPane = new JScrollPane(scriptsArea);

        add(scrollPane, BorderLayout.CENTER);

        scriptsManager.reloadScripts();
        refreshScriptsDisplay(workspacePanel.getMCreator());
    }

    private @NonNull JButton createReloadButton() {
        JButton reloadButton = new JButton("Reload Scripts", UIRES.get("16px.open"));
        reloadButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    scriptsManager.reloadScripts();
                }
            }
        });

        return reloadButton;
    }

    private @NonNull JButton createRenameScriptButton() {
        JButton renameScriptButton = new JButton("Rename Script", UIRES.get("16px.edit"));
        renameScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
                    MCreator mcreator = workspacePanel.getMCreator();
                    Optional<String> newName = DialogUtil.textField(mcreator, "Rename Script",
                            "Enter the new name for the script:", getScriptNameValidators(mcreator.getWorkspace()));

                    if (newName.isEmpty()) return;

                    selectedScript.get().rename(newName.get() + ".lua");

                    reloadElements();
                }
            }
        });
        return renameScriptButton;
    }

    private @NonNull JButton createEditScriptButton() {
        JButton editScriptButton = new JButton("Edit Script", UIRES.get("16px.edit"));
        editScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
                    selectedScript.get().edit(workspacePanel.getMCreator());
                }
            }
        });
        return editScriptButton;
    }

    private @NonNull JButton createRunScriptButton() {
        JButton runScriptButton = new JButton("Run Script", UIRES.get("16px.runclient"));
        runScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
                    scriptsManager.runScript(selectedScript.get());
                }
            }
        });
        return runScriptButton;
    }

    private @NonNull JButton createDeleteScriptButton() {
        JButton deleteScriptButton = new JButton("Delete Script", UIRES.get("16px.delete"));
        deleteScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    if (selectedScript.get() == null) return;

                    String name = selectedScript.get().name();

                    int choice = JOptionPane.showConfirmDialog(workspacePanel.getMCreator(),
                            "Are you sure you would like to delete \"" + name + "\"? This action may not be reversible!",
                            "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

                    if (choice == JOptionPane.YES_OPTION) {
                        if (!selectedScript.get().delete()) {
                            throw new RuntimeException("Could not delete script!");
                        }

                        reloadElements();
                    }
                }
            }
        });
        return deleteScriptButton;
    }

    private static java.util.List<Validator> getScriptNameValidators(Workspace workspace) {
        return java.util.List.of(
                Validator.notEmpty(),
                Validator.simple(text -> FileUtil.getScriptsFolder(workspace).listFiles() == null || Arrays.stream(FileUtil.getScriptsFolder(workspace).listFiles())
                        .map(File::getName).map(n -> n.replace(".lua", ""))
                        .noneMatch(text::equals), "This script already exists!"),
                Validator.matches(Pattern.compile("^[a-z0-9_-]+$"), "Value must only contain lowercase alphanumeric characters, underscores, and hyphens")
        );
    }

    private @NonNull JButton createNewScriptButton() {
        MCreator mcreator = workspacePanel.getMCreator();

        JButton newScriptButton = new JButton("New Script", UIRES.get("16px.add"));
        newScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    Optional<Pair<String, String>> result = DialogUtil.textFieldPlusDropdown(
                            mcreator, "Create New Lua Script", "Enter the name of the new script and the template to use: ",
                            TEMPLATES.keySet().stream()
                                    .sorted(Comparator.naturalOrder())
                                    .toList(),
                            getScriptNameValidators(mcreator.getWorkspace()), java.util.List.of());

                    if (result.isEmpty()) return;
                    String name = result.get().getLeft();
                    String template = result.get().getRight();

                    File scriptFile = new File(FileUtil.getScriptsFolder(mcreator.getWorkspace()), name + ".lua");
                    try {
                        if (!scriptFile.createNewFile()) {
                            throw new IOException("Could not create new file!");
                        }
                    } catch (IOException ex) {
                        throw new RuntimeException("An error occurred when creating new script: ", ex);
                    }

                    try (FileWriter writer = new FileWriter(scriptFile)) {
                        String templateData = TEMPLATES.get(template);
                        if (templateData == null) return;

                        writer.write(templateData);
                        reloadElements();
                    } catch (IOException ex) {
                        throw new RuntimeException("An error occurred when creating new script: ", ex);
                    }
                }
            }
        });
        return newScriptButton;
    }

    private static boolean hasDarkTheme() {
        net.mcreator.ui.laf.themes.Theme current = net.mcreator.ui.laf.themes.Theme.current();
        return current.getID().toLowerCase(Locale.ROOT).contains("dark") ||
                current.getName().toLowerCase(Locale.ROOT).contains("dark") ||
                current.getDescription().toLowerCase(Locale.ROOT).contains("dark");
    }

    public void openLuaEditorTab(MCreator mcreator, LuaScript script) {
        SwingUtilities.invokeLater(() -> {
            JPanel editorPanel = new JPanel(new BorderLayout());
            editorPanel.setOpaque(false);

            RSyntaxTextArea textArea = new RSyntaxTextArea(24, 80);
            textArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_LUA);
            textArea.setBracketMatchingEnabled(true);
            textArea.setCodeFoldingEnabled(true);
            textArea.setCloseCurlyBraces(true);

            textArea.setText(script.read());

            if (hasDarkTheme()) {
                try (InputStream in = RSyntaxTextArea.class.getResourceAsStream(
                        "/org/fife/ui/rsyntaxtextarea/themes/dark.xml")) {
                    Theme theme = Theme.load(in);
                    theme.apply(textArea);
                } catch (IOException _) {}
            }

            textArea.addKeyListener(new KeyAdapter() {
                @Override
                public void keyTyped(KeyEvent e) {
                    if (e.getKeyChar() == '{') {
                        int caret = textArea.getCaretPosition();
                        try {
                            if (!textArea.getText(caret, 1).equals("}")) {
                                textArea.insert("}", caret);
                                textArea.setCaretPosition(caret);
                            }
                        } catch (BadLocationException _) {}
                    }
                }
            });

            editorPanel.add(new RTextScrollPane(textArea), BorderLayout.CENTER);

            Timer debounce = new Timer(250, _ -> {
                String contents = textArea.getText();
                script.write(contents);
            });

            textArea.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    onTextChanged();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    onTextChanged();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {}

                private void onTextChanged() {
                    debounce.restart();
                }
            });

            String tabID = "edit_lua_script_" + script.trimmedName();
            MCreatorTabs.Tab tab = new MCreatorTabs.Tab(
                    script.name(), new ImageIcon(FileUtil.getImageResource("img/script.png")),
                    editorPanel, tabID, true
            );

            if (!mcreator.getTabs().showTab(tab)) {
                mcreator.getTabs().addTab(tab);
            }
        });
    }

    public void refreshScriptsDisplay(MCreator mcreator) {
        scriptsArea.removeAll();

        scriptsManager.getCachedScripts().forEach(script -> {
            if (!script.trimmedName().contains(searchTerm)) return;
            JPanel display = script.createDisplay(mcreator);

            display.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        if (selectedScript.get() == script) {
                            selectedScript.set(null);
                        } else {
                            selectedScript.set(script);
                        }
                        refreshScriptsDisplay(mcreator);
                    }
                }
            });

            if (selectedScript.get() == script) display.setBackground(new Color(0.4f, 0.4f, 1));
            scriptsArea.add(display);
        });

        if (scriptsManager.getCachedScripts().isEmpty()) {
            scriptsArea.add(new JLabel("No scripts yet! Click \"New Script\" above to make your first script."));
        }

        scriptsArea.revalidate();
        scriptsArea.repaint();
    }

    @Override
    public void reloadElements() {
        scriptsManager.reloadScripts();
        refreshScriptsDisplay(workspacePanel.getMCreator());
    }

    @Override
    public void refilterElements() {
        searchTerm = workspacePanel.getSearchTerm();
        reloadElements();
    }
}
