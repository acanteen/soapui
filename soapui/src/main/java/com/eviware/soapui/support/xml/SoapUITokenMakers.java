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

import org.fife.ui.rsyntaxtextarea.AbstractTokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.fife.ui.rsyntaxtextarea.modes.JsonTokenMaker;

import javax.swing.text.Segment;

/**
 * JSON highlighting that tells keys from values, so they can have different colours: a string followed by a colon
 * is a key ({@link #JSON_KEY}); commas and colons are punctuation. The stock JSON token maker gives keys and values
 * the same type. {@link #install()} registers it for {@link SyntaxConstants#SYNTAX_STYLE_JSON}.
 */
public final class SoapUITokenMakers {

    /** Token type used for JSON object keys. */
    public static final int JSON_KEY = TokenTypes.VARIABLE;

    private static volatile boolean installed;

    private SoapUITokenMakers() {
    }

    /**
     * Registers the JSON token maker. Must run before editors pick their syntax style; safe to call more than once.
     */
    public static synchronized void install() {
        if (installed) {
            return;
        }
        TokenMakerFactory factory = TokenMakerFactory.getDefaultInstance();
        if (factory instanceof AbstractTokenMakerFactory) {
            AbstractTokenMakerFactory mappings = (AbstractTokenMakerFactory) factory;
            mappings.putMapping(SyntaxConstants.SYNTAX_STYLE_JSON, Json.class.getName(), Json.class.getClassLoader());
        }
        installed = true;
    }

    public static class Json extends JsonTokenMaker {
        @Override
        public Token getTokenList(Segment text, int initialTokenType, int startOffset) {
            Token first = super.getTokenList(text, initialTokenType, startOffset);
            Token pendingString = null;
            for (Token t = first; t != null && t.isPaintable(); t = t.getNextToken()) {
                int type = t.getType();
                if (type == TokenTypes.WHITESPACE) {
                    continue;
                }
                if (isPunctuation(t, ':')) {
                    if (pendingString != null) {
                        pendingString.setType(JSON_KEY);
                    }
                    t.setType(TokenTypes.SEPARATOR);
                } else if (isPunctuation(t, ',')) {
                    t.setType(TokenTypes.SEPARATOR);
                }
                pendingString = type == TokenTypes.LITERAL_STRING_DOUBLE_QUOTE ? t : null;
            }
            return first;
        }

        private static boolean isPunctuation(Token t, char c) {
            return t.length() == 1 && t.charAt(0) == c;
        }
    }
}
