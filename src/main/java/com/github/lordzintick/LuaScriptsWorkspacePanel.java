package com.github.lordzintick;

import com.github.lordzintick.files.LuaScript;
import com.github.lordzintick.files.ScriptsManager;
import com.github.lordzintick.util.FileUtil;
import com.github.lordzintick.util.SingleTextInputPrompt;
import com.github.lordzintick.util.TemplateRenderer;
import com.github.lordzintick.util.Validator;
import freemarker.template.TemplateException;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.MCreatorTabs;
import net.mcreator.ui.init.UIRES;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;
import net.mcreator.ui.workspace.AbstractWorkspacePanel;
import net.mcreator.workspace.Workspace;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.jspecify.annotations.NonNull;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public class LuaScriptsWorkspacePanel extends AbstractWorkspacePanel {
    private final ScriptsManager scriptsManager;

    private final JPanel scriptsArea;
    private final JLabel runningScriptLabel;

    private String searchTerm = "";
    private final AtomicReference<LuaScript> selectedScript = new AtomicReference<>();

    public LuaScriptsWorkspacePanel(AbstractMainWorkspacePanel workspacePanel) {
        super(workspacePanel);
        Workspace workspace = workspacePanel.getMCreator().getWorkspace();

        scriptsManager = new ScriptsManager(workspacePanel.getMCreator());

        JPanel toolbar = new JPanel(new FlowLayout());

        JButton newScriptButton = createNewScriptButton(workspacePanel, workspace);
        toolbar.add(newScriptButton);

        JButton editScriptButton = createEditScriptButton(workspacePanel.getMCreator());
        toolbar.add(editScriptButton);

        JButton deleteScriptButton = createDeleteScriptButton(workspacePanel);
        toolbar.add(deleteScriptButton);

        JButton runScriptButton = createRunScriptButton();
        toolbar.add(runScriptButton);

        JButton stopScriptButton = createStopScriptButton();
        toolbar.add(stopScriptButton);

        runningScriptLabel = new JLabel("No running script");
        toolbar.add(runningScriptLabel);

        add(toolbar, BorderLayout.NORTH);


        scriptsArea = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JScrollPane scrollPane = new JScrollPane(scriptsArea);

        add(scrollPane, BorderLayout.CENTER);


        scriptsManager.addScriptStopListener(_ -> {
            if (!scriptsManager.isRunningScript()) runningScriptLabel.setText("No script running");
        }, ScriptsManager.ScriptStopEvent.Phase.POST);

        scriptsManager.reloadScripts();
        refreshScriptsDisplay(workspacePanel.getMCreator());
    }

    private @NonNull JButton createEditScriptButton(MCreator mcreator) {
        JButton editScriptButton = new JButton("Edit Script");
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

    private @NonNull JButton createRunScriptButton() {
        JButton runScriptButton = new JButton("Run Script");
        runScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && selectedScript.get() != null) {
                    scriptsManager.runScript(selectedScript.get(), workspacePanel.getMCreator());
                    if (scriptsManager.isRunningScript()) runningScriptLabel.setText("Script \"" + scriptsManager.getRunningScript().trimmedName() + "\" is running...");
                }
            }
        });
        return runScriptButton;
    }

    private @NonNull JButton createStopScriptButton() {
        JButton stopScriptButton = new JButton("Stop Running Script");
        stopScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && scriptsManager.isRunningScript()) {
                    scriptsManager.stopRunningScript();
                }
            }
        });
        return stopScriptButton;
    }

    private @NonNull JButton createDeleteScriptButton(AbstractMainWorkspacePanel workspacePanel) {
        JButton deleteScriptButton = new JButton("Delete Script");
        deleteScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    if (selectedScript.get() == null) return;
                    if (scriptsManager.getRunningScript() == selectedScript.get()) {
                        JOptionPane.showMessageDialog(workspacePanel.getMCreator(),
                                "You can't delete the running script! Stop its execution with the \"Stop Running Script\" button first.",
                                "Cannot Delete Script", JOptionPane.QUESTION_MESSAGE);
                        return;
                    }

                    String name = selectedScript.get().name();

                    int choice = JOptionPane.showConfirmDialog(workspacePanel.getMCreator(),
                            "Are you sure you would like to delete \"" + name + "\"? This action may not be reversible!",
                            "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

                    if (choice == JOptionPane.YES_OPTION) {
                        if (!selectedScript.get().delete()) {
                            throw new RuntimeException("Could not delete script!");
                        }
                    }
                }
            }
        });
        return deleteScriptButton;
    }

    private static @NonNull JButton createNewScriptButton(AbstractMainWorkspacePanel workspacePanel, Workspace workspace) {
        JButton newScriptButton = new JButton("New Script");
        newScriptButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    Optional<String> name = SingleTextInputPrompt.show(workspacePanel.getMCreator(), "Create New Lua Script", "Enter the name of the new script: ",
                            Validator.notEmpty(),
                            Validator.simple(text -> FileUtil.getScriptsFolder(workspace).listFiles() == null || Arrays.stream(FileUtil.getScriptsFolder(workspace).listFiles())
                                    .map(File::getName).map(n -> n.replace(".lua", ""))
                                    .noneMatch(text::equals), "This script already exists!"),
                            Validator.matches(Pattern.compile("^[a-z0-9_-]+$"), "Value must only contain lowercase alphanumeric characters, underscores, and hyphens"));
                    if (name.isEmpty()) return;

                    File scriptFile = new File(FileUtil.getScriptsFolder(workspace), name.get() + ".lua");
                    try {
                        if (!scriptFile.createNewFile()) {
                            throw new IOException("Could not create new file!");
                        }
                    } catch (IOException ex) {
                        throw new RuntimeException("An error occurred when creating new script: ", ex);
                    }

                    try (FileWriter writer = new FileWriter(scriptFile)) {
                        writer.write("""
                                function start()
                                    -- This is run when the script starts
                                end
                                
                                function loop()
                                    -- This is run every tick while the script is running
                                end
                                
                                function stop()
                                    -- This is run when the script is stopped by the user or finishes execution
                                end
                                """);
                    } catch (IOException ex) {
                        throw new RuntimeException("An error occurred when creating new script: ", ex);
                    }
                }
            }
        });
        return newScriptButton;
    }

    public static void openLuaEditorTab(MCreator mcreator, LuaScript script) {
        SwingUtilities.invokeLater(() -> {
            JPanel editorPanel = new JPanel(new BorderLayout());
            editorPanel.setOpaque(false);

            RSyntaxTextArea textArea = new RSyntaxTextArea(24, 80);
            textArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_LUA);
            textArea.setCodeFoldingEnabled(true);
            textArea.setCloseCurlyBraces(true);

            textArea.setText(script.read());

            try (InputStream in = RSyntaxTextArea.class.getResourceAsStream(
                    "/org/fife/ui/rsyntaxtextarea/themes/dark.xml")) {
                Theme theme = Theme.load(in);
                theme.apply(textArea);
            } catch (IOException e) {e.printStackTrace();}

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

    public void close() {
        scriptsManager.stopRunningScript();
    }
}
