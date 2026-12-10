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

package com.eviware.soapui.support.ui;

import com.eviware.soapui.support.DescriptionPanel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The colours that do not come from the look and feel must follow a switch between light and dark mode.
 */
public class ModernThemeColorsTest {
    private ModernTheme.ThemeMode original;

    @Before
    public void rememberTheme() {
        original = ModernTheme.getCurrentMode();
    }

    @After
    public void restoreTheme() throws Exception {
        SwingUtilities.invokeAndWait(() -> ModernTheme.applyTheme(original));
    }

    private static void apply(ModernTheme.ThemeMode mode) throws Exception {
        SwingUtilities.invokeAndWait(() -> ModernTheme.applyTheme(mode));
    }

    private static int paintedWith(Color color) {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, 4, 4);
        g.dispose();
        return image.getRGB(1, 1) & 0xFFFFFF;
    }

    private static double luminance(int rgb) {
        return (0.2126 * ((rgb >> 16) & 255) + 0.7152 * ((rgb >> 8) & 255) + 0.0722 * (rgb & 255)) / 255;
    }

    @Test
    public void adaptiveColourPaintsTheValueOfTheCurrentTheme() throws Exception {
        Color light = new Color(250, 250, 250);
        Color dark = new Color(20, 20, 20);
        Color adaptive = ModernTheme.adaptive(light, dark);

        apply(ModernTheme.ThemeMode.LIGHT);
        assertEquals(light.getRGB() & 0xFFFFFF, paintedWith(adaptive));

        // the same object, kept in a field, changes with the theme
        apply(ModernTheme.ThemeMode.DARK);
        assertEquals(dark.getRGB() & 0xFFFFFF, paintedWith(adaptive));
        assertEquals(dark.getRed(), adaptive.getRed());
    }

    @Test
    public void separatorBorderIsPaintedInTheCurrentBorderColour() throws Exception {
        for (ModernTheme.ThemeMode mode : ModernTheme.ThemeMode.values()) {
            apply(mode);
            JPanel panel = new JPanel();
            panel.setSize(40, 10);
            BufferedImage image = new BufferedImage(40, 10, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            ModernTheme.createSeparatorBorder(0, 0, 1, 0).paintBorder(panel, g, 0, 0, 40, 10);
            g.dispose();
            // the macOS themes use a translucent border colour: compare with it blended over the black image
            Color border = ModernTheme.getBorderColor();
            double alpha = border.getAlpha() / 255.0;
            int expected = new Color((int) Math.round(border.getRed() * alpha), (int) Math.round(border.getGreen() * alpha),
                    (int) Math.round(border.getBlue() * alpha)).getRGB() & 0xFFFFFF;
            int painted = image.getRGB(20, 9) & 0xFFFFFF;
            for (int shift = 0; shift <= 16; shift += 8) {
                assertTrue(mode + " painted " + Integer.toHexString(painted) + ", expected " + Integer.toHexString(expected),
                        Math.abs(((painted >> shift) & 255) - ((expected >> shift) & 255)) <= 1);
            }
            assertEquals(mode + " no line above the border", 0, image.getRGB(20, 5) & 0xFFFFFF);
        }
    }

    @Test
    public void dialogHeaderIsDarkInDarkModeAndLightInLightMode() throws Exception {
        for (ModernTheme.ThemeMode mode : ModernTheme.ThemeMode.values()) {
            apply(mode);
            final BufferedImage image = new BufferedImage(300, 60, BufferedImage.TYPE_INT_RGB);
            SwingUtilities.invokeAndWait(() -> {
                DescriptionPanel header = new DescriptionPanel("Switch Window", "Select the window to switch to", null);
                header.setSize(300, 60);
                header.doLayout();
                Graphics2D g = image.createGraphics();
                header.paint(g);
                g.dispose();
            });
            // the left edge used to be painted white whatever the theme
            for (int x : new int[]{2, 150, 297}) {
                double l = luminance(image.getRGB(x, 30));
                assertTrue(mode + " header at x=" + x + " has luminance " + l,
                        mode == ModernTheme.ThemeMode.DARK ? l < 0.35 : l > 0.75);
            }
        }
    }

    @Test
    public void semanticTextColoursAreReadableOnTheirBackground() throws Exception {
        for (ModernTheme.ThemeMode mode : ModernTheme.ThemeMode.values()) {
            apply(mode);
            int background = ModernTheme.getEditorBackground().getRGB();
            for (Color c : new Color[]{ModernTheme.getLinkColor(), ModernTheme.getHintColor(), ModernTheme.getSuccessColor(),
                    ModernTheme.getFailureColor(), ModernTheme.getWarningColor(), ModernTheme.getInfoColor()}) {
                double ratio = contrast(c.getRGB(), background);
                assertTrue(mode + " " + c + " contrast " + ratio, ratio >= 4.5);
            }
        }
    }

    private static double contrast(int a, int b) {
        double la = relative(a), lb = relative(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double relative(int rgb) {
        double sum = 0;
        double[] weights = {0.2126, 0.7152, 0.0722};
        int[] channels = {(rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255};
        for (int i = 0; i < 3; i++) {
            double s = channels[i] / 255.0;
            sum += weights[i] * (s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4));
        }
        return sum;
    }
}
