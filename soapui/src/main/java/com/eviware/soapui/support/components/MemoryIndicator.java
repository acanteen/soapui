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

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Small toolbar label showing how much of the Java heap SoapUI is using, e.g. "Memory 812 MB / 4.0 GB". It turns
 * orange above 75% and red above 90%, which is usually the moment the UI starts to stutter. It updates every two
 * seconds on the EDT, only while it is showing.
 */
public class MemoryIndicator extends JLabel {
    private static final int REFRESH_MILLIS = 2000;
    private static final long MB = 1024L * 1024L;

    private final Timer timer = new Timer(REFRESH_MILLIS, e -> refresh());
    private Runnable clickAction;

    public MemoryIndicator() {
        setHorizontalAlignment(SwingConstants.RIGHT);
        setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        putClientProperty(FlatClientProperties.STYLE, "font: -1");
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) {
                    refresh();
                    timer.start();
                } else {
                    timer.stop();
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (clickAction != null) {
                    clickAction.run();
                }
            }
        });
        refresh();
    }

    /**
     * Action to run when the label is clicked, for example to open the memory log.
     */
    public void setClickAction(Runnable clickAction) {
        this.clickAction = clickAction;
        setCursor(clickAction == null ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    void refresh() {
        Runtime runtime = Runtime.getRuntime();
        long max = runtime.maxMemory();
        long used = runtime.totalMemory() - runtime.freeMemory();
        double ratio = max > 0 && max != Long.MAX_VALUE ? (double) used / max : 0;

        setText("Memory " + format(used) + " / " + format(max));
        setToolTipText(String.format("Java heap: %s used of %s (%d%%), %s reserved%s", format(used), format(max),
                Math.round(ratio * 100), format(runtime.totalMemory()),
                clickAction == null ? "" : ". Click to open the memory log."));

        if (ratio >= 0.9) {
            setForeground(new Color(220, 53, 69));
        } else if (ratio >= 0.75) {
            setForeground(new Color(230, 145, 30));
        } else {
            setForeground(UIManager.getColor("Label.disabledForeground"));
        }
    }

    @Override
    public java.awt.Dimension getPreferredSize() {
        // size for the widest text it can show, so the toolbar does not cut it off or jump around
        java.awt.Dimension size = super.getPreferredSize();
        java.awt.Insets insets = getInsets();
        int width = getFontMetrics(getFont()).stringWidth("Memory 9999 MB / 99.9 GB") + insets.left + insets.right;
        return new java.awt.Dimension(Math.max(size.width, width), size.height);
    }

    @Override
    public java.awt.Dimension getMaximumSize() {
        return getPreferredSize();
    }

    static String format(long bytes) {
        if (bytes >= 1024 * MB) {
            return String.format("%.1f GB", bytes / (1024.0 * MB));
        }
        return (bytes / MB) + " MB";
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (timer != null) {
            refresh();
        }
    }
}
