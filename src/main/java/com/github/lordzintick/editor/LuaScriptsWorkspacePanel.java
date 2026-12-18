package com.github.lordzintick.editor;

import com.github.lordzintick.LuaCreatorPlugin;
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
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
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
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public class LuaScriptsWorkspacePanel extends AbstractWorkspacePanel {
    private static final Logger LOG = LogManager.getLogger("Lua Scripts Dashboard");
    public final ScriptsManager scriptsManager;

    private final JPanel scriptsArea;
    public final JLabel statusLabel;

    private String searchTerm = "";
    private final AtomicReference<LuaScript> selectedScript = new AtomicReference<>();
    private final BufferedImage reloadImg;

    private static final Map<String, String> TEMPLATES = new HashMap<>();

    private final MCreator mcreator;

    public LuaScriptsWorkspacePanel(MCreator mcreator) {
        super(mcreator.getWorkspacePanel());
        this.mcreator = mcreator;
        scriptsManager = new ScriptsManager(mcreator);

        reloadImg = FileUtil.getImageResource("/img/reload.png");

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton reloadButton = createReloadButton();
        toolbar.add(reloadButton);

        toolbar.add(new JSeparator(JSeparator.VERTICAL));

        JButton newScriptButton = createNewScriptButton();
        toolbar.add(newScriptButton);

        JButton editScriptButton = createEditScriptButton();
        toolbar.add(editScriptButton);

        toolbar.add(new JSeparator(SwingConstants.VERTICAL));

        JButton renameScriptButton = createRenameScriptButton();
        toolbar.add(renameScriptButton);

        JButton deleteScriptButton = createDeleteScriptButton();
        toolbar.add(deleteScriptButton);

        toolbar.add(new JSeparator(SwingConstants.VERTICAL));

        JButton runScriptButton = createRunScriptButton(selectedScript::get, false);
        toolbar.add(runScriptButton);

        statusLabel = new JLabel("");
        toolbar.add(statusLabel);

        add(toolbar, BorderLayout.NORTH);


        scriptsArea = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JScrollPane scrollPane = new JScrollPane(scriptsArea);

        add(scrollPane, BorderLayout.CENTER);

        scriptsManager.reloadScripts(false, false);
        refreshScriptsDisplay(mcreator);
    }

    private @NonNull JButton createReloadButton() {
        JButton reloadButton = new JButton("Reload Scripts", new ImageIcon(reloadImg));
        reloadButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    scriptsManager.reloadScripts(true, true);
                }
            }
        });
        return reloadButton;
    }

    public static void setStatus(String status) {
        if (LuaCreatorPlugin.getWorkspacePanel() == null) return;
        LuaCreatorPlugin.getWorkspacePanel().statusLabel.setText(status);
    }

    private @NonNull JButton createRenameScriptButton() {
        JButton renameScriptButton = new JButton("Rename Script", UIRES.get("16px.edit"));
        renameScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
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
                    selectedScript.get().edit(mcreator);
                }
            }
        });
        return editScriptButton;
    }

    private @NonNull JButton createRunScriptButton(Supplier<LuaScript> script, boolean showDetails) {
        JButton runScriptButton = new JButton((showDetails ? "Test" : "Run") + " Script", UIRES.get("16px.runclient"));
        runScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && script.get() != null) {
                    scriptsManager.runScript(script.get(), showDetails);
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

                    int choice = JOptionPane.showConfirmDialog(mcreator,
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

    private void applyLuaEditorToolbar(JPanel editorPanel, LuaScript script) {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton reloadButton = new JButton("Reload Script From File", new ImageIcon(reloadImg));
        reloadButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    script.reloadScript(mcreator, scriptsManager);
                }
            }
        });
        toolbar.add(reloadButton);

        JButton runScriptButton = createRunScriptButton(() -> script, true);
        toolbar.add(runScriptButton);

        JLabel lastSavedLabel = new JLabel("");
        Timer timer = new Timer(250, _ -> {
            long time = System.currentTimeMillis();
            Object lastSaved = editorPanel.getClientProperty("lastSaved");
            if (lastSaved == null) {lastSavedLabel.setText(""); return;}

            lastSavedLabel.setText("Last saved: " + ((time - (long) lastSaved) / 1000) + "s ago.");
        });

        toolbar.add(lastSavedLabel);
        timer.start();

        editorPanel.add(toolbar, BorderLayout.NORTH);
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
                            } else {
                                textArea.setCaretPosition(caret + 1);
                            }
                        } catch (BadLocationException _) {}
                    }
                }
            });

            editorPanel.add(new RTextScrollPane(textArea), BorderLayout.CENTER);
            applyLuaEditorToolbar(editorPanel, script);

            Timer debounce = new Timer(250, _ -> {
                editorPanel.putClientProperty("lastSaved", System.currentTimeMillis());

                String contents = textArea.getText();
                script.write(contents);
            });
            debounce.setRepeats(false);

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
                    script.name(), script.getIcon(),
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
                        LOG.debug("Old selected script: {}", selectedScript.get());
                        if (selectedScript.get() == script) {
                            selectedScript.set(null);
                        } else {
                            selectedScript.set(script);
                        }
                        LOG.debug("New selected script: {}", selectedScript.get());
                        refreshScriptsDisplay(mcreator);
                    }
                }
            });

            if (selectedScript.get() == script) display.setBackground(new Color(0.4f, 0.4f, 1));
            scriptsArea.add(display);
        });

        if (scriptsManager.getCachedScripts().isEmpty()) {
            scriptsArea.setLayout(new BorderLayout());
            scriptsArea.add(new JLabel("No scripts yet! Click \"New Script\" above to make your first script.", SwingConstants.CENTER), BorderLayout.CENTER);
        } else {
            scriptsArea.setLayout(new FlowLayout(FlowLayout.LEFT));
        }

        scriptsArea.revalidate();
        scriptsArea.repaint();
    }

    @Override
    public void reloadElements() {
        scriptsManager.reloadScripts(false, true);
        refreshScriptsDisplay(workspacePanel.getMCreator());
    }

    @Override
    public void refilterElements() {
        searchTerm = workspacePanel.getSearchTerm();
        reloadElements();
    }

    static {
        TEMPLATES.put("Default", """
                                function run()
                                    -- This is run when the script starts.
                                end
                                """);
        TEMPLATES.put("Empty", "");

        TEMPLATES.put("Example: Texture Creation", """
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
        TEMPLATES.put("Example: Element Creation", """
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
        TEMPLATES.put("Example: Edit Elements", """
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
        TEMPLATES.put("Example: Tag Creation", """
                function run()
                    local tagID = mcreator:createTag( -- This defines a new tag.
                    		"items", -- This is the type of tag it is, e.g. "items," "blocks," "entities," etc.
                    		"mod:cool_ingots", -- This is the identifier for the tag. For mod tags, the "mod:" namespace should be used, not your actual mod ID.
                    		{
                			    "CUSTOM:RedIngot", "Items.IRON_INGOT" -- This is a list of elements in the tag. Custom elements are prefixed with CUSTOM:, while vanilla elements use Items. and Blocks. with uppercase underscored names.
                    		}
                    	)
                    mcreator:showMessage("Added new tag: " .. tagID, "info", "Tag Creation Complete") -- This shows a dialog
                end
                """);
        TEMPLATES.put("Example: Input", """
                function run()
                    local pattern = mcreator:openInputDialog( -- This opens an input dialog box. It returns the input the user gave.
                    		"Input the pattern to search for:", -- This is the prompt shown to the user.
                    		"Rename Elements", -- This is the title of the dialog box.
                    		"question" -- This is the type of dialog box; one of: "info" (or "information"), "warn" (or "warning"), "error", "question", or "plain," defaulting to "plain." This is the same in the mcreator:showMessage() function.
                    )
                    local nameTemplate = mcreator:openInputDialog( -- Here's another example.
                    		"Input the new name for items; use ${name} for the old name:",
                    		"Rename Elements",
                    		"question"
                    )
                    if pattern == nil or nameTemplate == nil then return end -- In case they canceled one of them.
                
                    -- Here's an example usage that uses mcreator:editMatching() to rename elements.
                    -- See the Example: Edit Elements template for how this works.
                
                    local edited = mcreator:editMatching(
                		function(info)
                			return string.find(info.name, pattern, 1, true) ~= nil
                		end,
                		function(info)
                			local newName = nameTemplate:gsub("%${name}", (info.name:gsub("%%", "%%%%")))
                			return {
                				name = newName
                			}
                		end
                    )
                
                    mcreator:showMessage("Renamed " .. #edited .. " elements.", "Renaming Complete", "info") -- This shows a dialog box.
                end
                """);
    }
}
