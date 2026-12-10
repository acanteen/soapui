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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class TextSearchTest {
    private static final TextSearch.Options PLAIN = new TextSearch.Options(false, false, false);

    @Test
    public void findsCaseInsensitiveByDefault() {
        TextSearch.Matches m = TextSearch.findAll("<Item>item</ITEM>", "item", PLAIN);
        assertEquals(3, m.size());
        assertEquals(1, m.start(0));
        assertEquals(5, m.end(0));
        assertEquals(6, m.start(1));
        assertEquals(12, m.start(2));
    }

    @Test
    public void matchCase() {
        TextSearch.Matches m = TextSearch.findAll("<Item>item</ITEM>", "item", new TextSearch.Options(true, false, false));
        assertEquals(1, m.size());
        assertEquals(6, m.start(0));
    }

    @Test
    public void matchesDoNotOverlap() {
        assertEquals(2, TextSearch.findAll("aaaa", "aa", PLAIN).size());
        assertEquals(2, TextSearch.findAll("aaaa", "aa", new TextSearch.Options(true, false, false)).size());
    }

    @Test
    public void wholeWord() {
        TextSearch.Options whole = new TextSearch.Options(false, true, false);
        TextSearch.Matches m = TextSearch.findAll("id productId id_x id", "id", whole);
        assertEquals(2, m.size());
        assertEquals(0, m.start(0));
        assertEquals(18, m.start(1));
    }

    @Test
    public void regularExpression() {
        TextSearch.Options regex = new TextSearch.Options(false, false, true);
        TextSearch.Matches m = TextSearch.findAll("<a>12</a><b>345</b>", "\\d+", regex);
        assertEquals(2, m.size());
        assertEquals(3, m.start(0));
        assertEquals(5, m.end(0));
        assertEquals(12, m.start(1));
        assertEquals(15, m.end(1));
        assertNull(m.getError());
    }

    @Test
    public void emptyRegexMatchesAreSkipped() {
        assertEquals(2, TextSearch.findAll("xx-x", "x*", new TextSearch.Options(false, false, true)).size());
    }

    @Test
    public void invalidRegularExpressionReportsError() {
        TextSearch.Matches m = TextSearch.findAll("abc", "(", new TextSearch.Options(false, false, true));
        assertEquals(0, m.size());
        assertNotNull(m.getError());
    }

    @Test
    public void emptyQueryFindsNothing() {
        assertEquals(0, TextSearch.findAll("abc", "", PLAIN).size());
    }

    @Test
    public void navigationWraps() {
        TextSearch.Matches m = TextSearch.findAll("x..x..x", "x", PLAIN);
        assertEquals(0, m.firstAtOrAfter(0));
        assertEquals(1, m.firstAtOrAfter(1));
        assertEquals(0, m.firstAtOrAfter(7));
        assertEquals(2, m.lastBefore(0));
        assertEquals(0, m.lastBefore(3));
        assertEquals(2, m.lastBefore(100));
        assertEquals(1, m.firstEndingAfter(1));
        assertEquals(3, m.firstEndingAfter(7));
    }

    @Test
    public void handlesLargeText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200_000; i++) {
            sb.append("<ns3:Item>value</ns3:Item>\n");
        }
        assertEquals(400_000, TextSearch.findAll(sb, "NS3:ITEM", PLAIN).size());
        assertEquals(400_000, TextSearch.findAll(sb.toString(), "NS3:ITEM", PLAIN).size());
    }
}
