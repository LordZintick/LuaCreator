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
import net.mcreator.ui.workspace.AbstractWorkspacePanel;
import net.mcreator.workspace.Workspace;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.jspecify.annotations.NonNull;

import javax.swing.*;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.*;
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

        JButton importScriptsButton = createImportScriptsButton();
        toolbar.add(importScriptsButton);

        JButton exportScriptsButton = createExportScriptButton();
        toolbar.add(exportScriptsButton);

        toolbar.add(new JSeparator(SwingConstants.VERTICAL));

        JButton duplicateScriptButton = createDuplicateScriptButton();
        toolbar.add(duplicateScriptButton);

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

        scriptsManager.reloadScripts(LuaCreatorPlugin.getPrefs().showReloadStats.get());
        refreshScriptsDisplay(mcreator);
    }

    private @NonNull JButton createReloadButton() {
        JButton reloadButton = new JButton("Reload Scripts", new ImageIcon(reloadImg));
        reloadButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    scriptsManager.reloadScripts(LuaCreatorPlugin.getPrefs().showReloadStats.get());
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
                            FileUtil.SCRIPT_TEMPLATES.keySet().stream()
                                    .sorted(Comparator.naturalOrder())
                                    .toList(),
                            getScriptNameValidators(mcreator.getWorkspace()), java.util.List.of());

                    if (result.isEmpty()) return;
                    String name = result.get().getLeft();
                    String template = result.get().getRight();
                    String templateData = FileUtil.SCRIPT_TEMPLATES.get(template);
                    if (templateData == null) return;

                    scriptsManager.createNewScript(name, templateData);
                }
            }
        });
        newScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return newScriptButton;
    }

    private @NonNull JButton createDuplicateScriptButton() {
        JButton duplicateScriptButton = new JButton("Duplicate Script", UIRES.get("16px.copyclipboard"));
        duplicateScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
                    scriptsManager.createNewScript(selectedScript.get().trimmedName() + "_copy", selectedScript.get().read());
                }
            }
        });
        duplicateScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return duplicateScriptButton;
    }

    private @NonNull JButton createImportScriptsButton() {
        JButton importScriptsButton = new JButton("Import Scripts", new ImageIcon(FileUtil.getImageResource("img/import_script.png")));
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Import Scripts");
        fileChooser.setMultiSelectionEnabled(true);
        fileChooser.setFileFilter(new FileNameExtensionFilter("Lua Scripts", "lua"));

        importScriptsButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    int result = fileChooser.showDialog(mcreator, "Import");

                    if (result == JFileChooser.APPROVE_OPTION) {
                        File[] scripts = fileChooser.getSelectedFiles();

                        for (File script : scripts) {
                            File imported = FileUtil.getScriptsFolder(mcreator.getWorkspace()).toPath().resolve(script.getName())
                                    .normalize().toAbsolutePath().toFile();

                            if (imported.exists()) {
                                if (JOptionPane.showConfirmDialog(mcreator,
                                        "Script \"" + script.getName() + "\" already exists! Are you sure you want to replace it?",
                                        "Script Import Conflict", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                                    continue;
                                }
                            }

                            try {
                                if (!imported.createNewFile()) continue;
                                try (FileReader reader = new FileReader(script); FileWriter writer = new FileWriter(imported)) {
                                    writer.write(reader.readAllAsString());

                                    reloadElements();
                                }
                            } catch (IOException ex) {
                                throw new RuntimeException("I/O Exception when importing script file:", ex);
                            }
                        }
                    }
                }
            }
        });
        importScriptsButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return importScriptsButton;
    }

    private @NonNull JButton createExportScriptButton() {
        JButton exportScriptButton = new JButton("Export Script", new ImageIcon(FileUtil.getImageResource("img/export_script.png")));
        JFileChooser fileSaver = new JFileChooser();
        fileSaver.setDialogTitle("Export Script");
        fileSaver.setFileFilter(new FileNameExtensionFilter("Lua Scripts", "lua"));

        exportScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
                    int result = fileSaver.showDialog(mcreator, "Export");

                    if (result == JFileChooser.APPROVE_OPTION) {
                        File target = fileSaver.getSelectedFile();

                        if (!target.getName().toLowerCase().endsWith(".lua")) {
                            target = new File(target.getParentFile(), target.getName() + ".lua");
                        }

                        if (target.exists()) {
                            if (JOptionPane.showConfirmDialog(mcreator,
                                    "File \"" + target.getName() + "\" already exists at this location! Are you sure you want to replace it?",
                                    "Script Export Conflict", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                                return;
                            }
                        } else {
                            try {
                                if (!target.createNewFile()) return;
                            } catch (IOException ex) {
                                throw new RuntimeException("I/O Exception when creating new file:", ex);
                            }
                        }

                        try (FileWriter writer = new FileWriter(target)) {
                            writer.write(selectedScript.get().read());

                            JOptionPane.showMessageDialog(mcreator, "Successfully exported \"" + selectedScript.get().name() + "\" to \"" + target.getAbsolutePath() + "\"!",
                                    "Script Export Complete", JOptionPane.INFORMATION_MESSAGE);
                        } catch (IOException ex) {
                            throw new RuntimeException("I/O Exception when writing to file:", ex);
                        }
                    }
                }
            }
        });
        exportScriptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        return exportScriptButton;
    }

    private void applyLuaEditorToolbar(JPanel editorPanel, LuaScript script) {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        AtomicReference<LuaScript> scriptRef = new AtomicReference<>(script);

        JLabel lastSavedLabel = new JLabel("Editing " + script.name());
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
        scriptsManager.reloadScripts(LuaCreatorPlugin.getPrefs().showReloadStats.get());
        refreshScriptsDisplay(workspacePanel.getMCreator());
    }

    @Override
    public void refilterElements() {
        searchTerm = workspacePanel.getSearchTerm();
        reloadElements();
    }
}
