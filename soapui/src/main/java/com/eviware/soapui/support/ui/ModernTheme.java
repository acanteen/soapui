/*
 * SoapUI, Copyright (C) 2004-2022 SmartBear Software
 *
 * Licensed under the EUPL, Version 1.1 or - as soon as they will be approved by the European Commission - subsequent
 * versions of the EUPL (the "Licence");
 * You may not use this work except in compliance with the Licence.
 * You may obtain a copy of the Licence at:
 *
 * http://ec.europa.eu/idabc/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the Licence is
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the Licence for the specific language governing permissions and limitations under the Licence.
 */

package com.eviware.soapui.support.ui;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLaf;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.prefs.Preferences;

/**
 * Centralized modern design system and theme manager for SoapUI.
 */
public final class ModernTheme {
    public enum ThemeMode {
        DARK("Dark"),
        LIGHT("Light");

        private final String displayName;

        ThemeMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private static final String PREF_THEME_KEY = "soapui.modern.theme.v3";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ModernTheme.class);

    public static final Color ACCENT_BLUE = new Color(53, 116, 240);
    public static final Color ACCENT_BLUE_HOVER = new Color(70, 130, 245);

    private static ThemeMode currentMode = loadSavedTheme();

    private ModernTheme() {
    }

    private static ThemeMode loadSavedTheme() {
        String saved = PREFS.get(PREF_THEME_KEY, ThemeMode.DARK.name());
        try {
            return ThemeMode.valueOf(saved);
        } catch (IllegalArgumentException e) {
            return ThemeMode.DARK;
        }
    }

    public static ThemeMode getCurrentMode() {
        return currentMode;
    }

    public static boolean isDark() {
        return currentMode == ThemeMode.DARK;
    }

    public static void init() {
        applyTheme(currentMode, false);
    }

    public static void applyTheme(ThemeMode mode) {
        applyTheme(mode, true);
    }

    private static void applyTheme(ThemeMode mode, boolean updateExistingUi) {
        currentMode = mode;
        PREFS.put(PREF_THEME_KEY, mode.name());

        if (mode == ThemeMode.DARK) {
            FlatDarculaLaf.setup();
        } else {
            FlatIntelliJLaf.setup();
        }

        applySharedDesignTokens();

        if (updateExistingUi) {
            FlatLaf.updateUI();
        }
    }

    public static void refreshOpenEditors(Component root) {
        if (root == null) {
            return;
        }
        if (root instanceof RSyntaxTextArea) {
            styleCodeEditor((RSyntaxTextArea) root);
        } else if (root instanceof RTextScrollPane) {
            styleCodeScrollPane((RTextScrollPane) root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                refreshOpenEditors(child);
            }
        }
    }

    private static void applySharedDesignTokens() {
        UIManager.put("Button.arc", 8);
        UIManager.put("Component.arc", 8);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("CheckBox.arc", 4);
        UIManager.put("ProgressBar.arc", 999);

        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.focusColor", ACCENT_BLUE);

        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));

        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("TabbedPane.tabType", "underlined");
        UIManager.put("TabbedPane.underlineColor", ACCENT_BLUE);
        UIManager.put("TabbedPane.tabHeight", 30);

        UIManager.put("SplitPane.dividerSize", 5);
        UIManager.put("TitlePane.unifiedBackground", true);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.rowHeight", 26);
        UIManager.put("Tree.rowHeight", 24);
        UIManager.put("Tree.showDefaultIcons", true);

        Font uiFont = pickUiFont();
        if (uiFont != null) {
            UIManager.put("defaultFont", uiFont);
        }
    }

    public static Color getCanvasBackground() {
        return isDark() ? new Color(30, 31, 34) : new Color(240, 242, 245);
    }

    public static Color getEditorBackground() {
        return isDark() ? new Color(30, 31, 34) : Color.WHITE;
    }

    public static Color getEditorForeground() {
        return isDark() ? new Color(223, 225, 229) : new Color(30, 31, 34);
    }

    public static Color getMethodColor(String method) {
        if (method == null) {
            return isDark() ? new Color(156, 163, 175) : new Color(75, 85, 99);
        }
        switch (method.toUpperCase()) {
            case "GET":
                return isDark() ? new Color(74, 222, 128) : new Color(15, 157, 88);
            case "POST":
                return isDark() ? new Color(251, 191, 36) : new Color(217, 119, 6);
            case "PUT":
                return isDark() ? new Color(96, 165, 250) : new Color(37, 99, 235);
            case "DELETE":
                return isDark() ? new Color(248, 113, 113) : new Color(220, 38, 38);
            case "PATCH":
                return isDark() ? new Color(192, 132, 252) : new Color(124, 58, 237);
            default:
                return isDark() ? new Color(156, 163, 175) : new Color(75, 85, 99);
        }
    }

    public static void styleCodeEditor(RSyntaxTextArea editor) {
        if (editor == null) {
            return;
        }
        editor.setFont(pickCodeFont());
        editor.setCodeFoldingEnabled(true);
        editor.setAntiAliasingEnabled(true);
        editor.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        SyntaxScheme scheme = editor.getSyntaxScheme();
        if (isDark()) {
            Color bg = new Color(30, 31, 34);
            Color fg = new Color(223, 225, 229);
            editor.setBackground(bg);
            editor.setForeground(fg);
            editor.setCaretColor(fg);
            editor.setCurrentLineHighlightColor(new Color(43, 45, 48));
            editor.setSelectionColor(new Color(33, 66, 131));
            editor.setMatchedBracketBGColor(new Color(59, 81, 77));
            editor.setMatchedBracketBorderColor(new Color(100, 140, 130));

            if (scheme != null) {
                scheme.getStyle(TokenTypes.LITERAL_STRING_DOUBLE_QUOTE).foreground = new Color(106, 171, 115);
                scheme.getStyle(TokenTypes.LITERAL_CHAR).foreground = new Color(106, 171, 115);
                scheme.getStyle(TokenTypes.LITERAL_NUMBER_DECIMAL_INT).foreground = new Color(42, 172, 184);
                scheme.getStyle(TokenTypes.LITERAL_NUMBER_FLOAT).foreground = new Color(42, 172, 184);
                scheme.getStyle(TokenTypes.LITERAL_BOOLEAN).foreground = new Color(207, 142, 109);
                scheme.getStyle(TokenTypes.RESERVED_WORD).foreground = new Color(207, 142, 109);
                scheme.getStyle(TokenTypes.MARKUP_TAG_NAME).foreground = new Color(213, 183, 120);
                scheme.getStyle(TokenTypes.MARKUP_TAG_ATTRIBUTE).foreground = new Color(186, 186, 186);
                scheme.getStyle(TokenTypes.MARKUP_TAG_ATTRIBUTE_VALUE).foreground = new Color(106, 171, 115);
                scheme.getStyle(TokenTypes.SEPARATOR).foreground = new Color(188, 190, 196);
                scheme.getStyle(TokenTypes.IDENTIFIER).foreground = new Color(199, 125, 187);
                scheme.getStyle(TokenTypes.COMMENT_EOL).foreground = new Color(122, 126, 133);
                scheme.getStyle(TokenTypes.COMMENT_MULTILINE).foreground = new Color(122, 126, 133);
            }
        } else {
            Color bg = Color.WHITE;
            Color fg = new Color(30, 31, 34);
            editor.setBackground(bg);
            editor.setForeground(fg);
            editor.setCaretColor(fg);
            editor.setCurrentLineHighlightColor(new Color(245, 247, 250));
            editor.setSelectionColor(new Color(212, 226, 255));
        }
    }

    public static void styleCodeScrollPane(RTextScrollPane scrollPane) {
        if (scrollPane == null) {
            return;
        }
        Gutter gutter = scrollPane.getGutter();
        if (gutter != null) {
            if (isDark()) {
                gutter.setBackground(new Color(38, 40, 44));
                gutter.setBorderColor(new Color(57, 59, 64));
                gutter.setLineNumberColor(new Color(110, 115, 122));
                gutter.setFoldIndicatorForeground(new Color(140, 145, 154));
                gutter.setFoldBackground(new Color(38, 40, 44));
            } else {
                gutter.setBackground(new Color(247, 248, 250));
                gutter.setBorderColor(new Color(223, 225, 229));
                gutter.setLineNumberColor(new Color(140, 145, 154));
                gutter.setFoldIndicatorForeground(new Color(110, 115, 122));
                gutter.setFoldBackground(new Color(247, 248, 250));
            }
        }
    }

    private static Font pickUiFont() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : new String[]{"Segoe UI", "Inter", "SF Pro Text", "SansSerif"}) {
            if (available.contains(candidate)) {
                return new Font(candidate, Font.PLAIN, 13);
            }
        }
        return null;
    }

    private static Font pickCodeFont() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : new String[]{"JetBrains Mono", "Cascadia Code", "Consolas", "Monospaced"}) {
            if (available.contains(candidate)) {
                return new Font(candidate, Font.PLAIN, 13);
            }
        }
        return new Font(Font.MONOSPACED, Font.PLAIN, 13);
    }
}
