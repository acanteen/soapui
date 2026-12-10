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

import org.junit.Test;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Exercises the find bar without showing it: open() works without a window, it just does not float anywhere.
 */
public class IncrementalFindBarTest {

    @Test
    public void searchesAsYouTypeFromTheCaret() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea area = new JTextArea("foo bar foo baz foo");
            area.setCaretPosition(5);
            IncrementalFindBar bar = IncrementalFindBar.open(area, true);

            bar.setSearchText("fo");
            bar.searchNow();
            assertEquals(3, bar.getMatchCount());
            assertEquals("first match after the caret is current", 1, bar.getCurrentMatchIndex());

            bar.setSearchText("foo b");
            bar.searchNow();
            assertEquals(2, bar.getMatchCount());
            assertEquals(1, bar.getCurrentMatchIndex());

            bar.next();
            assertEquals("wraps around", 0, bar.getCurrentMatchIndex());
            bar.previous();
            assertEquals(1, bar.getCurrentMatchIndex());
        });
    }

    @Test
    public void refreshesWhenTheTextChanges() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea area = new JTextArea("one item");
            IncrementalFindBar bar = IncrementalFindBar.open(area, false);
            bar.setSearchText("item");
            bar.searchNow();
            assertEquals(1, bar.getMatchCount());

            area.setText("item item item");
            assertTrue(bar.isSearching());
            bar.searchNow();
            assertEquals(3, bar.getMatchCount());
        });
    }

    @Test
    public void closeSelectsTheCurrentMatch() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea area = new JTextArea("alpha beta gamma");
            IncrementalFindBar bar = IncrementalFindBar.open(area, false);
            bar.setSearchText("BETA");
            bar.searchNow();
            bar.close();
            assertEquals("beta", area.getSelectedText());
        });
    }

    @Test
    public void replacesCurrentAndAll() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea area = new JTextArea("<id>1</id><id>2</id><id>3</id>");
            IncrementalFindBar bar = IncrementalFindBar.open(area, true);
            bar.setSearchText("id");
            bar.setReplaceText("key");
            bar.searchNow();
            assertEquals(6, bar.getMatchCount());

            bar.replaceCurrent();
            assertEquals("<key>1</id><id>2</id><id>3</id>", area.getText());
            assertEquals(5, bar.getMatchCount());

            bar.replaceAll();
            assertEquals("<key>1</key><key>2</key><key>3</key>", area.getText());
            assertEquals(0, bar.getMatchCount());
        });
    }

    @Test
    public void readOnlyEditorsCannotReplace() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea area = new JTextArea("a a a");
            IncrementalFindBar bar = IncrementalFindBar.open(area, false);
            bar.setSearchText("a");
            bar.setReplaceText("b");
            bar.searchNow();
            bar.replaceAll();
            assertEquals("a a a", area.getText());
        });
    }
}
