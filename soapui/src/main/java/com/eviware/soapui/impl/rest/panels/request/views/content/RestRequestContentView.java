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

package com.eviware.soapui.impl.rest.panels.request.views.content;

import com.eviware.soapui.impl.rest.RestRepresentation;
import com.eviware.soapui.impl.rest.RestRequestInterface;
import com.eviware.soapui.impl.rest.panels.request.views.json.actions.FormatJsonAction;
import com.eviware.soapui.impl.rest.panels.resource.RestParamsTable;
import com.eviware.soapui.impl.rest.panels.resource.RestParamsTableModel;
import com.eviware.soapui.impl.rest.support.RestUtils;
import com.eviware.soapui.impl.support.http.HttpRequestContentView;
import com.eviware.soapui.impl.support.panels.AbstractHttpXmlRequestDesktopPanel.HttpRequestMessageEditor;
import com.eviware.soapui.impl.wsdl.support.xsd.SampleXmlUtil;
import com.eviware.soapui.model.iface.Request;
import com.eviware.soapui.support.JsonUtil;
import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.components.JXToolBar;
import com.eviware.soapui.support.types.StringList;
import com.eviware.soapui.support.types.TupleList;
import com.eviware.soapui.support.xml.SyntaxEditorUtil;
import com.eviware.soapui.support.xml.XmlUtils;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.xmlbeans.SchemaType;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;

import static com.eviware.soapui.impl.rest.actions.support.NewRestResourceActionBase.ParamLocation;

public class RestRequestContentView extends HttpRequestContentView {
    private RestRequestInterface restRequest;
    private JButton recreateButton;
    private FormatJsonAction formatJsonAction;
    private JButton formatButton;
    private JButton collapseAllButton;
    private JButton expandAllButton;
    private JCheckBox autoFormatCheckBox;
    private JCheckBox wrapLinesCheckBox;
    private boolean autoFormattingPaste;

    @SuppressWarnings("unchecked")
    public RestRequestContentView(HttpRequestMessageEditor restRequestMessageEditor, RestRequestInterface restRequest) {
        super(restRequestMessageEditor, restRequest);
        this.restRequest = restRequest;
    }


    protected RestParamsTable buildParamsTable() {
        RestParamsTableModel model = new RestParamsTableModel(restRequest.getParams()) {
            @Override
            public String getColumnName(int columnIndex) {
                if (columnIndex == 1) {
                    return "Value";
                }

                return super.getColumnName(columnIndex);
            }
        };
        return new RestParamsTable(restRequest.getParams(), true, model, ParamLocation.RESOURCE, true, true);
    }

    public RestParamsTable getParamsTable() {
        return paramsTable;
    }

    protected Component buildToolbar() {
        JPanel toolbarContainer = new JPanel(new BorderLayout());

        JXToolBar primaryBar = UISupport.createToolbar();
        addMediaTypeCombo(primaryBar);
        primaryBar.addSeparator();

        recreateButton = UISupport.createActionButton(new CreateDefaultRepresentationAction(), true);
        recreateButton.setEnabled(canRecreate());
        primaryBar.addFixed(recreateButton);
        primaryBar.addSeparator();

        addPostQueryCheckBox(primaryBar);

        JXToolBar editorBar = UISupport.createToolbar();

        formatButton = new JButton("Beautify");
        formatButton.setToolTipText("Format JSON / XML body (Alt+F)");
        formatButton.setFocusable(false);
        formatButton.addActionListener(e -> formatCurrentBody());
        editorBar.addFixed(formatButton);

        autoFormatCheckBox = new JCheckBox("Auto-Format", isAutoFormatJson());
        autoFormatCheckBox.setToolTipText("Automatically pretty-print valid JSON when pasted or loaded");
        autoFormatCheckBox.setOpaque(false);
        autoFormatCheckBox.addActionListener(e -> setAutoFormatJson(autoFormatCheckBox.isSelected()));
        editorBar.add(autoFormatCheckBox);

        editorBar.addSeparator();

        collapseAllButton = new JButton("Collapse All");
        collapseAllButton.setToolTipText("Collapse all foldable JSON/XML blocks");
        collapseAllButton.setFocusable(false);
        collapseAllButton.addActionListener(e -> SyntaxEditorUtil.setAllFoldsCollapsed(getContentEditor(), true));
        editorBar.addFixed(collapseAllButton);

        expandAllButton = new JButton("Expand All");
        expandAllButton.setToolTipText("Expand all foldable JSON/XML blocks");
        expandAllButton.setFocusable(false);
        expandAllButton.addActionListener(e -> SyntaxEditorUtil.setAllFoldsCollapsed(getContentEditor(), false));
        editorBar.addFixed(expandAllButton);

        wrapLinesCheckBox = new JCheckBox("Wrap", false);
        wrapLinesCheckBox.setToolTipText("Wrap long lines in body editor");
        wrapLinesCheckBox.setOpaque(false);
        wrapLinesCheckBox.addActionListener(e -> {
            RSyntaxTextArea editor = getContentEditor();
            if (editor != null) {
                editor.setLineWrap(wrapLinesCheckBox.isSelected());
                editor.setWrapStyleWord(wrapLinesCheckBox.isSelected());
            }
        });
        editorBar.add(wrapLinesCheckBox);

        toolbarContainer.add(primaryBar, BorderLayout.NORTH);
        toolbarContainer.add(editorBar, BorderLayout.SOUTH);
        toolbarContainer.setMinimumSize(new Dimension(50, 44));

        return toolbarContainer;
    }

    private void formatCurrentBody() {
        RSyntaxTextArea editor = getContentEditor();
        if (editor == null) {
            return;
        }
        String text = editor.getText();
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        if (isFormatJsonEnable() && JsonUtil.isValidJson(text)) {
            try {
                JsonNode node = JsonUtil.parseTrimmedTextToJsonNode(text);
                if (node != null) {
                    editor.setText(JsonUtil.format(node));
                    editor.setCaretPosition(0);
                    editor.getFoldManager().reparse();
                }
            } catch (Exception ignored) {
            }
        } else if (XmlUtils.seemsToBeXml(text)) {
            try {
                editor.setText(XmlUtils.prettyPrintXml(text));
                editor.setCaretPosition(0);
                editor.getFoldManager().reparse();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void buildPopup(JPopupMenu inputPopup, RSyntaxTextArea editArea) {
        super.buildPopup(inputPopup, editArea);
        formatJsonAction = new FormatJsonAction(editArea);
        inputPopup.addSeparator();
        inputPopup.add(formatJsonAction);

        // Auto-format large single-insertion pastes when Auto-Format is enabled for JSON
        editArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                if (autoFormattingPaste || !isAutoFormatJson() || !isFormatJsonEnable()) {
                    return;
                }
                if (e.getLength() > 1) {
                    SwingUtilities.invokeLater(() -> {
                        if (autoFormattingPaste) {
                            return;
                        }
                        String current = editArea.getText();
                        String formatted = formatIfAutoFormatJson(current);
                        if (formatted != null && !formatted.equals(current)) {
                            autoFormattingPaste = true;
                            try {
                                editArea.setText(formatted);
                                editArea.setCaretPosition(0);
                                editArea.getFoldManager().reparse();
                            } finally {
                                autoFormattingPaste = false;
                            }
                        }
                    });
                }
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
    }

    public void propertyChange(PropertyChangeEvent evt) {
        if (evt.getPropertyName().equals(Request.MEDIA_TYPE)) {
            formatJsonAction.setEnabled(isFormatJsonEnable());
            if (recreateButton != null) {
                recreateButton.setEnabled(canRecreate());
            }
        } else if (evt.getPropertyName().equals("restMethod")) {
            paramsTable.setParams(restRequest.getParams());
        }

        super.propertyChange(evt);
    }

    protected Object[] getRequestMediaTypes() {
        StringList result = new StringList(super.getRequestMediaTypes());

        for (RestRepresentation representation : restRequest.getRepresentations(RestRepresentation.Type.REQUEST, null)) {
            if (!result.contains(representation.getMediaType())) {
                result.add(representation.getMediaType());
            }
        }

        return result.toStringArray();
    }

    private boolean canRecreate() {
        for (RestRepresentation representation : restRequest.getRepresentations(RestRepresentation.Type.REQUEST,
                restRequest.getMediaType())) {
            if (representation.getSchemaType() != null) {
                return true;
            }
        }
        return false;
    }

    private boolean isFormatJsonEnable() {
        return getRestRequest().getMediaType().contains("json");
    }

    private class UpdateRestParamsAction extends AbstractAction {
        private UpdateRestParamsAction() {
            putValue(Action.SMALL_ICON, UISupport.createImageIcon("/update-request-parameters-from-url.png"));
            putValue(Action.SHORT_DESCRIPTION, "Updates this Requests params from a specified URL");
        }

        public void actionPerformed(ActionEvent e) {
            String str = UISupport.prompt("Enter new url below", "Extract Params", "");
            if (str == null) {
                return;
            }

            try {
                restRequest.getParams().resetValues();
                RestUtils.extractParams(str, restRequest.getParams(), false);
                paramsTable.refresh();
            } catch (Exception e1) {
                UISupport.showErrorMessage(e1);
            }
        }
    }

    private class CreateDefaultRepresentationAction extends AbstractAction {
        private CreateDefaultRepresentationAction() {
            putValue(Action.SMALL_ICON, UISupport.createImageIcon("/recreate_request.gif"));
            putValue(Action.SHORT_DESCRIPTION, "Recreates a default representation from the schema");
        }

        @SuppressWarnings("unchecked")
        public void actionPerformed(ActionEvent e) {
            TupleList<RestRepresentation, SchemaType> list = new TupleList<RestRepresentation, SchemaType>() {
                protected String toStringHandler(Tuple tuple) {
                    return tuple.getValue2().getDocumentElementName().toString();
                }
            };

            for (RestRepresentation representation : ((RestRequestInterface) restRequest).getRepresentations(
                    RestRepresentation.Type.REQUEST, restRequest.getMediaType())) {
                SchemaType schemaType = representation.getSchemaType();
                if (schemaType != null) {
                    list.add(representation, schemaType);
                }
            }

            if (list.isEmpty()) {
                UISupport.showErrorMessage("Missing recreatable representations for this method");
                return;
            }

            TupleList<RestRepresentation, SchemaType>.Tuple result = (TupleList.Tuple) UISupport.prompt(
                    "Select element to create", "Create default content", list.toArray());
            if (result == null) {
                return;
            }

            restRequest.setRequestContent(SampleXmlUtil.createSampleForType(result.getValue2()));
        }
    }
}
