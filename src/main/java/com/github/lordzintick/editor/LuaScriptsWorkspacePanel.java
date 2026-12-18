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
        reloadButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        renameScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        editScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        runScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        deleteScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        newScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return newScriptButton;
    }

    private void applyLuaEditorToolbar(JPanel editorPanel, LuaScript script) {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        AtomicReference<LuaScript> scriptRef = new AtomicReference<>(script);

        JLabel lastSavedLabel = new JLabel("");
        JButton reloadButton = createReloadButton(scriptRef, lastSavedLabel);
        toolbar.add(reloadButton);

        JButton runScriptButton = createRunScriptButton(scriptRef::get, true);
        toolbar.add(runScriptButton);

        Timer timer = new Timer(100, _ -> {
            long time = System.currentTimeMillis();
            Object lastSaved = editorPanel.getClientProperty("lastSaved");
            if (lastSaved == null) return;
            double diff = ((double) (time - (long) lastSaved) / 1000);

            Object reloadTime = lastSavedLabel.getClientProperty("reload_time");
            if (diff > 0.5 && reloadTime != null && (System.currentTimeMillis() - (long) reloadTime) < 2000) return;

            lastSavedLabel.setText("Last saved: " + String.format("%.1f", diff) + "s ago.");
        });

        toolbar.add(lastSavedLabel);
        timer.start();

        editorPanel.add(toolbar, BorderLayout.NORTH);
    }

    private @NonNull JButton createReloadButton(AtomicReference<LuaScript> scriptRef, JLabel lastSavedLabel) {
        JButton reloadButton = new JButton("Reload Script From File", new ImageIcon(reloadImg));
        reloadButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    long time = scriptRef.get().reloadScript(mcreator, scriptsManager);
                    scriptRef.set(scriptsManager.getScript(scriptRef.get().name()).get());
                    lastSavedLabel.setText("Reload complete in " + time + "ms.");
                    lastSavedLabel.putClientProperty("reload_time", System.currentTimeMillis());
                }
            }
        });
        reloadButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return reloadButton;
    }

    public void openLuaEditorTab(MCreator mcreator, LuaScript script) {
        SwingUtilities.invokeLater(() -> {
            JPanel editorPanel = new JPanel(new BorderLayout());
            editorPanel.setOpaque(false);

            LuaScriptEditor textArea = new LuaScriptEditor(script);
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
                    		"Rename Elements" -- This is the title of the dialog box.
                    )
                    local nameTemplate = mcreator:openInputDialog( -- Here's another example.
                    		"Input the new name for items; use ${name} for the old name:",
                    		"Rename Elements"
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
        TEMPLATES.put("Example: Complex Input", """
                function run()
                       local results = mcreator:openComplexInputDialog( -- This opens a custom input dialog.
                       		"Complex Input Demo", -- This is the title of the window.
                       		{ -- This is a table of elements
                       			{ -- Input elements can be defined as subtables
                       				type = "label", -- All elements require a "type" field for their type. Types are listed below.
                       				text = "This is an example of complex input dialogs!" -- Other fields are defined based on the type.
                       			},
                       			"", -- This creates a line break.
                       			"text_input" -- Some types don't require other parameters and can just be defined as a string.
                
                       			-- There are many types of UI elements you can use:
                       			-- An empty string or invalid type creates a separator.
                       			-- "label" makes a text label. "text" defines the text shown.
                       			-- "text_input" makes a text input field. "text" (optional) defines the starting text.
                       			-- "number" makes a number selector spinner box.\s
                       			--   -  "min" (optional) defines the minimum value.
                       			--   -  "max" (optional) defines the maximum value.
                       			--   -  "value" (optional) defines the starting value.
                       			--   -  "step" (optional) defines the step amount.
                       			-- "creative_tabs" makes a creative tab list selector.
                       			-- "item" or "block" makes a item/block selector, respectively.
                       			-- More will be added in the future, so this is just a few of the input types.
                       		}
                       )
                       if #results == 0 then return end -- If the user pressed cancel or closed the dialog, results is empty, but it is never nil.
                
                   	-- The function returns a list of all values input by the user, skipping labels and separators.
                   	mcreator:showMessage("You inputted: " .. results[1], "Complex Input Demo", "info") -- This shows a dialog.
                   end
                """);
        TEMPLATES.put("Demo: Tool Pack Creator", """
                -- DEMO PROGRAM: Tool Pack Generator
                -- DESCRIPTION: A demo program for LuaCreator that creates a tool pack, exactly like the native tool.
                -- AUTHOR: LordZintick
                
                -- Prompts the user for all the input.
                local function prompt()
                	return mcreator:openComplexInputDialog("Tool Pack Maker", {
                		{type = "label", text = "Tool Pack Name: "},
                		"text_input", "",
                		{type = "label", text = "Base Item: "},
                		"item", "",
                		{type = "label", text = "Tool Pack Color: "},
                		"color", "",
                		{type = "label", text = "Tool Pack Power: "},
                		{type = "number", value = 1, step = 0.1}, "",
                		{type = "label", text = "Tool Creative Tabs: "},
                		"creative_tabs"
                	})
                end
                
                -- Creates a new tool texture.
                local function makeTexture(color, head, id)
                	return mcreator:createTexture("item", id, {
                		layers = {
                			{
                				template = "stick"
                			},\s
                			{
                				template = "tool_" .. head,
                				color = color
                			}
                		}
                	})
                end
                
                -- Retrieves a list of strings for the items in the recipe of a certain tool type and their locations.
                local function getRecipeForTool(type, material)
                	local normalized = string.lower(type)
                	if normalized == "pickaxe" then
                		return {
                			material, material, material,
                			"", "Items.STICK", "",
                			"", "Items.STICK", ""
                		}
                	end
                
                	if normalized == "axe" then
                		return {
                			material, material, "",
                			material, "Items.STICK", "",
                			"", "Items.STICK", ""
                		}
                	end
                
                	if normalized == "shovel" then
                		return {
                			"", material, "",
                			"", "Items.STICK", "",
                			"", "Items.STICK", ""
                		}
                	end
                
                	if normalized == "sword" then
                		return {
                			"", material, "",
                			"", material, "",
                			"", "Items.STICK", ""
                		}
                	end
                
                	if normalized == "hoe" then
                		return {
                			material, material, "",
                			"", "Items.STICK", "",
                			"", "Items.STICK", ""
                		}
                	end
                end
                
                -- Creates a new tool recipe by tool type.
                local function makeRecipe(name, type, material)
                	local elemName = string.gsub(name, " ", "") .. type .. "Recipe"
                
                	return mcreator:addElement("recipe", elemName, {
                		override = true,
                
                		recipeType = "Crafting",
                		group = string.lower(name),
                		unlockingItems = {material},
                		craftingBookCategory = "EQUIPMENT",
                		recipeSlots = getRecipeForTool(type, material),
                		recipeReturnStack = "CUSTOM:" .. string.gsub(name, " ", "") .. type
                	})
                end
                
                -- Tables of attack damage and speed values for different tool types.
                local attackDamage = {
                	pickaxe = 4,
                	axe = 9,
                	shovel = 2.25,
                	hoe = 1,
                	sword = 6
                }
                local attackSpeed = {
                	pickaxe = 1.2,
                	axe = 0.9,
                	shovel = 1,
                	hoe = 3,
                	sword = 1.6
                }
                
                -- Creates a new tool by type.
                local function makeTool(name, id, type, power, tabs)
                	local normalizedType = string.lower(type)
                	local elemName = string.gsub(name, " ", "") .. type
                	local dmg = attackDamage[normalizedType]
                	local speed = attackSpeed[normalizedType]
                	local toolType = type
                	if toolType == "Shovel" then toolType = "Spade" end
                
                	return mcreator:addElement("tool", elemName, {
                		override = true,
                
                		name = name .. " " .. type,
                		toolType = toolType,
                		texture = id .. "_" .. normalizedType,
                		creativeTabs = tabs,
                
                		efficiency = power * 6,
                		attackSpeed = speed,
                		damageVsEntity = dmg,
                		usageCount = power * 250,
                		blockDropsTier = "IRON"
                	})
                end
                
                -- The entrypoint of the program.
                function run()
                	-- Prompt the user
                    	local config = prompt()
                    	-- Verify that all input was entered before continuing.
                	if #config < 4 then return end
                
                	-- Retrieve config entries.
                	local name = config[1]
                	local base = config[2]
                	local color = config[3]
                	local power = config[4]
                	local tabs = config[5]
                	-- Create the lowercase ID with spaces replaced by underscores.
                	local id = string.gsub(string.lower(name), " ", "_")
                
                	-- First, make the textures.
                	local textures = {
                		makeTexture(color, "pickaxe", id .. "_pickaxe"),
                		makeTexture(color, "axe", id .. "_axe"),
                		makeTexture(color, "shovel_top", id .. "_shovel"),
                		makeTexture(color, "hoe", id .. "_hoe"),
                		makeTexture(color, "sword", id .. "_sword")
                	}
                
                	-- Next, make the tools.
                	local tools = {
                		makeTool(name, id, "Pickaxe", power, tabs),
                		makeTool(name, id, "Axe", power, tabs),
                		makeTool(name, id, "Shovel", power, tabs),
                		makeTool(name, id, "Sword", power, tabs),
                		makeTool(name, id, "Hoe", power, tabs),
                	}
                
                	-- Finally, make the recipes.
                	local recipes = {
                		makeRecipe(name, "Pickaxe", base),
                		makeRecipe(name, "Axe", base),
                		makeRecipe(name, "Shovel", base),
                		makeRecipe(name, "Sword", base),
                		makeRecipe(name, "Hoe", base)
                	}
                
                	-- And now, print back to the user that we finished.
                	mcreator:showMessage("Tool pack creation complete! Created " .. #textures .. " textures, " .. #tools .. " elements, and " .. #recipes .. " recipes.", "Tool Pack Created", "info")
                end
                """);
    }
}
