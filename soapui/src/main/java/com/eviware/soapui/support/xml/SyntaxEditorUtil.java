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
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either 
 * express or implied. See the Licence for the specific language governing permissions and limitations 
 * under the Licence. 
 */

package com.eviware.soapui.support.xml;

import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.components.IncrementalFindBar;
import com.eviware.soapui.support.ui.ModernTheme;
import com.eviware.soapui.support.xml.actions.EnableLineNumbersAction;
import com.eviware.soapui.support.xml.actions.FormatXmlAction;
import com.eviware.soapui.support.xml.actions.GoToLineAction;
import com.eviware.soapui.support.xml.actions.InsertBase64FileTextAreaAction;
import com.eviware.soapui.support.xml.actions.LoadXmlTextAreaAction;
import com.eviware.soapui.support.xml.actions.SaveXmlTextAreaAction;
import com.eviware.soapui.ui.support.FindAndReplaceDialogView;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxView;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.TokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.folding.Fold;
import org.fife.ui.rsyntaxtextarea.folding.FoldManager;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.mail.internet.ContentType;
import javax.mail.internet.ParseException;
import javax.swing.BorderFactory;
import javax.swing.JPopupMenu;
import javax.swing.JSeparator;
import javax.swing.KeyStroke;
import java.awt.Color;

public class SyntaxEditorUtil {
    static {
        // JSON keys and XML text get their own token types, so they are coloured apart from values and tags
        SoapUITokenMakers.install();
    }

    public static RSyntaxTextArea createDefaultXmlSyntaxTextArea() {
        return createDefaultSyntaxTextArea(SyntaxConstants.SYNTAX_STYLE_XML);
    }

    public static RSyntaxTextArea createDefaultJsonSyntaxTextArea() {
        return createDefaultSyntaxTextArea(SyntaxConstants.SYNTAX_STYLE_JSON);
    }

    /**
     * Collapses or expands all code folds in the given {@link RSyntaxTextArea}.
     */
    /**
     * Call before putting text of the given length into an editor. For documents of
     * {@link LargeDocumentSyntaxView#LARGE_DOCUMENT_THRESHOLD} characters or more, code folding (which re-parses the
     * whole document after every change) and bracket matching (which can scan the whole document when the caret is
     * next to the opening brace) are turned off, and so is line wrapping, so the UI stays responsive. Syntax
     * highlighting stays on.
     */
    public static void applyLargeDocumentSettings(RSyntaxTextArea editor, int length) {
        boolean large = length >= LargeDocumentSyntaxView.LARGE_DOCUMENT_THRESHOLD;
        editor.setBracketMatchingEnabled(!large);
        editor.setCodeFoldingEnabled(!large);
        if (large && editor.getLineWrap()) {
            // wrapping lays out every line: seconds per scroll on multi-megabyte content
            editor.setLineWrap(false);
        }
    }

    public static void setAllFoldsCollapsed(RSyntaxTextArea editor, boolean collapsed) {
        if (editor == null) {
            return;
        }
        if (!editor.isCodeFoldingEnabled()) {
            // folding is off by default for large documents; collapsing or expanding is an explicit request for it
            editor.setCodeFoldingEnabled(true);
        }
        FoldManager foldManager = editor.getFoldManager();
        if (foldManager == null || !foldManager.isCodeFoldingSupportedAndEnabled()) {
            return;
        }
        foldManager.reparse();
        for (int i = 0; i < foldManager.getFoldCount(); i++) {
            setFoldCollapsedRecursive(foldManager.getFold(i), collapsed);
        }
        editor.repaint();
    }

    private static void setFoldCollapsedRecursive(Fold fold, boolean collapsed) {
        if (fold == null) {
            return;
        }
        fold.setCollapsed(collapsed);
        for (int i = 0; i < fold.getChildCount(); i++) {
            setFoldCollapsedRecursive(fold.getChild(i), collapsed);
        }
    }

    public static RSyntaxTextArea createDefaultJavaScriptSyntaxTextArea() {
        return createDefaultSyntaxTextArea(SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT);
    }

    public static RSyntaxTextArea createDefaultSQLSyntaxTextArea() {
        RSyntaxTextArea textArea = new RSyntaxTextArea() {
            protected void configurePopupMenu(javax.swing.JPopupMenu popupMenu) {
                // Suppress superclass behavior
            }
        };
        textArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_SQL);
        return decorateSyntaxArea(textArea);
    }

    public static RSyntaxTextArea decorateSyntaxArea(RSyntaxTextArea textArea) {
        textArea.setFont(UISupport.getEditorFont());
        textArea.setCodeFoldingEnabled(true);
        textArea.setAntiAliasingEnabled(true);
        textArea.setCaretPosition(0);
        ModernTheme.styleCodeEditor(textArea);
        return textArea;
    }

    private static RSyntaxTextArea createDefaultSyntaxTextArea(String type) {
        RSyntaxTextArea textArea = new LargeDocumentSyntaxTextArea();
        textArea.setSyntaxEditingStyle(type);
        return decorateSyntaxArea(textArea);
    }

    public static RSyntaxTextArea addDefaultActions(RSyntaxTextArea editor, RTextScrollPane scrollPane, boolean readOnly) {
        JPopupMenu popupMenu = editor.getPopupMenu();

        SaveXmlTextAreaAction saveXmlTextAreaAction = new SaveXmlTextAreaAction(editor, "Save");
        EnableLineNumbersAction enableLineNumbersAction = new EnableLineNumbersAction(scrollPane, "Toggle Line Numbers");
        GoToLineAction goToLineAction = new GoToLineAction(editor, "Go To Line");

        int cnt = popupMenu.getComponentCount();
        for (int i = cnt - 1; i >= 0; i--) {
            if (popupMenu.getComponent(i) instanceof JSeparator) {
                popupMenu.remove(popupMenu.getComponent(i));
            }
        }
        FormatXmlAction formatXmlAction = null;
        if (!readOnly) {
            formatXmlAction = new FormatXmlAction(editor);
            popupMenu.insert(formatXmlAction, 1);
        }
        // find works in read-only editors too; replace is only offered when the editor is editable
        FindAndReplaceDialogView findAndReplaceDialog = new FindAndReplaceDialogView(editor);
        popupMenu.addSeparator();
        popupMenu.add(findAndReplaceDialog);
        IncrementalFindBar.installShortcuts(editor, findAndReplaceDialog);
        popupMenu.addSeparator();
        popupMenu.add(goToLineAction);
        popupMenu.add(enableLineNumbersAction);
        popupMenu.addSeparator();
        popupMenu.add(saveXmlTextAreaAction);

        LoadXmlTextAreaAction loadXmlTextAreaAction = null;
        if (!readOnly) {
            loadXmlTextAreaAction = new LoadXmlTextAreaAction(editor, "Load");
            popupMenu.add(loadXmlTextAreaAction);
            popupMenu.add(new InsertBase64FileTextAreaAction(editor, "Insert File as Base64"));
        }

        if (UISupport.isMac()) {
            editor.getInputMap().put(KeyStroke.getKeyStroke("meta S"), saveXmlTextAreaAction);
            editor.getInputMap().put(KeyStroke.getKeyStroke("control L"), enableLineNumbersAction);
            editor.getInputMap().put(KeyStroke.getKeyStroke("control G"), goToLineAction);
            if (!readOnly) {
                editor.getInputMap().put(KeyStroke.getKeyStroke("shift meta F"), formatXmlAction);
                editor.getInputMap().put(KeyStroke.getKeyStroke("meta L"), loadXmlTextAreaAction);
            }
        } else {
            editor.getInputMap().put(KeyStroke.getKeyStroke("ctrl S"), saveXmlTextAreaAction);
            editor.getInputMap().put(KeyStroke.getKeyStroke("alt L"), enableLineNumbersAction);
            editor.getInputMap().put(KeyStroke.getKeyStroke("control G"), goToLineAction);
            if (!readOnly) {
                editor.getInputMap().put(KeyStroke.getKeyStroke("alt F"), formatXmlAction);
                editor.getInputMap().put(KeyStroke.getKeyStroke("ctrl L"), loadXmlTextAreaAction);
            }
        }
        return editor;
    }

    public static void setMediaType(RSyntaxTextArea inputArea, String mediaType) {
        if (mediaType.contains("json")) {
            inputArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JSON);
        } else if (mediaType.contains("xml")) {
            inputArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_XML);
        } else {
            try {
                ContentType contentType = new ContentType(mediaType);
                String subType = contentType.getSubType();
                String textContentType = "text/" + subType.replaceAll(".*\\+", "");
                if (TokenMakerFactory.getDefaultInstance().keySet().contains(textContentType)) {
                    inputArea.setSyntaxEditingStyle(textContentType);
                } else {
                    inputArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_NONE);
                }
            } catch (ParseException e) {
                inputArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_NONE);
            }
        }
        // Force rendering with new style
        inputArea.setText(inputArea.getText());
    }
}
