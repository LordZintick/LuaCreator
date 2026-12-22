package com.github.lordzintick.editor;

import com.github.lordzintick.lua.MCreatorLuaAPI;
import com.github.weisj.jsvg.parser.css.impl.TokenType;
import org.fife.ui.rsyntaxtextarea.*;
import org.fife.ui.rsyntaxtextarea.modes.LuaTokenMaker;

import javax.swing.text.Segment;
import java.awt.*;
import java.util.Arrays;
import java.util.List;

public class MCreatorLuaTokenMaker extends LuaTokenMaker {
    public static final int MCREATOR_KEYWORD = TokenTypes.DEFAULT_NUM_TOKEN_TYPES;
    public static final int MCREATOR_API_FUNC = TokenTypes.DEFAULT_NUM_TOKEN_TYPES + 1;
    public static final int TOTAL_TOKEN_TYPES = TokenTypes.DEFAULT_NUM_TOKEN_TYPES + 2;

    private final TokenMap keywords;

    public MCreatorLuaTokenMaker() {
        this.keywords = new TokenMap(false);

        keywords.put("mcreator", MCREATOR_KEYWORD);
        MCreatorLuaAPI.getAPIFuncNames().forEach(name -> keywords.put(name, MCREATOR_API_FUNC));
    }

    public static void applySyntaxScheme(RSyntaxTextArea textArea) {
        SyntaxScheme scheme = textArea.getSyntaxScheme();
        Style[] expandedStyles = Arrays.copyOf(scheme.getStyles(), TOTAL_TOKEN_TYPES);

        Color mcreatorColor = new Color(140, 142, 251);
        expandedStyles[MCREATOR_KEYWORD] = new Style(mcreatorColor, null, textArea.getFont().deriveFont(Font.BOLD));
        expandedStyles[MCREATOR_API_FUNC] = new Style(mcreatorColor.darker(), null, textArea.getFont().deriveFont(Font.ITALIC));

        scheme.setStyles(expandedStyles);
        textArea.revalidate();
        textArea.repaint();
    }

    @Override
    public void addToken(char[] array, int start, int end, int tokenType, int startOffset, boolean hyperlink) {
        if (tokenType == TokenTypes.IDENTIFIER) {
            int keyword = keywords.get(array, start, end);
            if (keyword != -1) {
                tokenType = keyword;
            }
        }
        super.addToken(array, start, end, tokenType, startOffset, hyperlink);
    }
}
