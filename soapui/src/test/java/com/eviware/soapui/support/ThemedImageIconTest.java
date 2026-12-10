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

package com.eviware.soapui.support;

import org.junit.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ThemedImageIconTest {

    private static double luminance(int rgb) {
        double sum = 0;
        double[] weights = {0.2126, 0.7152, 0.0722};
        int[] channels = {(rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255};
        for (int i = 0; i < 3; i++) {
            double s = channels[i] / 255.0;
            sum += weights[i] * (s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4));
        }
        return sum;
    }

    private static double contrastOnDark(int rgb) {
        double dark = luminance(new Color(30, 31, 34).getRGB());
        return (luminance(rgb) + 0.05) / (dark + 0.05);
    }

    @Test
    public void darkGlyphsBecomeReadableOnTheDarkBackground() {
        for (Color c : new Color[]{Color.BLACK, new Color(0, 0, 128), new Color(0, 0, 255), new Color(64, 64, 64)}) {
            int lifted = ThemedImageIcon.lift(c.getRGB());
            assertTrue(c + " -> " + new Color(lifted) + " contrast " + contrastOnDark(lifted), contrastOnDark(lifted) >= 4.5);
        }
    }

    @Test
    public void hueIsKeptAndNearBlackStaysNeutral() {
        Color navy = new Color(ThemedImageIcon.lift(new Color(0, 0, 128).getRGB()));
        assertTrue("navy stays blue: " + navy, navy.getBlue() > navy.getRed() && navy.getBlue() > navy.getGreen());
        Color black = new Color(ThemedImageIcon.lift(Color.BLACK.getRGB()));
        assertEquals(black.getRed(), black.getBlue());
        assertEquals(black.getRed(), black.getGreen());
    }

    @Test
    public void brightAndTransparentPixelsAreUnchanged() {
        for (Color c : new Color[]{Color.WHITE, new Color(255, 60, 60), new Color(96, 165, 250), new Color(0, 200, 0)}) {
            assertEquals(c.toString(), c.getRGB(), ThemedImageIcon.lift(c.getRGB()));
        }
        // just below the pivot a pixel changes only a little (the mapping is continuous)
        Color red = new Color(220, 38, 38);
        Color nudged = new Color(ThemedImageIcon.lift(red.getRGB()));
        assertTrue(nudged.toString(), Math.abs(nudged.getRed() - red.getRed()) <= 30
                && Math.abs(nudged.getGreen() - red.getGreen()) <= 30 && Math.abs(nudged.getBlue() - red.getBlue()) <= 30);
        assertEquals(0x00000000, ThemedImageIcon.lift(0x00000000));
        // alpha is kept
        assertEquals(0x80, ThemedImageIcon.lift(0x80000000) >>> 24);
    }

    @Test
    public void glyphOnALightChipIsLeftAlone() {
        BufferedImage chip = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 2; y < 14; y++) {
            for (int x = 2; x < 14; x++) {
                chip.setRGB(x, y, x == 8 ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
            }
        }
        assertTrue(ThemedImageIcon.isGlyphOnLightChip(chip));
        assertEquals(Color.BLACK.getRGB(), ThemedImageIcon.toDarkVariant(chip, 16, 16).getRGB(8, 8));

        BufferedImage glyph = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 2; y < 14; y++) {
            glyph.setRGB(8, y, Color.BLACK.getRGB());
        }
        assertFalse(ThemedImageIcon.isGlyphOnLightChip(glyph));
        assertTrue(luminance(ThemedImageIcon.toDarkVariant(glyph, 16, 16).getRGB(8, 8)) > 0.3);
    }

    @Test
    public void brandArtworkIsNotAdapted() {
        assertFalse(ThemedImageIcon.shouldAdapt("/SoapUI-OS_16-16.png"));
        assertFalse(ThemedImageIcon.shouldAdapt("/Trial_20-20.png"));
        assertTrue(ThemedImageIcon.shouldAdapt("/set_endpoint.gif"));
    }
}
