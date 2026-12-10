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
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * Licence for the specific language governing permissions and limitations
 * under the Licence.
 */

package org.fife.ui.rsyntaxtextarea;

import org.fife.ui.rtextarea.RTextAreaUI;

import javax.swing.JComponent;
import javax.swing.text.Element;
import javax.swing.text.View;

/**
 * An {@link RSyntaxTextArea} that stays responsive with multi-megabyte documents while keeping syntax highlighting.
 * See {@link LargeDocumentSyntaxView}. The view is installed through {@link #createRTextAreaUI()} so that it survives
 * look-and-feel changes such as switching between the Dark and Light themes.
 */
public class LargeDocumentSyntaxTextArea extends RSyntaxTextArea {

    public LargeDocumentSyntaxTextArea() {
        super();
    }

    public LargeDocumentSyntaxTextArea(int rows, int cols) {
        super(rows, cols);
    }

    @Override
    protected RTextAreaUI createRTextAreaUI() {
        return new LargeDocumentSyntaxTextAreaUI(this);
    }

    private static class LargeDocumentSyntaxTextAreaUI extends RSyntaxTextAreaUI {
        LargeDocumentSyntaxTextAreaUI(JComponent textArea) {
            super(textArea);
        }

        @Override
        public View create(Element elem) {
            View view = super.create(elem);
            // Line-wrapped editors use WrappedSyntaxView, which this optimization does not cover
            if (view != null && view.getClass() == SyntaxView.class) {
                return new LargeDocumentSyntaxView(elem);
            }
            return view;
        }
    }
}
