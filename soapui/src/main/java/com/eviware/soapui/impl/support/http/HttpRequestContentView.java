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

package com.eviware.soapui.impl.support.http;

import com.eviware.soapui.impl.rest.panels.request.views.json.actions.FormatJsonAction;
import com.eviware.soapui.impl.rest.panels.resource.RestParamsTable;
import com.eviware.soapui.impl.rest.panels.resource.RestParamsTableModel;
import com.eviware.soapui.impl.rest.support.RestParamProperty;
import com.eviware.soapui.impl.rest.support.handlers.JsonXmlSerializer;
import com.eviware.soapui.impl.support.AbstractHttpRequest;
import com.eviware.soapui.impl.support.panels.AbstractHttpXmlRequestDesktopPanel.HttpRequestDocument;
import com.eviware.soapui.impl.support.panels.AbstractHttpXmlRequestDesktopPanel.HttpRequestMessageEditor;
import com.eviware.soapui.model.iface.Request;
import com.eviware.soapui.support.DocumentListenerAdapter;
import com.eviware.soapui.support.JsonUtil;
import com.eviware.soapui.support.MediaTypeComboBox;
import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.ui.ModernTheme;
import com.eviware.soapui.support.components.JXToolBar;
import com.eviware.soapui.support.editor.views.AbstractXmlEditorView;
import com.eviware.soapui.support.propertyexpansion.PropertyExpansionPopupListener;
import com.eviware.soapui.support.components.CodeEditorToolbar;
import com.eviware.soapui.support.components.IncrementalFindBar;
import com.eviware.soapui.support.xml.SyntaxEditorUtil;
import com.eviware.soapui.support.xml.XmlUtils;
import com.fasterxml.jackson.databind.JsonNode;
import net.sf.json.JSON;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxView;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.Action;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.text.Document;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import static com.eviware.soapui.impl.rest.actions.support.NewRestResourceActionBase.ParamLocation;
import static com.eviware.soapui.support.JsonUtil.seemsToBeJsonContentType;

@SuppressWarnings("unchecked")
public class HttpRequestContentView extends AbstractXmlEditorView<HttpRequestDocument> implements
        PropertyChangeListener {
    private final HttpRequestInterface<?> httpRequest;
    private RSyntaxTextArea contentEditor;
    private RTextScrollPane editorScrollPane;
    private boolean updatingRequest;
    private boolean autoFormatJson = true;
    private CodeEditorToolbar editorToolbar;
    private JComponent panel;
    private JComboBox mediaTypeCombo;
    private JTabbedPane contentTabs;
    private JPanel bodyPanel;
    protected RestParamsTable paramsTable;
    private JCheckBox postQueryCheckBox;

    public HttpRequestContentView(HttpRequestMessageEditor httpRequestMessageEditor, HttpRequestInterface<?> httpRequest) {
        super("Request", httpRequestMessageEditor, HttpRequestContentViewFactory.VIEW_ID);
        this.httpRequest = httpRequest;

        httpRequest.addPropertyChangeListener(this);
    }

    public JComponent getComponent() {
        if (panel == null) {
            buildComponent();
        }

        return panel;
    }

    protected void buildComponent() {
        bodyPanel = new JPanel(new BorderLayout());

        // the editor exists before the toolbars, which act on it
        Component content = buildContent();
        JPanel toolbars = new JPanel(new BorderLayout());
        toolbars.add(buildToolbar(), BorderLayout.NORTH);
        toolbars.add(buildEditorToolbar(), BorderLayout.SOUTH);
        bodyPanel.add(toolbars, BorderLayout.NORTH);
        bodyPanel.add(content, BorderLayout.CENTER);

        paramsTable = buildParamsTable();

        contentTabs = new JTabbedPane();
        contentTabs.addTab("Body", bodyPanel);
        contentTabs.addTab("Params", paramsTable);

        panel = new JPanel(new BorderLayout());
        panel.add(contentTabs, BorderLayout.CENTER);

        fixRequestPanel();
    }

    protected RestParamsTable buildParamsTable() {
        RestParamsTableModel restParamsTableModel = new RestParamsTableModel(httpRequest.getParams()) {
            @Override
            public String getColumnName(int column) {
                return column == 0 ? "Name" : "Value";
            }

            public int getColumnCount() {
                return 2;
            }

            public Object getValueAt(int rowIndex, int columnIndex) {
                RestParamProperty prop = params.getPropertyAt(rowIndex);
                return columnIndex == 0 ? prop.getName() : prop.getValue();
            }

            @Override
            public void setValueAt(Object value, int rowIndex, int columnIndex) {
                RestParamProperty prop = params.getPropertyAt(rowIndex);
                if (columnIndex == 0) {
                    prop.setName(value.toString());
                } else {
                    prop.setValue(value.toString());
                }
            }
        };
        return new RestParamsTable(httpRequest.getParams(), false, restParamsTableModel, ParamLocation.RESOURCE, true, false);
    }

    @Override
    public void release() {
        super.release();
        httpRequest.removePropertyChangeListener(this);
        paramsTable.release();
    }

    public HttpRequestInterface<?> getRestRequest() {
        return httpRequest;
    }

    protected Component buildContent() {
        JPanel contentPanel = new JPanel(new BorderLayout());

        // Add popup!
        contentEditor = SyntaxEditorUtil.createDefaultXmlSyntaxTextArea();
        SyntaxEditorUtil.setMediaType(contentEditor, httpRequest.getMediaType());
        String initialContent = formatIfAutoFormatJson(httpRequest.getRequestContent());
        SyntaxEditorUtil.applyLargeDocumentSettings(contentEditor, initialContent == null ? 0 : initialContent.length());
        contentEditor.setText(initialContent);
        if (contentEditor instanceof LargeDocumentSyntaxTextArea) {
            ((LargeDocumentSyntaxTextArea) contentEditor).addDocumentPastedListener(this::autoFormatAfterPaste);
        }

        contentEditor.getDocument().addDocumentListener(new DocumentListenerAdapter() {

            @Override
            public void update(Document document) {
                if (!updatingRequest) {
                    updatingRequest = true;
                    httpRequest.setRequestContent(getText(document));
                    updatingRequest = false;
                }
            }
        });

        editorScrollPane = new RTextScrollPane(contentEditor);
        editorScrollPane.setFoldIndicatorEnabled(true);
        editorScrollPane.setLineNumbersEnabled(true);
        ModernTheme.styleCodeScrollPane(editorScrollPane);
        contentPanel.add(editorScrollPane);

        PropertyExpansionPopupListener.enable(contentEditor, httpRequest);
        buildPopup(contentEditor.getPopupMenu(), contentEditor);

        // Cmd+F / Ctrl+F opens the incremental find bar; replace is offered while the body is editable
        Action findAction = IncrementalFindBar.createOpenAction(contentEditor, true, "Find / Replace");
        contentEditor.getPopupMenu().addSeparator();
        contentEditor.getPopupMenu().add(findAction);
        IncrementalFindBar.installShortcuts(contentEditor, findAction);

        return contentPanel;
    }

    protected RSyntaxTextArea getContentEditor() {
        return contentEditor;
    }

    protected RTextScrollPane getEditorScrollPane() {
        return editorScrollPane;
    }

    public boolean isAutoFormatJson() {
        return autoFormatJson;
    }

    public void setAutoFormatJson(boolean autoFormatJson) {
        this.autoFormatJson = autoFormatJson;
    }

    /**
     * The toolbar shared by all code editors: Beautify, Auto-Format, Collapse All, Expand All, Wrap, Copy.
     */
    protected Component buildEditorToolbar() {
        editorToolbar = new CodeEditorToolbar(contentEditor, this::beautifyBody, isAutoFormatJson(),
                this::setAutoFormatJson, "Pretty-print JSON and XML pasted into an empty or fully selected body, and JSON bodies when loaded");
        return editorToolbar.getComponent();
    }

    public CodeEditorToolbar getEditorToolbar() {
        return editorToolbar;
    }

    /**
     * Pretty-prints the body if it is JSON (for a JSON media type) or XML.
     */
    protected void beautifyBody() {
        replaceWithFormatted(contentEditor.getText());
    }

    /**
     * With Auto-Format on, a pasted (or dropped) JSON or XML payload is pretty-printed: only when it replaced the
     * whole body or went into an empty one. Typing (including Enter with its auto-indent) or pasting a value into a
     * body never reformats it.
     */
    private void autoFormatAfterPaste() {
        if (!autoFormatJson) {
            return;
        }
        String text = contentEditor.getText();
        if (text != null && text.length() >= LargeDocumentSyntaxView.LARGE_DOCUMENT_THRESHOLD && isAlreadyFormatted(text)) {
            return;
        }
        replaceWithFormatted(text);
    }

    private void replaceWithFormatted(String text) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        String mediaType = httpRequest.getMediaType();
        JsonNode json = mediaType != null && seemsToBeJsonContentType(mediaType) ? JsonUtil.parseJsonDocument(text) : null;
        String formatted = null;
        if (json != null) {
            formatted = JsonUtil.format(json);
        } else if (XmlUtils.seemsToBeXml(text)) {
            try {
                formatted = XmlUtils.prettyPrintXml(text);
            } catch (Exception ignored) {
                // not well-formed: leave it as it is
            }
        }
        if (formatted != null && !formatted.equals(text)) {
            // one undo step back to the text as it was
            contentEditor.beginAtomicEdit();
            try {
                contentEditor.setText(formatted);
            } finally {
                contentEditor.endAtomicEdit();
            }
            contentEditor.setCaretPosition(0);
            if (contentEditor.isCodeFoldingEnabled()) {
                contentEditor.getFoldManager().reparse();
            }
        }
    }

    protected String formatIfAutoFormatJson(String content) {
        if (!autoFormatJson || content == null || content.trim().isEmpty()) {
            return content;
        }
        String mediaType = httpRequest.getMediaType();
        if (mediaType == null || !seemsToBeJsonContentType(mediaType)) {
            return content;
        }
        if (content.length() >= LargeDocumentSyntaxView.LARGE_DOCUMENT_THRESHOLD && isAlreadyFormatted(content)) {
            // re-formatting a large body that already has line breaks only costs time on the UI thread
            return content;
        }
        // Jackson both validates and parses; content that is not a single JSON document (for example with
        // property expansions) is kept as it is
        JsonNode node = JsonUtil.parseJsonDocument(content);
        return node == null ? content : JsonUtil.format(node);
    }

    /**
     * True if the content has a line break near its start, i.e. it is not minified onto one line.
     */
    static boolean isAlreadyFormatted(String content) {
        return CodeEditorToolbar.isAlreadyFormatted(content);
    }

    protected void buildPopup(JPopupMenu inputPopup, RSyntaxTextArea editArea) {
    }

    private void enableBodyComponents() {
        httpRequest.setPostQueryString(httpRequest.hasRequestBody() && httpRequest.isPostQueryString());
        postQueryCheckBox.setSelected(httpRequest.isPostQueryString());
        mediaTypeCombo.setEnabled(httpRequest.hasRequestBody() && !httpRequest.isPostQueryString());
        contentEditor.setEnabled(httpRequest.hasRequestBody() && !httpRequest.isPostQueryString());
        contentEditor.setEditable(httpRequest.hasRequestBody() && !httpRequest.isPostQueryString());
        postQueryCheckBox.setEnabled(httpRequest.hasRequestBody());
    }

    protected Component buildToolbar() {
        JXToolBar toolbar = UISupport.createToolbar();

        addMediaTypeCombo(toolbar);
        toolbar.addSeparator();

        addPostQueryCheckBox(toolbar);

        toolbar.setMinimumSize(new Dimension(50, 20));

        return toolbar;
    }

    protected void addPostQueryCheckBox(JXToolBar toolbar) {
        postQueryCheckBox = new JCheckBox("Post QueryString", httpRequest.isPostQueryString());
        postQueryCheckBox.setToolTipText("Controls if Query-parameters should be put in message body");
        postQueryCheckBox.setOpaque(false);
        postQueryCheckBox.addItemListener(new ItemListener() {
            public void itemStateChanged(ItemEvent e) {
                httpRequest.setPostQueryString(postQueryCheckBox.isSelected());
                enableBodyComponents();
            }
        });

        toolbar.add(postQueryCheckBox);
    }

    protected void addMediaTypeCombo(JXToolBar toolbar) {
        mediaTypeCombo = new MediaTypeComboBox(httpRequest);
        mediaTypeCombo.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                SyntaxEditorUtil.setMediaType(contentEditor, e.getItem().toString());
            }
        });
        mediaTypeCombo.setEnabled(httpRequest.hasRequestBody());
        toolbar.addLabeledFixed("Media Type", mediaTypeCombo);
    }

    protected Object[] getRequestMediaTypes() {
        return MediaTypeComboBox.getMediaTypes();
    }

    public void propertyChange(PropertyChangeEvent evt) {
        if (evt.getPropertyName().equals(AbstractHttpRequest.REQUEST_PROPERTY) && !updatingRequest) {
            updatingRequest = true;
            String requestBodyAsXml = (String) evt.getNewValue();
            String mediaType = (String) mediaTypeCombo.getSelectedItem();
            if (XmlUtils.seemsToBeXml(requestBodyAsXml) &&
                    seemsToBeJsonContentType(mediaType)) {
                JSON jsonObject = new JsonXmlSerializer().read(requestBodyAsXml);
                String json = jsonObject.toString(3, 0);
                SyntaxEditorUtil.applyLargeDocumentSettings(contentEditor, json.length());
                contentEditor.setText(json);
            } else {
                String content = formatIfAutoFormatJson(requestBodyAsXml);
                SyntaxEditorUtil.applyLargeDocumentSettings(contentEditor, content == null ? 0 : content.length());
                contentEditor.setText(content);
            }
            updatingRequest = false;
        } else if (evt.getPropertyName().equals("method")) {
            fixRequestPanel();
        } else if (evt.getPropertyName().equals(Request.MEDIA_TYPE)) {
            mediaTypeCombo.setSelectedItem(evt.getNewValue());
        } else if (evt.getPropertyName().equals(AbstractHttpRequest.ATTACHMENTS_PROPERTY)) {
            mediaTypeCombo.setModel(new DefaultComboBoxModel(getRequestMediaTypes()));
            mediaTypeCombo.setSelectedItem(httpRequest.getMediaType());
        }

        super.propertyChange(evt);
        if (paramsTable != null) {
            paramsTable.refresh();
            updateParamsTabTitle();
        }
    }

    private void fixRequestPanel() {
        if (contentTabs == null) {
            return;
        }
        updateParamsTabTitle();
        if (httpRequest.hasRequestBody()) {
            contentTabs.setEnabledAt(0, true);
            contentTabs.setSelectedIndex(0);
            enableBodyComponents();
        } else {
            contentTabs.setEnabledAt(0, false);
            contentTabs.setSelectedIndex(1);
        }
    }

    protected void updateParamsTabTitle() {
        if (contentTabs != null && contentTabs.getTabCount() > 1) {
            int count = httpRequest.getParams() != null ? httpRequest.getParams().getPropertyCount() : 0;
            contentTabs.setTitleAt(1, count > 0 ? "Params (" + count + ")" : "Params");
        }
    }

    public boolean saveDocument(boolean validate) {
        return false;
    }

    public void setEditable(boolean enabled) {
        contentEditor.setEnabled(enabled && httpRequest.hasRequestBody());
        contentEditor.setEditable(enabled && httpRequest.hasRequestBody());
        mediaTypeCombo.setEnabled(enabled && !httpRequest.isPostQueryString());
        postQueryCheckBox.setEnabled(enabled);
    }

    @Override
    public int getSupportScoreForContentType(String contentType ) {
        return 0;
    }

    public RestParamsTable getParamsTable() {
        return paramsTable;
    }

}
