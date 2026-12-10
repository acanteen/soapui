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

import org.fife.ui.rtextarea.RTATextTransferHandler;
import org.fife.ui.rtextarea.RTextAreaUI;

import javax.swing.JComponent;
import java.awt.datatransfer.Transferable;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.text.Element;
import javax.swing.text.View;

/**
 * An {@link RSyntaxTextArea} that stays responsive with multi-megabyte documents while keeping syntax highlighting.
 * See {@link LargeDocumentSyntaxView}. The view is installed through {@link #createRTextAreaUI()} so that it survives
 * look-and-feel changes such as switching between the Dark and Light themes.
 * <p>
 * Also tells listeners when text was pasted or dropped in ({@link #addPasteListener(Runnable)}), as opposed to typed,
 * so editors can format pasted content without reacting to auto-indent or other multi-character edits.
 */
public class LargeDocumentSyntaxTextArea extends RSyntaxTextArea {

    private static final PasteNotifyingTransferHandler TRANSFER_HANDLER = new PasteNotifyingTransferHandler();

    private final List<Runnable> pasteListeners = new CopyOnWriteArrayList<Runnable>();

    public LargeDocumentSyntaxTextArea() {
        super();
    }

    public LargeDocumentSyntaxTextArea(int rows, int cols) {
        super(rows, cols);
    }

    /**
     * Called on the EDT after text was pasted or dropped into this editor.
     */
    public void addPasteListener(Runnable listener) {
        pasteListeners.add(listener);
    }

    public void removePasteListener(Runnable listener) {
        pasteListeners.remove(listener);
    }

    private void firePasted() {
        for (Runnable listener : pasteListeners) {
            listener.run();
        }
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
        protected void installDefaults() {
            super.installDefaults();
            // RTextAreaUI installs its shared handler here, on every UI install
            getComponent().setTransferHandler(TRANSFER_HANDLER);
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

    /**
     * Keyboard paste, the Paste menu item and drops all end up in importData.
     */
    private static class PasteNotifyingTransferHandler extends RTATextTransferHandler {
        @Override
        public boolean importData(JComponent comp, Transferable t) {
            boolean imported = super.importData(comp, t);
            if (imported && comp instanceof LargeDocumentSyntaxTextArea) {
                ((LargeDocumentSyntaxTextArea) comp).firePasted();
            }
            return imported;
        }
    }
}
