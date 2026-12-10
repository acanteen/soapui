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

import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.ui.ModernTheme;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatSearchIcon;
import org.fife.ui.rtextarea.RTextArea;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;

/**
 * Find bar that searches as you type, for any text editor in SoapUI (XML, JSON, Groovy, plain text).
 * <p>
 * It floats over the top-right corner of the editor, like the find widget in VS Code or a browser. Every keystroke
 * re-runs the search, highlights all matches on screen, jumps to the nearest match and shows "3 of 17". Enter and
 * Shift+Enter (also F3 / Shift+F3, and Cmd+G / Shift+Cmd+G on macOS) step through the matches; Esc closes the bar and
 * leaves the current match selected. An optional row replaces the current match or all of them.
 * <p>
 * Large payloads: the search runs on a background thread over a single copy of the text, which is made once per
 * document change; only matches in the visible part of the editor get a highlight.
 */
public class IncrementalFindBar extends JPanel {
    private static final String CLIENT_PROPERTY = IncrementalFindBar.class.getName();
    private static final int LARGE_DOCUMENT = 200_000;
    private static final int LARGE_DOCUMENT_DELAY_MILLIS = 150;
    private static final int MAX_VISIBLE_HIGHLIGHTS = 2_000;
    private static final int MARGIN = 6;

    private static final ExecutorService SEARCH_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SoapUI find bar search");
        t.setDaemon(true);
        return t;
    });

    private final JTextComponent target;
    private final JTextField searchField = new JTextField(18);
    private final JTextField replaceField = new JTextField(18);
    private final JLabel countLabel = new JLabel();
    private final JToggleButton matchCaseButton = optionToggle("Aa", "Match case");
    private final JToggleButton wholeWordButton = optionToggle("W", "Whole words");
    private final JToggleButton regexButton = optionToggle(".*", "Regular expression");
    private final JToggleButton replaceToggle = new JToggleButton(new ChevronIcon(ChevronIcon.RIGHT));
    private final JButton previousButton;
    private final JButton nextButton;
    private final JButton replaceButton;
    private final JButton replaceAllButton;
    private final JPanel replaceRow;
    private final Timer searchTimer;

    private final List<Object> highlightTags = new ArrayList<>();
    private Object currentHighlightTag;

    private boolean editable;
    private boolean open;
    private JLayeredPane layeredPane;
    private LookAndFeel lookAndFeel = UIManager.getLookAndFeel();

    private String snapshot;
    private int documentVersion;
    private int snapshotVersion = -1;

    private int searchGeneration;
    private AtomicBoolean runningSearchCancelled;
    private TextSearch.Matches matches = TextSearch.Matches.NONE;
    private int matchesVersion = -1;
    private String matchesQuery = "";
    private int current = -1;
    private int anchorOffset;
    private boolean highlightUpdatePending;

    protected IncrementalFindBar(JTextComponent target) {
        this.target = target;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(true);
        putClientProperty(FlatClientProperties.STYLE, "background: $Panel.background");

        searchTimer = new Timer(LARGE_DOCUMENT_DELAY_MILLIS, e -> startSearch(false));
        searchTimer.setRepeats(false);

        previousButton = iconButton(new ChevronIcon(ChevronIcon.UP), "Previous match (Shift+Enter)", e -> previous());
        nextButton = iconButton(new ChevronIcon(ChevronIcon.DOWN), "Next match (Enter)", e -> next());
        JButton closeButton = iconButton(new CloseIcon(), "Close (Esc)", e -> close());
        replaceButton = new JButton("Replace");
        replaceButton.addActionListener(e -> replaceCurrent());
        replaceAllButton = new JButton("Replace All");
        replaceAllButton.addActionListener(e -> replaceAll());

        replaceToggle.setToolTipText("Show replace");
        replaceToggle.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        replaceToggle.setFocusable(false);
        replaceToggle.addActionListener(e -> setReplaceVisible(replaceToggle.isSelected()));

        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Find");
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, new FlatSearchIcon());
        JToolBar options = new JToolBar();
        options.setFloatable(false);
        options.setBorder(BorderFactory.createEmptyBorder());
        options.setOpaque(false);
        options.add(matchCaseButton);
        options.add(wholeWordButton);
        options.add(regexButton);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, options);
        replaceField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Replace");

        countLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 2));
        countLabel.putClientProperty(FlatClientProperties.STYLE, "font: -1");

        JPanel findRow = row();
        findRow.add(replaceToggle);
        findRow.add(Box.createHorizontalStrut(2));
        findRow.add(searchField);
        findRow.add(countLabel);
        findRow.add(previousButton);
        findRow.add(nextButton);
        findRow.add(closeButton);

        replaceRow = row();
        replaceRow.add(Box.createHorizontalStrut(replaceToggle.getPreferredSize().width + 2));
        replaceRow.add(replaceField);
        replaceRow.add(Box.createHorizontalStrut(6));
        replaceRow.add(replaceButton);
        replaceRow.add(Box.createHorizontalStrut(4));
        replaceRow.add(replaceAllButton);
        replaceRow.add(Box.createHorizontalGlue());
        replaceRow.setVisible(false);

        add(findRow);
        add(replaceRow);
        updateBorder();

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                queryChanged();
            }

            public void removeUpdate(DocumentEvent e) {
                queryChanged();
            }

            public void changedUpdate(DocumentEvent e) {
            }
        });
        for (JToggleButton option : new JToggleButton[]{matchCaseButton, wholeWordButton, regexButton}) {
            option.addActionListener(e -> queryChanged());
        }

        installKeys();
        installTargetListeners();
        updateCountLabel();
    }

    /**
     * The find bar for this editor, created on first use.
     */
    public static IncrementalFindBar get(JTextComponent target) {
        Object bar = target.getClientProperty(CLIENT_PROPERTY);
        if (bar instanceof IncrementalFindBar) {
            return (IncrementalFindBar) bar;
        }
        IncrementalFindBar created = new IncrementalFindBar(target);
        target.putClientProperty(CLIENT_PROPERTY, created);
        return created;
    }

    /**
     * Opens the find bar over the editor and puts the cursor in it. Replace is only offered when editable is true.
     */
    public static IncrementalFindBar open(JTextComponent target, boolean editable) {
        IncrementalFindBar bar = get(target);
        bar.open(editable);
        return bar;
    }

    /**
     * Action that opens the find bar, with the platform shortcut (Cmd+F / Ctrl+F) as accelerator.
     */
    public static Action createOpenAction(final JTextComponent target, final boolean editable, String name) {
        AbstractAction action = new AbstractAction(name) {
            public void actionPerformed(ActionEvent e) {
                open(target, editable && target.isEditable());
            }
        };
        action.putValue(Action.ACCELERATOR_KEY, findKeyStroke());
        return action;
    }

    /**
     * Binds Cmd+F / Ctrl+F in the editor to the find bar, plus the find-next and find-previous keys.
     */
    public static void installShortcuts(JTextComponent target, Action openAction) {
        InputMap inputMap = target.getInputMap(JComponent.WHEN_FOCUSED);
        inputMap.put(findKeyStroke(), openAction);
        get(target);
    }

    public static KeyStroke findKeyStroke() {
        return KeyStroke.getKeyStroke(KeyEvent.VK_F, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
    }

    public void open(boolean allowReplace) {
        this.editable = allowReplace;
        replaceToggle.setVisible(allowReplace);
        if (!allowReplace) {
            setReplaceVisible(false);
        }

        String selected = target.getSelectedText();
        if (selected != null && !selected.isEmpty() && selected.length() <= 200 && selected.indexOf('\n') < 0) {
            searchField.setText(selected);
        }
        anchorOffset = Math.min(target.getSelectionStart(), target.getCaretPosition());

        if (UIManager.getLookAndFeel() != lookAndFeel) {
            lookAndFeel = UIManager.getLookAndFeel();
            SwingUtilities.updateComponentTreeUI(this);
            updateBorder();
        }

        open = true;
        attach();
        searchField.selectAll();
        searchField.requestFocusInWindow();
        if (!searchField.getText().isEmpty()) {
            queryChanged();
        }
    }

    public void close() {
        if (!open) {
            return;
        }
        open = false;
        searchTimer.stop();
        cancelRunningSearch();
        removeHighlights();
        detach();
        snapshot = null;
        snapshotVersion = -1;
        if (current >= 0 && current < matches.size()) {
            target.select(matches.start(current), matches.end(current));
        }
        target.requestFocusInWindow();
    }

    public boolean isOpen() {
        return open;
    }

    public void setSearchText(String text) {
        searchField.setText(text);
    }

    public String getSearchText() {
        return searchField.getText();
    }

    /**
     * Runs the pending search right away, on the calling (event dispatch) thread.
     */
    public void searchNow() {
        searchTimer.stop();
        startSearch(true);
    }

    /**
     * True while a search is waiting to start or running in the background.
     */
    public boolean isSearching() {
        return searchTimer.isRunning() || runningSearchCancelled != null;
    }

    public int getMatchCount() {
        return matches.size();
    }

    /**
     * Zero-based index of the current match, or -1.
     */
    public int getCurrentMatchIndex() {
        return current;
    }

    public void next() {
        step(true);
    }

    public void previous() {
        step(false);
    }

    // --- searching ---------------------------------------------------------------------------------------------

    private void queryChanged() {
        if (!open) {
            return;
        }
        searchTimer.stop();
        if (target.getDocument().getLength() >= LARGE_DOCUMENT) {
            searchTimer.restart();
            countLabel.setText("…");
        } else {
            startSearch(false);
        }
    }

    private void documentChanged() {
        documentVersion++;
        snapshot = null;
        if (open && !searchField.getText().isEmpty()) {
            anchorOffset = target.getCaretPosition();
            removeHighlights();
            searchTimer.restart();
        }
    }

    private TextSearch.Options options() {
        return new TextSearch.Options(matchCaseButton.isSelected(), wholeWordButton.isSelected(),
                regexButton.isSelected());
    }

    private String snapshot() {
        if (snapshot == null || snapshotVersion != documentVersion) {
            Document doc = target.getDocument();
            try {
                snapshot = doc.getText(0, doc.getLength());
            } catch (BadLocationException e) {
                snapshot = "";
            }
            snapshotVersion = documentVersion;
        }
        return snapshot;
    }

    private void startSearch(boolean synchronous) {
        final String query = searchField.getText();
        final TextSearch.Options options = options();
        cancelRunningSearch();
        final int generation = ++searchGeneration;

        if (query.isEmpty()) {
            applyMatches(generation, documentVersion, query, TextSearch.Matches.NONE);
            return;
        }

        final String text = snapshot();
        final int version = snapshotVersion;
        if (synchronous || text.length() < LARGE_DOCUMENT) {
            applyMatches(generation, version, query, TextSearch.findAll(text, query, options));
            return;
        }

        final AtomicBoolean cancelled = new AtomicBoolean();
        runningSearchCancelled = cancelled;
        countLabel.setText("…");
        SEARCH_EXECUTOR.execute(() -> {
            final TextSearch.Matches found = TextSearch.findAll(text, query, options, cancelled);
            if (!cancelled.get()) {
                SwingUtilities.invokeLater(() -> applyMatches(generation, version, query, found));
            }
        });
    }

    private void cancelRunningSearch() {
        if (runningSearchCancelled != null) {
            runningSearchCancelled.set(true);
            runningSearchCancelled = null;
        }
    }

    private void applyMatches(int generation, int version, String query, TextSearch.Matches found) {
        if (generation != searchGeneration || version != documentVersion || !open) {
            return;
        }
        runningSearchCancelled = null;
        matches = found;
        matchesVersion = version;
        matchesQuery = query;
        current = found.firstAtOrAfter(anchorOffset);

        boolean error = found.getError() != null;
        boolean notFound = !query.isEmpty() && found.size() == 0;
        searchField.putClientProperty(FlatClientProperties.OUTLINE,
                error ? FlatClientProperties.OUTLINE_ERROR : notFound ? FlatClientProperties.OUTLINE_WARNING : null);
        searchField.setToolTipText(error ? "Invalid regular expression: " + found.getError() : null);

        updateCountLabel();
        if (current >= 0) {
            revealCurrent();
        }
        updateHighlights();
    }

    private void step(boolean forward) {
        if (!open) {
            open(editable);
            return;
        }
        if (searchTimer.isRunning() || runningSearchCancelled != null || matchesVersion != documentVersion
                || !matchesQuery.equals(searchField.getText())) {
            searchNow();
        }
        if (matches.size() == 0) {
            UIManager.getLookAndFeel().provideErrorFeedback(searchField);
            return;
        }
        if (current < 0) {
            current = 0;
        } else {
            current = forward ? (current + 1) % matches.size() : (current - 1 + matches.size()) % matches.size();
        }
        anchorOffset = matches.start(current);
        updateCountLabel();
        revealCurrent();
        updateHighlights();
    }

    private void updateCountLabel() {
        String query = searchField.getText();
        boolean has = matches.size() > 0;
        previousButton.setEnabled(has);
        nextButton.setEnabled(has);
        replaceButton.setEnabled(has && editable);
        replaceAllButton.setEnabled(has && editable);

        if (query.isEmpty()) {
            countLabel.setText(" ");
        } else if (matches.getError() != null) {
            countLabel.setText("Invalid pattern");
        } else if (!has) {
            countLabel.setText("No results");
        } else {
            String total = String.format("%,d", matches.size()) + (matches.isTruncated() ? "+" : "");
            countLabel.setText(String.format("%,d of %s", current + 1, total));
        }
        countLabel.setForeground(!query.isEmpty() && !has
                ? UIManager.getColor("Component.error.focusedBorderColor") : UIManager.getColor("Label.disabledForeground"));
    }

    // --- replacing ---------------------------------------------------------------------------------------------

    void setReplaceText(String text) {
        replaceField.setText(text);
    }

    void replaceCurrent() {
        if (!editable || !target.isEditable()) {
            return;
        }
        if (matchesVersion != documentVersion || !matchesQuery.equals(searchField.getText())) {
            searchNow();
        }
        if (current < 0 || current >= matches.size()) {
            return;
        }
        int start = matches.start(current);
        int end = matches.end(current);
        String replacement = replacementFor(snapshot().substring(start, end));
        target.select(start, end);
        target.replaceSelection(replacement);
        anchorOffset = start + replacement.length();
        searchNow();
    }

    void replaceAll() {
        if (!editable || !target.isEditable()) {
            return;
        }
        searchNow();
        if (matches.size() == 0) {
            return;
        }
        String text = snapshot();
        StringBuilder result = new StringBuilder(text.length());
        int last = 0;
        int count = matches.size();
        for (int i = 0; i < count; i++) {
            int start = matches.start(i);
            int end = matches.end(i);
            result.append(text, last, start).append(replacementFor(text.substring(start, end)));
            last = end;
        }
        result.append(text, last, text.length());

        int caret = target.getCaretPosition();
        replaceDocumentText(result.toString());
        target.setCaretPosition(Math.min(caret, target.getDocument().getLength()));
        anchorOffset = target.getCaretPosition();
        searchNow();
        countLabel.setText(String.format("Replaced %,d", count));
    }

    private void replaceDocumentText(String text) {
        boolean atomic = target instanceof RTextArea;
        if (atomic) {
            ((RTextArea) target).beginAtomicEdit();
        }
        try {
            Document doc = target.getDocument();
            if (doc instanceof javax.swing.text.AbstractDocument) {
                ((javax.swing.text.AbstractDocument) doc).replace(0, doc.getLength(), text, null);
            } else {
                doc.remove(0, doc.getLength());
                doc.insertString(0, text, null);
            }
        } catch (BadLocationException e) {
            UISupport.showErrorMessage(e);
        } finally {
            if (atomic) {
                ((RTextArea) target).endAtomicEdit();
            }
        }
    }

    private String replacementFor(String matched) {
        String replacement = replaceField.getText();
        if (!regexButton.isSelected()) {
            return replacement;
        }
        try {
            Matcher m = TextSearch.compile(searchField.getText(), options()).matcher(matched);
            return m.matches() ? m.replaceFirst(replacement) : replacement;
        } catch (RuntimeException e) {
            return replacement;
        }
    }

    // --- highlights --------------------------------------------------------------------------------------------

    private void revealCurrent() {
        int start = matches.start(current);
        int end = matches.end(current);
        try {
            Rectangle2D r = target.modelToView2D(start);
            Rectangle2D e = target.modelToView2D(end);
            if (r != null) {
                Rectangle rect = r.getBounds();
                if (e != null && e.getY() == r.getY()) {
                    rect.add(e.getBounds());
                }
                Rectangle visible = target.getVisibleRect();
                if (!visible.contains(rect)) {
                    // keep the match away from the edges, and out from under the find bar
                    rect.grow(Math.min(200, visible.width / 4), Math.max(visible.height / 3, 0));
                }
                target.scrollRectToVisible(rect);
            }
        } catch (BadLocationException ignore) {
        }
    }

    private void scheduleHighlightUpdate() {
        if (!open || highlightUpdatePending) {
            return;
        }
        highlightUpdatePending = true;
        SwingUtilities.invokeLater(() -> {
            highlightUpdatePending = false;
            updateHighlights();
        });
    }

    private void updateHighlights() {
        removeHighlights();
        if (!open || matches.size() == 0 || matchesVersion != documentVersion) {
            return;
        }
        Highlighter highlighter = target.getHighlighter();
        if (highlighter == null) {
            return;
        }
        int[] range = visibleRange();
        Highlighter.HighlightPainter others = new DefaultHighlighter.DefaultHighlightPainter(matchColor());
        Highlighter.HighlightPainter currentPainter = new DefaultHighlighter.DefaultHighlightPainter(currentMatchColor());
        try {
            int added = 0;
            for (int i = matches.firstEndingAfter(range[0]); i < matches.size() && matches.start(i) < range[1]
                    && added < MAX_VISIBLE_HIGHLIGHTS; i++, added++) {
                if (i != current) {
                    highlightTags.add(highlighter.addHighlight(matches.start(i), matches.end(i), others));
                }
            }
            if (current >= 0 && current < matches.size()) {
                currentHighlightTag = highlighter.addHighlight(matches.start(current), matches.end(current),
                        currentPainter);
            }
        } catch (BadLocationException ignore) {
            // the document changed under us; the document listener schedules a new search
        }
    }

    private void removeHighlights() {
        Highlighter highlighter = target.getHighlighter();
        if (highlighter != null) {
            for (Object tag : highlightTags) {
                highlighter.removeHighlight(tag);
            }
            if (currentHighlightTag != null) {
                highlighter.removeHighlight(currentHighlightTag);
            }
        }
        highlightTags.clear();
        currentHighlightTag = null;
    }

    /**
     * Start and end offsets of the lines currently visible in the editor.
     */
    private int[] visibleRange() {
        Rectangle visible = target.getVisibleRect();
        Document doc = target.getDocument();
        if (visible.isEmpty()) {
            return new int[]{0, doc.getLength()};
        }
        int start = target.viewToModel2D(new Point(0, visible.y));
        int end = target.viewToModel2D(new Point(0, visible.y + visible.height));
        Element root = doc.getDefaultRootElement();
        int firstLine = root.getElementIndex(Math.max(0, start));
        int lastLine = root.getElementIndex(Math.max(0, end));
        return new int[]{root.getElement(firstLine).getStartOffset(), root.getElement(lastLine).getEndOffset()};
    }

    private static Color matchColor() {
        return ModernTheme.isDark() ? new Color(255, 196, 0, 70) : new Color(255, 213, 0, 110);
    }

    private static Color currentMatchColor() {
        return ModernTheme.isDark() ? new Color(255, 140, 0, 170) : new Color(255, 150, 50, 200);
    }

    // --- placement over the editor -----------------------------------------------------------------------------

    private JComponent anchor() {
        Component viewport = SwingUtilities.getAncestorOfClass(JViewport.class, target);
        return viewport instanceof JComponent ? (JComponent) viewport : target;
    }

    private void attach() {
        JRootPane rootPane = SwingUtilities.getRootPane(target);
        if (rootPane == null) {
            return;
        }
        JLayeredPane pane = rootPane.getLayeredPane();
        if (layeredPane != pane) {
            detach();
            layeredPane = pane;
            layeredPane.add(this, JLayeredPane.PALETTE_LAYER);
        }
        reposition();
    }

    private void detach() {
        if (layeredPane != null) {
            Rectangle bounds = getBounds();
            layeredPane.remove(this);
            layeredPane.repaint(bounds);
            layeredPane = null;
        }
    }

    private void reposition() {
        if (layeredPane == null) {
            return;
        }
        JComponent anchor = anchor();
        boolean showing = open && anchor.isShowing();
        setVisible(showing);
        if (!showing) {
            return;
        }
        Rectangle area = SwingUtilities.convertRectangle(anchor, new Rectangle(0, 0, anchor.getWidth(),
                anchor.getHeight()), layeredPane);
        Dimension size = getPreferredSize();
        int width = Math.min(size.width, Math.max(120, area.width - 2 * MARGIN));
        int x = area.x + area.width - width - MARGIN;
        int y = area.y + MARGIN / 2;
        Rectangle old = getBounds();
        setBounds(x, y, width, size.height);
        revalidate();
        layeredPane.repaint(old);
        repaint();
    }

    private void installTargetListeners() {
        target.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                documentChanged();
            }

            public void removeUpdate(DocumentEvent e) {
                documentChanged();
            }

            public void changedUpdate(DocumentEvent e) {
            }
        });
        target.addPropertyChangeListener("document", e -> {
            if (e.getNewValue() instanceof Document) {
                ((Document) e.getNewValue()).addDocumentListener(new DocumentListener() {
                    public void insertUpdate(DocumentEvent ev) {
                        documentChanged();
                    }

                    public void removeUpdate(DocumentEvent ev) {
                        documentChanged();
                    }

                    public void changedUpdate(DocumentEvent ev) {
                    }
                });
                documentChanged();
            }
        });

        final ChangeListener scrollListener = e -> scheduleHighlightUpdate();
        final ComponentAdapter resizeListener = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                reposition();
            }

            @Override
            public void componentMoved(ComponentEvent e) {
                reposition();
            }
        };
        HierarchyListener hierarchyListener = new HierarchyListener() {
            private JViewport viewport;

            public void hierarchyChanged(HierarchyEvent e) {
                JComponent anchor = anchor();
                if (anchor instanceof JViewport && anchor != viewport) {
                    if (viewport != null) {
                        viewport.removeChangeListener(scrollListener);
                        viewport.removeComponentListener(resizeListener);
                    }
                    viewport = (JViewport) anchor;
                    viewport.addChangeListener(scrollListener);
                    viewport.addComponentListener(resizeListener);
                }
                if (!open) {
                    return;
                }
                if ((e.getChangeFlags() & (HierarchyEvent.PARENT_CHANGED | HierarchyEvent.DISPLAYABILITY_CHANGED)) != 0) {
                    JRootPane rootPane = SwingUtilities.getRootPane(target);
                    if (rootPane == null || rootPane.getLayeredPane() != layeredPane) {
                        detach();
                    }
                }
                if (anchor.isShowing()) {
                    attach();
                } else {
                    setVisible(false);
                }
            }
        };
        target.addHierarchyListener(hierarchyListener);
        hierarchyListener.hierarchyChanged(new HierarchyEvent(target, HierarchyEvent.HIERARCHY_CHANGED, target,
                target.getParent()));
        target.addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
            @Override
            public void ancestorMoved(HierarchyEvent e) {
                if (open) {
                    reposition();
                }
            }

            @Override
            public void ancestorResized(HierarchyEvent e) {
                if (open) {
                    reposition();
                }
            }
        });
    }

    // --- keys ------------------------------------------------------------------------------------------------

    private void installKeys() {
        int menu = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        bind(this, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                "find-bar-close", this::close);
        bind(searchField, JComponent.WHEN_FOCUSED, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "find-bar-next",
                this::next);
        bind(searchField, JComponent.WHEN_FOCUSED, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK),
                "find-bar-previous", this::previous);
        bind(replaceField, JComponent.WHEN_FOCUSED, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "find-bar-replace",
                this::replaceCurrent);
        bind(searchField, JComponent.WHEN_FOCUSED, findKeyStroke(), "find-bar-select-all", searchField::selectAll);

        for (JComponent c : new JComponent[]{this, target}) {
            int condition = c == target ? JComponent.WHEN_FOCUSED : JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT;
            bind(c, condition, KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "find-bar-next", this::next);
            bind(c, condition, KeyStroke.getKeyStroke(KeyEvent.VK_F3, InputEvent.SHIFT_DOWN_MASK), "find-bar-previous",
                    this::previous);
            if (UISupport.isMac()) {
                bind(c, condition, KeyStroke.getKeyStroke(KeyEvent.VK_G, menu), "find-bar-next", this::next);
                bind(c, condition, KeyStroke.getKeyStroke(KeyEvent.VK_G, menu | InputEvent.SHIFT_DOWN_MASK),
                        "find-bar-previous", this::previous);
            }
        }
    }

    private static void bind(JComponent component, int condition, KeyStroke key, String name, Runnable action) {
        component.getInputMap(condition).put(key, name);
        component.getActionMap().put(name, new AbstractAction(name) {
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    // --- look ------------------------------------------------------------------------------------------------

    private void setReplaceVisible(boolean visible) {
        replaceToggle.setSelected(visible);
        replaceToggle.setIcon(new ChevronIcon(visible ? ChevronIcon.DOWN : ChevronIcon.RIGHT));
        replaceToggle.setToolTipText(visible ? "Hide replace" : "Show replace");
        replaceRow.setVisible(visible);
        if (open) {
            reposition();
        }
        if (visible) {
            replaceField.requestFocusInWindow();
        }
    }

    private void updateBorder() {
        Color line = UIManager.getColor("Component.borderColor");
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(line == null ? Color.GRAY : line),
                BorderFactory.createEmptyBorder(4, 4, 4, 4)));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (replaceRow != null) {
            updateBorder();
        }
    }

    private static JPanel row() {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setAlignmentX(LEFT_ALIGNMENT);
        return row;
    }

    private static JToggleButton optionToggle(String text, String tooltip) {
        JToggleButton button = new JToggleButton(text);
        button.setToolTipText(tooltip);
        button.setFocusable(false);
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        button.putClientProperty(FlatClientProperties.STYLE, "font: -2; margin: 1,3,1,3");
        return button;
    }

    private static JButton iconButton(Icon icon, String tooltip, java.awt.event.ActionListener listener) {
        JButton button = new JButton(icon);
        button.setToolTipText(tooltip);
        button.setFocusable(false);
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        button.addActionListener(listener);
        return button;
    }

    /**
     * Crisp vector icons, so they look sharp on Retina and high-DPI Windows screens.
     */
    private abstract static class VectorIcon implements Icon {
        public int getIconWidth() {
            return 16;
        }

        public int getIconHeight() {
            return 16;
        }

        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            Color color = UIManager.getColor(c.isEnabled() ? "Label.foreground" : "Label.disabledForeground");
            g2.setColor(color == null ? Color.GRAY : color);
            g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.translate(x, y);
            paint(g2);
            g2.dispose();
        }

        abstract void paint(Graphics2D g);
    }

    private static final class ChevronIcon extends VectorIcon {
        static final int UP = 0;
        static final int DOWN = 1;
        static final int RIGHT = 2;
        private final int direction;

        ChevronIcon(int direction) {
            this.direction = direction;
        }

        void paint(Graphics2D g) {
            Path2D p = new Path2D.Float();
            if (direction == UP) {
                p.moveTo(4, 10);
                p.lineTo(8, 6);
                p.lineTo(12, 10);
            } else if (direction == DOWN) {
                p.moveTo(4, 6);
                p.lineTo(8, 10);
                p.lineTo(12, 6);
            } else {
                p.moveTo(6, 4);
                p.lineTo(10, 8);
                p.lineTo(6, 12);
            }
            g.draw(p);
        }
    }

    private static final class CloseIcon extends VectorIcon {
        void paint(Graphics2D g) {
            g.drawLine(4, 4, 12, 12);
            g.drawLine(12, 4, 4, 12);
        }
    }
}
