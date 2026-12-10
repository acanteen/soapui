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
package com.eviware.soapui.support.log;

import com.eviware.soapui.support.components.Inspector;
import com.eviware.soapui.support.components.JComponentInspector;

import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shows a red count on a log tab (for example "error log") for entries that arrived while that log was not open, so
 * errors are noticed even when the log panel is collapsed. The count clears when the user opens the log.
 * <p>
 * The badge is drawn as the tab's icon, not added to its title, because other code looks log tabs up by title.
 */
public class LogBadge {
    private static final Color BADGE_COLOR = new Color(220, 53, 69);

    private final InspectorLog4JMonitor monitor;
    private final JComponentInspector<JLogList> inspector;
    private final AtomicInteger unseen = new AtomicInteger();
    private final AtomicBoolean updatePending = new AtomicBoolean();
    private final Timer seenCheck;
    private int shownCount;

    private LogBadge(InspectorLog4JMonitor monitor, JComponentInspector<JLogList> inspector) {
        this.monitor = monitor;
        this.inspector = inspector;
        seenCheck = new Timer(1000, e -> clearIfOpen());
    }

    /**
     * Adds a badge to the log tab with the given title. Does nothing if there is no such log tab.
     */
    @SuppressWarnings("unchecked")
    public static LogBadge install(InspectorLog4JMonitor monitor, String logTitle) {
        Inspector found = monitor.getInspectorByTitle(logTitle);
        if (!(found instanceof JComponentInspector) || !(found.getComponent() instanceof JLogList)) {
            return null;
        }
        JComponentInspector<JLogList> inspector = (JComponentInspector<JLogList>) found;
        LogBadge badge = new LogBadge(monitor, inspector);
        inspector.getComponent().setLineListener(badge::lineAdded);
        return badge;
    }

    /**
     * Called for every log entry, on any thread.
     */
    void lineAdded() {
        unseen.incrementAndGet();
        if (updatePending.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                updatePending.set(false);
                update();
            });
        }
    }

    public int getUnseenCount() {
        return unseen.get();
    }

    private boolean isOpen() {
        return monitor.getCurrentInspector() == inspector && inspector.getComponent().isShowing();
    }

    private void clearIfOpen() {
        if (isOpen()) {
            unseen.set(0);
            update();
        }
    }

    private void update() {
        if (isOpen()) {
            unseen.set(0);
        }
        int count = unseen.get();
        if (count == shownCount) {
            return;
        }
        shownCount = count;
        inspector.setIcon(count == 0 ? null : createBadgeIcon(count));
        if (count > 0) {
            seenCheck.start();
        } else {
            seenCheck.stop();
        }
    }

    static ImageIcon createBadgeIcon(int count) {
        String text = count > 99 ? "99+" : String.valueOf(count);
        Image base = paintBadge(text, 1);
        Image retina = paintBadge(text, 2);
        return new ImageIcon(new BaseMultiResolutionImage(base, retina));
    }

    private static BufferedImage paintBadge(String text, int scale) {
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, 10 * scale);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = probe.createGraphics();
        FontMetrics fm = pg.getFontMetrics(font);
        pg.dispose();

        int height = 14 * scale;
        int width = Math.max(height, fm.stringWidth(text) + 8 * scale);
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(BADGE_COLOR);
        g.fillRoundRect(0, 0, width, height, height, height);
        g.setColor(Color.WHITE);
        g.setFont(font);
        g.drawString(text, (width - fm.stringWidth(text)) / 2, (height - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
        return img;
    }
}
