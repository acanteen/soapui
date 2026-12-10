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

import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.Segment;
import java.awt.Component;
import java.lang.reflect.Field;

/**
 * A {@link SyntaxView} that keeps syntax highlighting for large documents but does not tokenize the whole document
 * to size the horizontal scrollbar.
 * <p>
 * {@code SyntaxView} measures the width of every inserted line, and of every line whenever the font changes, by
 * running the syntax highlighter over it. For a multi-megabyte XML message that is a full highlighting pass over the
 * document on the event dispatch thread each time the text is set. Painting only highlights the visible lines and
 * stays cheap, so for documents of at least {@link #LARGE_DOCUMENT_THRESHOLD} characters this view estimates line
 * widths from character counts instead (exact for the monospaced fonts the editors use, plus a margin).
 * <p>
 * Lives in the RSyntaxTextArea package because the hooks it overrides are package-private.
 */
public class LargeDocumentSyntaxView extends SyntaxView {

    /**
     * Documents with at least this many characters get estimated line widths.
     */
    public static final int LARGE_DOCUMENT_THRESHOLD = 500_000;

    private static final Field TAB_SIZE_FIELD = findTabSizeField();

    private final Segment segment = new Segment();

    public LargeDocumentSyntaxView(Element elem) {
        super(elem);
    }

    private static Field findTabSizeField() {
        try {
            Field field = SyntaxView.class.getDeclaredField("tabSize");
            field.setAccessible(true);
            return field;
        } catch (Exception e) {
            // Unknown RSyntaxTextArea version: always fall back to exact measuring
            return null;
        }
    }

    private boolean isLargeDocument() {
        return TAB_SIZE_FIELD != null && getDocument().getLength() >= LARGE_DOCUMENT_THRESHOLD;
    }

    @Override
    void calculateLongestLine() {
        if (!isLargeDocument()) {
            super.calculateLongestLine();
            return;
        }

        // Same bookkeeping as SyntaxView.calculateLongestLine(), without tokenizing every line
        Component c = getContainer();
        font = c.getFont();
        metrics = c.getFontMetrics(font);
        try {
            TAB_SIZE_FIELD.setInt(this, getTabSize() * metrics.charWidth(' '));
        } catch (IllegalAccessException e) {
            super.calculateLongestLine();
            return;
        }

        Element lines = getElement();
        int lineCount = lines.getElementCount();
        longLineWidth = 0;
        longLine = null;
        for (int i = 0; i < lineCount; i++) {
            Element line = lines.getElement(i);
            float width = estimateLineWidth(line);
            if (width > longLineWidth) {
                longLineWidth = width;
                longLine = line;
            }
        }
    }

    @Override
    protected boolean possiblyUpdateLongLine(Element line, int lineNumber) {
        if (!isLargeDocument()) {
            return super.possiblyUpdateLongLine(line, lineNumber);
        }

        float width = estimateLineWidth(line);
        if (width > longLineWidth) {
            longLineWidth = width;
            longLine = line;
            return true;
        }
        return false;
    }

    private float estimateLineWidth(Element line) {
        if (metrics == null) {
            Component c = getContainer();
            metrics = c.getFontMetrics(c.getFont());
        }
        int start = line.getStartOffset();
        int length = Math.max(0, line.getEndOffset() - start - 1); // exclude the newline
        if (length == 0) {
            return 0;
        }

        int tabs = 0;
        try {
            getDocument().getText(start, length, segment);
            for (int i = segment.offset, end = segment.offset + segment.count; i < end; i++) {
                if (segment.array[i] == '\t') {
                    tabs++;
                }
            }
        } catch (BadLocationException e) {
            // Count no tabs; the estimate is only used to size the scrollbar
        }

        float charWidth = Math.max(metrics.charWidth('m'), metrics.charWidth('W'));
        float tabWidth = getTabSize() * metrics.charWidth(' ');
        // A little extra so bold or italic tokens are never clipped at the end of the longest line
        return ((length - tabs) * charWidth + tabs * tabWidth) * 1.05f + 2 * charWidth;
    }
}
