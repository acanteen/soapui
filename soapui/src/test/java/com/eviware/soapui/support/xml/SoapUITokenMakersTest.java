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

package com.eviware.soapui.support.xml;

import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenMaker;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.junit.Test;

import javax.swing.text.Segment;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class SoapUITokenMakersTest {

    private static Map<String, Integer> tokens(TokenMaker maker, String line) {
        Map<String, Integer> types = new LinkedHashMap<String, Integer>();
        Segment segment = new Segment(line.toCharArray(), 0, line.length());
        for (Token t = maker.getTokenList(segment, TokenTypes.NULL, 0); t != null && t.isPaintable(); t = t.getNextToken()) {
            if (t.getType() != TokenTypes.WHITESPACE) {
                types.put(t.getLexeme(), t.getType());
            }
        }
        return types;
    }

    @Test
    public void jsonKeysAreTypedApartFromValues() {
        Map<String, Integer> types = tokens(new SoapUITokenMakers.Json(), "\"name\" : \"Zoe\", \"list\" : [\"a:b\"]");
        assertEquals(SoapUITokenMakers.JSON_KEY, (int) types.get("\"name\""));
        assertEquals(TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, (int) types.get("\"Zoe\""));
        assertEquals(SoapUITokenMakers.JSON_KEY, (int) types.get("\"list\""));
        assertEquals(TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, (int) types.get("\"a:b\""));
        assertEquals(TokenTypes.SEPARATOR, (int) types.get(","));
        assertEquals(TokenTypes.SEPARATOR, (int) types.get(":"));
    }

    @Test
    public void xmlTextIsTypedAsAValue() {
        Map<String, Integer> types = tokens(new SoapUITokenMakers.Xml(), "<ord:Total currency=\"CAD\">129.95</ord:Total>");
        assertEquals(TokenTypes.MARKUP_TAG_NAME, (int) types.get("ord:Total"));
        assertEquals(TokenTypes.MARKUP_TAG_ATTRIBUTE, (int) types.get("currency"));
        assertEquals(SoapUITokenMakers.XML_TEXT, (int) types.get("129.95"));
    }
}
