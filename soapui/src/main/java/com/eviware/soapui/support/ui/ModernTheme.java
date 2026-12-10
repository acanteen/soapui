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

import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.xml.SoapUITokenMakers;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.fonts.jetbrains_mono.FlatJetBrainsMonoFont;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxView;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Insets;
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

    /**
     * Font family used for code and payload editors. JetBrains Mono ships with SoapUI (flatlaf-fonts-jetbrains-mono),
     * so editors look the same on macOS, Windows and Linux.
     */
    public static final String CODE_FONT_FAMILY = FlatJetBrainsMonoFont.FAMILY;
    public static final int DEFAULT_CODE_FONT_SIZE = 13;

    private static volatile boolean codeFontInstalled;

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

    /**
     * Sets the macOS system properties that must be in place before the first window is created. Call it at the very
     * start of main(). Does nothing on other platforms.
     */
    public static void initPlatformProperties() {
        if (!UISupport.isMac()) {
            return;
        }
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "SoapUI");
        System.setProperty("com.apple.mrj.application.apple.menu.about.name", "SoapUI");
    }

    /**
     * Gives the main window a modern frame. On macOS the title bar takes the theme's background colour, so a dark
     * theme no longer sits under a light system title bar; the title text is hidden because macOS would draw it in
     * the system appearance colour. On Windows 10/11 FlatLaf already draws its own title bar with the menu bar
     * embedded in it.
     */
    public static void decorateMainWindow(JFrame frame) {
        if (frame == null || !UISupport.isMac()) {
            return;
        }
        frame.getRootPane().putClientProperty("apple.awt.transparentTitleBar", true);
        frame.getRootPane().putClientProperty("apple.awt.windowTitleVisible", false);
    }

    /**
     * Registers the bundled JetBrains Mono font with the JVM, once.
     */
    public static void ensureCodeFontInstalled() {
        if (codeFontInstalled) {
            return;
        }
        synchronized (ModernTheme.class) {
            if (!codeFontInstalled) {
                try {
                    FlatJetBrainsMonoFont.install();
                } catch (Throwable e) {
                    // headless or font registration not possible; editors fall back to Monospaced
                }
                codeFontInstalled = true;
            }
        }
    }

    /**
     * Default font for code and payload editors, used when the user has not picked an editor font in Preferences.
     */
    public static Font getDefaultCodeFont(int size) {
        ensureCodeFontInstalled();
        Font font = new Font(CODE_FONT_FAMILY, Font.PLAIN, size);
        if (!CODE_FONT_FAMILY.equals(font.getFamily())) {
            return new Font(Font.MONOSPACED, Font.PLAIN, size);
        }
        return font;
    }

    public static void applyTheme(ThemeMode mode) {
        applyTheme(mode, true);
    }

    private static void applyTheme(ThemeMode mode, boolean updateExistingUi) {
        currentMode = mode;
        PREFS.put(PREF_THEME_KEY, mode.name());

        ensureCodeFontInstalled();
        SoapUITokenMakers.install();
        if (UISupport.isMac()) {
            if (mode == ThemeMode.DARK) {
                FlatMacDarkLaf.setup();
            } else {
                FlatMacLightLaf.setup();
            }
        } else if (mode == ThemeMode.DARK) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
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
        UIManager.put("TitlePane.menuBarEmbedded", true);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.rowHeight", 26);
        UIManager.put("Tree.rowHeight", 24);
        UIManager.put("Tree.showDefaultIcons", true);
        // No "defaultFont" override: FlatLaf already uses the platform font (the macOS system font, Segoe UI on
        // Windows, the desktop font on Linux). Picking a font family here used to land on the generic SansSerif.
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
        editor.setFont(UISupport.getEditorFont());
        if (editor.getDocument().getLength() < LargeDocumentSyntaxView.LARGE_DOCUMENT_THRESHOLD) {
            // large documents keep folding off unless the user turned it on (see SyntaxEditorUtil)
            editor.setCodeFoldingEnabled(true);
        }
        editor.setAntiAliasingEnabled(true);
        editor.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        boolean dark = isDark();
        Color fg = dark ? new Color(223, 225, 229) : new Color(30, 31, 34);
        editor.setBackground(dark ? new Color(30, 31, 34) : Color.WHITE);
        editor.setForeground(fg);
        editor.setCaretColor(fg);
        editor.setCurrentLineHighlightColor(dark ? new Color(43, 45, 48) : new Color(245, 247, 250));
        editor.setSelectionColor(dark ? new Color(33, 66, 131) : new Color(212, 226, 255));
        editor.setMatchedBracketBGColor(dark ? new Color(59, 81, 77) : new Color(219, 234, 254));
        editor.setMatchedBracketBorderColor(dark ? new Color(100, 140, 130) : new Color(147, 197, 253));

        SyntaxScheme scheme = editor.getSyntaxScheme();
        if (scheme != null) {
            // every token gets a colour in both palettes, so switching themes never leaves the other theme's colours
            Object[][] palette = dark ? DARK_SYNTAX_PALETTE : LIGHT_SYNTAX_PALETTE;
            for (Object[] entry : palette) {
                Style style = scheme.getStyle((Integer) entry[0]);
                if (style != null) {
                    style.foreground = (Color) entry[1];
                }
            }
            editor.setSyntaxScheme(scheme);
        }
    }

    // Syntax colours follow VS Code's default themes (Dark+ and Light+), which most developers know:
    // names (JSON keys, XML attributes) and string values have their own colours, tags another, and text between
    // XML tags stays in the normal text colour so it never looks like an attribute value.
    private static final Color DARK_TEXT = new Color(223, 225, 229);
    private static final Color DARK_STRING = new Color(0xCE, 0x91, 0x78);
    private static final Color DARK_NAME = new Color(0x9C, 0xDC, 0xFE);
    private static final Color DARK_KEYWORD = new Color(0x56, 0x9C, 0xD6);
    private static final Color DARK_NUMBER = new Color(0xB5, 0xCE, 0xA8);
    private static final Color DARK_PUNCTUATION = new Color(0x80, 0x80, 0x80);
    private static final Color DARK_COMMENT = new Color(0x6A, 0x99, 0x55);

    private static final Object[][] DARK_SYNTAX_PALETTE = {
            {TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, DARK_STRING},
            {TokenTypes.LITERAL_CHAR, DARK_STRING},
            {TokenTypes.LITERAL_NUMBER_DECIMAL_INT, DARK_NUMBER},
            {TokenTypes.LITERAL_NUMBER_FLOAT, DARK_NUMBER},
            {TokenTypes.LITERAL_NUMBER_HEXADECIMAL, DARK_NUMBER},
            {TokenTypes.LITERAL_BOOLEAN, DARK_KEYWORD},
            {TokenTypes.RESERVED_WORD, DARK_KEYWORD},
            {TokenTypes.RESERVED_WORD_2, DARK_KEYWORD},
            {TokenTypes.SEPARATOR, DARK_TEXT},
            {TokenTypes.OPERATOR, DARK_TEXT},
            {TokenTypes.IDENTIFIER, DARK_TEXT},
            {SoapUITokenMakers.JSON_KEY, DARK_NAME},
            {TokenTypes.COMMENT_EOL, DARK_COMMENT},
            {TokenTypes.COMMENT_MULTILINE, DARK_COMMENT},
            {TokenTypes.MARKUP_TAG_NAME, DARK_KEYWORD},
            {TokenTypes.MARKUP_TAG_DELIMITER, DARK_PUNCTUATION},
            {TokenTypes.MARKUP_TAG_ATTRIBUTE, DARK_NAME},
            {TokenTypes.MARKUP_TAG_ATTRIBUTE_VALUE, DARK_STRING},
            {TokenTypes.MARKUP_COMMENT, DARK_COMMENT},
            {TokenTypes.MARKUP_CDATA, DARK_STRING},
            {TokenTypes.MARKUP_CDATA_DELIMITER, DARK_PUNCTUATION},
            {TokenTypes.MARKUP_PROCESSING_INSTRUCTION, DARK_PUNCTUATION},
            {TokenTypes.MARKUP_DTD, DARK_PUNCTUATION},
            {TokenTypes.MARKUP_ENTITY_REFERENCE, DARK_KEYWORD},
    };

    private static final Color LIGHT_TEXT = new Color(30, 31, 34);
    private static final Color LIGHT_STRING = new Color(0xA3, 0x15, 0x15);
    private static final Color LIGHT_TAG = new Color(0x80, 0x00, 0x00);
    private static final Color LIGHT_ATTRIBUTE = new Color(0xE5, 0x00, 0x00);
    private static final Color LIGHT_ATTRIBUTE_VALUE = new Color(0x00, 0x00, 0xFF);
    private static final Color LIGHT_JSON_KEY = new Color(0x04, 0x51, 0xA5);
    private static final Color LIGHT_KEYWORD = new Color(0x00, 0x00, 0xFF);
    private static final Color LIGHT_NUMBER = new Color(0x09, 0x86, 0x58);
    private static final Color LIGHT_COMMENT = new Color(0x00, 0x80, 0x00);

    private static final Object[][] LIGHT_SYNTAX_PALETTE = {
            {TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, LIGHT_STRING},
            {TokenTypes.LITERAL_CHAR, LIGHT_STRING},
            {TokenTypes.LITERAL_NUMBER_DECIMAL_INT, LIGHT_NUMBER},
            {TokenTypes.LITERAL_NUMBER_FLOAT, LIGHT_NUMBER},
            {TokenTypes.LITERAL_NUMBER_HEXADECIMAL, LIGHT_NUMBER},
            {TokenTypes.LITERAL_BOOLEAN, LIGHT_KEYWORD},
            {TokenTypes.RESERVED_WORD, LIGHT_KEYWORD},
            {TokenTypes.RESERVED_WORD_2, LIGHT_KEYWORD},
            {TokenTypes.SEPARATOR, LIGHT_TEXT},
            {TokenTypes.OPERATOR, LIGHT_TEXT},
            {TokenTypes.IDENTIFIER, LIGHT_TEXT},
            {SoapUITokenMakers.JSON_KEY, LIGHT_JSON_KEY},
            {TokenTypes.COMMENT_EOL, LIGHT_COMMENT},
            {TokenTypes.COMMENT_MULTILINE, LIGHT_COMMENT},
            {TokenTypes.MARKUP_TAG_NAME, LIGHT_TAG},
            {TokenTypes.MARKUP_TAG_DELIMITER, LIGHT_TAG},
            {TokenTypes.MARKUP_TAG_ATTRIBUTE, LIGHT_ATTRIBUTE},
            {TokenTypes.MARKUP_TAG_ATTRIBUTE_VALUE, LIGHT_ATTRIBUTE_VALUE},
            {TokenTypes.MARKUP_COMMENT, LIGHT_COMMENT},
            {TokenTypes.MARKUP_CDATA, LIGHT_ATTRIBUTE_VALUE},
            {TokenTypes.MARKUP_CDATA_DELIMITER, LIGHT_TAG},
            {TokenTypes.MARKUP_PROCESSING_INSTRUCTION, LIGHT_TAG},
            {TokenTypes.MARKUP_DTD, LIGHT_TAG},
            {TokenTypes.MARKUP_ENTITY_REFERENCE, LIGHT_KEYWORD},
    };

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
}
