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

import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.LargeDocumentSyntaxView;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.Test;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CodeEditorToolbarTest {

    @Test
    public void wrapIsTurnedOffAndDisabledForLargeDocuments() throws Exception {
        final RSyntaxTextArea[] editor = new RSyntaxTextArea[1];
        final CodeEditorToolbar[] toolbar = new CodeEditorToolbar[1];
        SwingUtilities.invokeAndWait(() -> {
            editor[0] = new LargeDocumentSyntaxTextArea();
            editor[0].setText("small");
            toolbar[0] = new CodeEditorToolbar(editor[0], () -> { }, true, selected -> { }, "");
            toolbar[0].getWrapCheckBox().doClick();
            assertTrue(editor[0].getLineWrap());

            char[] large = new char[LargeDocumentSyntaxView.LARGE_DOCUMENT_THRESHOLD];
            Arrays.fill(large, 'x');
            editor[0].setText(new String(large));
        });
        // the toolbar re-checks after document changes, on a later EDT event
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(editor[0].getLineWrap());
            assertFalse(toolbar[0].getWrapCheckBox().isEnabled());
            assertFalse(toolbar[0].getWrapCheckBox().isSelected());

            editor[0].setText("small again");
        });
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> assertTrue(toolbar[0].getWrapCheckBox().isEnabled()));
    }

    @Test
    public void autoFormatToggleIsReported() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Boolean[] reported = new Boolean[1];
            CodeEditorToolbar toolbar = new CodeEditorToolbar(new LargeDocumentSyntaxTextArea(), () -> { }, true,
                    selected -> reported[0] = selected, "");
            toolbar.getAutoFormatCheckBox().doClick();
            assertEquals(Boolean.FALSE, reported[0]);
        });
    }

    @Test
    public void beautifyShortcutRunsBeautify() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final int[] runs = new int[1];
            RSyntaxTextArea editor = new LargeDocumentSyntaxTextArea();
            new CodeEditorToolbar(editor, () -> runs[0]++, true, selected -> { }, "");
            Object key = editor.getInputMap(JComponent.WHEN_FOCUSED).get(CodeEditorToolbar.beautifyKeyStroke());
            editor.getActionMap().get(key).actionPerformed(null);
            assertEquals(1, runs[0]);
        });
    }

    @Test
    public void recognisesFormattedContent() {
        assertTrue(CodeEditorToolbar.isAlreadyFormatted("{\n  \"a\" : 1\n}"));
        assertFalse(CodeEditorToolbar.isAlreadyFormatted("{\"a\":1}"));
    }
}
