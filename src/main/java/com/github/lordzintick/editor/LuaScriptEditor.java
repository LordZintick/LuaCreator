package com.github.lordzintick.editor;

import com.github.lordzintick.lua.LuaScript;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;

import javax.swing.text.BadLocationException;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

public class LuaScriptEditor extends RSyntaxTextArea {

    public LuaScriptEditor(LuaScript script) {
        super(24, 80);

        setBracketMatchingEnabled(true);
        setCodeFoldingEnabled(true);
        setCloseCurlyBraces(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));

        if (hasDarkTheme()) {
            try (InputStream in = RSyntaxTextArea.class.getResourceAsStream(
                    "/org/fife/ui/rsyntaxtextarea/themes/dark.xml")) {
                Theme theme = Theme.load(in);
                theme.apply(this);
            } catch (IOException _) {}
        }

        setSyntaxEditingStyle("text/mcreator-lua");
        MCreatorLuaTokenMaker.applySyntaxScheme(this);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                if (e.getKeyChar() == '{') {
                    int caret = getCaretPosition();
                    try {
                        if (!getText(caret, 1).equals("}")) {
                            insert("}", caret);
                            setCaretPosition(caret);
                        } else {
                            setCaretPosition(caret + 1);
                        }
                    } catch (BadLocationException _) {}
                }
            }
        });

        setText(script.read());
    }

    private static boolean hasDarkTheme() {
        net.mcreator.ui.laf.themes.Theme current = net.mcreator.ui.laf.themes.Theme.current();
        return current.getID().toLowerCase(Locale.ROOT).contains("dark") ||
                current.getName().toLowerCase(Locale.ROOT).contains("dark") ||
                current.getDescription().toLowerCase(Locale.ROOT).contains("dark");
    }
}
