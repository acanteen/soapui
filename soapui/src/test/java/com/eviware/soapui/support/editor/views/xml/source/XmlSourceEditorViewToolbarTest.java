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

package com.eviware.soapui.support.editor.views.xml.source;

import com.eviware.soapui.model.ModelItem;
import com.eviware.soapui.support.editor.xml.XmlEditor;
import com.eviware.soapui.support.editor.xml.support.DefaultXmlDocument;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.Test;

import javax.swing.SwingUtilities;
import java.awt.datatransfer.StringSelection;

import static com.eviware.soapui.support.editor.EditorDocument.Format.XML;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

public class XmlSourceEditorViewToolbarTest {

    private static final String MINIFIED = "<a><b>1</b><c><d>x</d></c></a>";

    @SuppressWarnings("unchecked")
    private static XmlSourceEditorView<ModelItem> createView(boolean readOnly) {
        XmlSourceEditorView<ModelItem> view = new XmlSourceEditorView<ModelItem>(mock(XmlEditor.class), mock(ModelItem.class), readOnly);
        view.getComponent();
        // documents are only shown in the active view
        view.activate(null);
        return view;
    }

    @Test
    public void beautifyInReadOnlyViewOnlyChangesTheDisplay() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            XmlSourceEditorView<ModelItem> view = createView(true);
            view.getEditorToolbar().getAutoFormatCheckBox().doClick();
            DefaultXmlDocument document = new DefaultXmlDocument(MINIFIED);
            view.setDocument(document);
            assertEquals(MINIFIED, view.getInputArea().getText());

            view.getEditorToolbar().getBeautifyButton().doClick();

            assertTrue(view.getInputArea().getText().contains("\n"));
            assertEquals(MINIFIED, document.getDocumentContent(XML).getContentAsString());
        });
    }

    @Test
    public void autoFormatShowsUnformattedResponsesPrettyPrinted() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            XmlSourceEditorView<ModelItem> view = createView(true);
            DefaultXmlDocument document = new DefaultXmlDocument(MINIFIED);
            view.setDocument(document);

            assertTrue(view.getInputArea().getText().contains("\n"));
            assertEquals(MINIFIED, document.getDocumentContent(XML).getContentAsString());
        });
    }

    @Test
    public void togglingAutoFormatReshowsTheResponse() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            XmlSourceEditorView<ModelItem> view = createView(true);
            view.setDocument(new DefaultXmlDocument(MINIFIED));
            assertTrue(view.getInputArea().getText().contains("\n"));

            view.getEditorToolbar().getAutoFormatCheckBox().doClick();
            assertEquals(MINIFIED, view.getInputArea().getText());

            view.getEditorToolbar().getAutoFormatCheckBox().doClick();
            assertTrue(view.getInputArea().getText().contains("\n"));
        });
    }

    @Test
    public void pastingAValueDoesNotReformatTheRequest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            XmlSourceEditorView<ModelItem> view = createView(false);
            String xml = "<?xml version=\"1.0\"?>\n<a>\n  <b>VALUE</b>\n  <c><![CDATA[<x/>]]></c>\n</a>";
            view.setDocument(new DefaultXmlDocument(xml));
            RSyntaxTextArea editor = view.getInputArea();
            int at = editor.getText().indexOf("VALUE");
            editor.select(at, at + 5);

            editor.getTransferHandler().importData(editor, new StringSelection("pasted"));

            assertEquals(xml.replace("VALUE", "pasted"), editor.getText());
            assertEquals(at + 6, editor.getCaretPosition());
        });
    }

    @Test
    public void pastingAWholeDocumentFormatsIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            XmlSourceEditorView<ModelItem> view = createView(false);
            view.setDocument(new DefaultXmlDocument("<old/>"));
            RSyntaxTextArea editor = view.getInputArea();
            editor.selectAll();

            editor.getTransferHandler().importData(editor, new StringSelection(MINIFIED));

            assertTrue(editor.getText().contains("\n"));
        });
    }

    @Test
    public void beautifyInEditableViewUpdatesTheDocument() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            XmlSourceEditorView<ModelItem> view = createView(false);
            DefaultXmlDocument document = new DefaultXmlDocument(MINIFIED);
            view.setDocument(document);
            assertEquals(MINIFIED, view.getInputArea().getText());

            view.getEditorToolbar().getBeautifyButton().doClick();

            assertTrue(document.getDocumentContent(XML).getContentAsString().contains("\n"));
        });
    }
}
