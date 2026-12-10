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

package com.eviware.soapui.support.components;

import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.xml.SyntaxEditorUtil;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxView;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.util.function.Consumer;

/**
 * The toolbar shown above every code editor (XML and JSON, requests and responses), so they all offer the same
 * controls: Beautify, Auto-Format, Collapse All, Expand All, Wrap and Copy.
 * <p>
 * What Beautify and Auto-Format do depends on the editor (an editable request body is reformatted, a read-only
 * response only changes what is displayed), so the owning view supplies them. Wrap is turned off for documents of
 * {@link LargeDocumentSyntaxView#LARGE_DOCUMENT_THRESHOLD} characters or more: wrapping lays out every line of the
 * document and freezes the editor for seconds on multi-megabyte content.
 */
public class CodeEditorToolbar {
    private static final String BEAUTIFY_ACTION_KEY = "codeEditorToolbar.beautify";
    private static final String WRAP_TOOLTIP = "Wrap long lines";
    private static final String WRAP_DISABLED_TOOLTIP = "Wrapping is off for large documents: it would freeze the editor";

    private final RSyntaxTextArea editor;
    private final JXToolBar toolbar;
    private final JButton beautifyButton;
    private final JCheckBox autoFormatCheckBox;
    private final JCheckBox wrapCheckBox;
    private Runnable beforeFolding;
    private boolean wrapCheckScheduled;

    /**
     * @param beautify          formats the editor content once
     * @param autoFormat        initial Auto-Format state
     * @param autoFormatChanged called when the user toggles Auto-Format
     * @param autoFormatTooltip what Auto-Format does in this editor
     */
    public CodeEditorToolbar(RSyntaxTextArea editor, final Runnable beautify, boolean autoFormat,
                             final Consumer<Boolean> autoFormatChanged, String autoFormatTooltip) {
        this.editor = editor;
        toolbar = UISupport.createToolbar();

        beautifyButton = new JButton("Beautify");
        beautifyButton.setToolTipText("Format the content (" + (UISupport.isMac() ? "⇧⌘F" : "Alt+F") + ")");
        beautifyButton.setFocusable(false);
        beautifyButton.addActionListener(e -> beautify.run());
        toolbar.addFixed(beautifyButton);
        // the same shortcut runs the same formatting in every editor
        editor.getInputMap(JComponent.WHEN_FOCUSED).put(beautifyKeyStroke(), BEAUTIFY_ACTION_KEY);
        editor.getActionMap().put(BEAUTIFY_ACTION_KEY, new AbstractAction("Beautify") {
            public void actionPerformed(ActionEvent e) {
                beautify.run();
            }
        });

        autoFormatCheckBox = new JCheckBox("Auto-Format", autoFormat);
        autoFormatCheckBox.setToolTipText(autoFormatTooltip);
        autoFormatCheckBox.setOpaque(false);
        autoFormatCheckBox.setFocusable(false);
        autoFormatCheckBox.addActionListener(e -> autoFormatChanged.accept(autoFormatCheckBox.isSelected()));
        toolbar.add(autoFormatCheckBox);

        toolbar.addSeparator();

        JButton collapseAllButton = new JButton("Collapse All");
        collapseAllButton.setToolTipText("Collapse all foldable blocks");
        collapseAllButton.setFocusable(false);
        collapseAllButton.addActionListener(e -> fold(true));
        toolbar.addFixed(collapseAllButton);

        JButton expandAllButton = new JButton("Expand All");
        expandAllButton.setToolTipText("Expand all foldable blocks");
        expandAllButton.setFocusable(false);
        expandAllButton.addActionListener(e -> fold(false));
        toolbar.addFixed(expandAllButton);

        toolbar.addSeparator();

        wrapCheckBox = new JCheckBox("Wrap", editor.getLineWrap());
        wrapCheckBox.setToolTipText(WRAP_TOOLTIP);
        wrapCheckBox.setOpaque(false);
        wrapCheckBox.setFocusable(false);
        wrapCheckBox.addActionListener(e -> {
            editor.setLineWrap(wrapCheckBox.isSelected());
            editor.setWrapStyleWord(wrapCheckBox.isSelected());
        });
        toolbar.add(wrapCheckBox);

        toolbar.addSeparator();

        JButton copyButton = new JButton("Copy");
        copyButton.setToolTipText("Copy the whole content to the clipboard");
        copyButton.setFocusable(false);
        copyButton.addActionListener(e -> {
            String text = editor.getText();
            if (text != null) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
            }
        });
        toolbar.addFixed(copyButton);

        editor.addPropertyChangeListener("lineWrap", e -> updateWrapState());
        editor.addPropertyChangeListener("document", e -> {
            listenTo((javax.swing.text.Document) e.getNewValue());
            updateWrapState();
        });
        listenTo(editor.getDocument());
        updateWrapState();
    }

    /**
     * True if the content has a line break near its start, i.e. it is not minified onto one line. Used to skip
     * re-formatting large documents that are already formatted.
     */
    public static boolean isAlreadyFormatted(String content) {
        int limit = Math.min(content.length(), 4096);
        for (int i = 0; i < limit; i++) {
            if (content.charAt(i) == '\n') {
                return true;
            }
        }
        return false;
    }

    /**
     * Shift+Cmd+F on Mac, Alt+F elsewhere: the keys the XML editor has always used for Format.
     */
    public static KeyStroke beautifyKeyStroke() {
        return UISupport.isMac() ? KeyStroke.getKeyStroke("shift meta F") : KeyStroke.getKeyStroke("alt F");
    }

    public JXToolBar getComponent() {
        return toolbar;
    }

    public JButton getBeautifyButton() {
        return beautifyButton;
    }

    public JCheckBox getAutoFormatCheckBox() {
        return autoFormatCheckBox;
    }

    public JCheckBox getWrapCheckBox() {
        return wrapCheckBox;
    }

    /**
     * Called before Collapse All / Expand All turn folding on, for editors that track folding themselves.
     */
    public void setBeforeFolding(Runnable beforeFolding) {
        this.beforeFolding = beforeFolding;
    }

    private void fold(boolean collapse) {
        if (beforeFolding != null) {
            beforeFolding.run();
        }
        SyntaxEditorUtil.setAllFoldsCollapsed(editor, collapse);
    }

    private void listenTo(javax.swing.text.Document document) {
        if (document == null) {
            return;
        }
        document.addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                scheduleWrapCheck();
            }

            public void removeUpdate(DocumentEvent e) {
                scheduleWrapCheck();
            }

            public void changedUpdate(DocumentEvent e) {
            }
        });
    }

    // coalesces document events (setText is a remove and an insert, typing is one per key)
    private void scheduleWrapCheck() {
        if (wrapCheckScheduled) {
            return;
        }
        wrapCheckScheduled = true;
        SwingUtilities.invokeLater(() -> {
            wrapCheckScheduled = false;
            updateWrapState();
        });
    }

    private void updateWrapState() {
        boolean large = editor.getDocument().getLength() >= LargeDocumentSyntaxView.LARGE_DOCUMENT_THRESHOLD;
        if (large && editor.getLineWrap()) {
            editor.setLineWrap(false);
        }
        wrapCheckBox.setEnabled(!large);
        wrapCheckBox.setSelected(editor.getLineWrap());
        wrapCheckBox.setToolTipText(large ? WRAP_DISABLED_TOOLTIP : WRAP_TOOLTIP);
    }
}
