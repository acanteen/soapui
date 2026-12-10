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
package com.eviware.soapui.ui.support;

import com.eviware.soapui.support.components.IncrementalFindBar;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import javax.swing.AbstractAction;
import javax.swing.Action;
import java.awt.event.ActionEvent;

/**
 * "Find / Replace" action for syntax editors (Groovy scripts and other code editors). Opens the incremental
 * {@link IncrementalFindBar} over the editor; replace is offered when the editor is editable.
 */
public class FindAndReplaceDialogView extends AbstractAction {
    private final RSyntaxTextArea editArea;

    public FindAndReplaceDialogView(RSyntaxTextArea editArea) {
        super("Find / Replace");
        putValue(Action.ACCELERATOR_KEY, IncrementalFindBar.findKeyStroke());
        this.editArea = editArea;
    }

    @Override
    public void actionPerformed(ActionEvent arg0) {
        show();
    }

    public void show() {
        IncrementalFindBar.open(editArea, editArea.isEditable());
    }
}
