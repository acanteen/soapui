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

import com.eviware.soapui.support.ui.ModernTheme;

import javax.swing.ImageIcon;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.net.URL;

/**
 * A bitmap icon that stays readable in dark mode. The legacy icons were drawn for a white background: black and navy
 * glyphs (the SOAP/REST badges, "URL", server boxes) almost disappear on a dark one. In dark mode this icon paints a
 * variant in which every dark pixel is lifted to its light mirror image (see {@link #toDarkVariant}), keeping hue and
 * saturation; mid and bright colours are unchanged. Light mode paints the original. The variant is made once, on
 * first use in dark mode, and the theme is checked on every paint, so a light/dark switch needs no extra work.
 */
public class ThemedImageIcon extends ImageIcon {
    /**
     * Pixels whose perceived brightness (WCAG relative luminance) is below this are lightened; brighter pixels are
     * left alone. The pivot is continuous: a pixel just below it changes very little.
     */
    static final double PIVOT = 0.18;
    private static final int MAX_SIZE = 32;

    private transient Image darkVariant;

    public ThemedImageIcon(URL location) {
        super(location);
    }

    /** Brand artwork (the SoapUI and trial logos, splash images) keeps its own colours in both themes. */
    public static boolean shouldAdapt(String path) {
        return path == null || !path.toLowerCase().matches(".*(soapui-os|trial|logo|splash).*");
    }

    @Override
    public synchronized void paintIcon(Component c, Graphics g, int x, int y) {
        if (ModernTheme.isDark() && getIconWidth() > 0 && getIconWidth() <= MAX_SIZE && getIconHeight() <= MAX_SIZE) {
            if (darkVariant == null) {
                darkVariant = toDarkVariant(getImage(), getIconWidth(), getIconHeight());
            }
            g.drawImage(darkVariant, x, y, getImageObserver() == null ? c : getImageObserver());
        } else {
            super.paintIcon(c, g, x, y);
        }
    }

    static BufferedImage toDarkVariant(Image source, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics g = image.getGraphics();
        g.drawImage(source, 0, 0, null);
        g.dispose();
        if (isGlyphOnLightChip(image)) {
            return image;
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, lift(image.getRGB(x, y)));
            }
        }
        return image;
    }

    /**
     * Icons drawn as a dark glyph on their own bright chip (plus, minus, the "e" badge, the green "valid request"
     * badges) are readable on any background; lifting the glyph would only lower its contrast against the chip.
     */
    static boolean isGlyphOnLightChip(BufferedImage image) {
        int opaque = 0, light = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                if ((argb >>> 24) < 128) {
                    continue;
                }
                opaque++;
                if (luminance(((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f) > 0.4) {
                    light++;
                }
            }
        }
        // a chip is a bright area covering a good part of the icon; thin glyphs with bright edges are not chips
        return opaque > 0 && light >= image.getWidth() * image.getHeight() * 0.25;
    }

    /**
     * Lightens a dark pixel, keeping its hue and saturation, until its luminance is mirrored above {@link #PIVOT}
     * (black becomes light grey, navy and pure blue become light blue). Luminance rather than HSL lightness decides,
     * because a saturated blue counts as "mid" in HSL but is nearly invisible on a dark background.
     */
    static int lift(int argb) {
        int alpha = argb >>> 24;
        if (alpha == 0) {
            return argb;
        }
        float r = ((argb >> 16) & 255) / 255f, g = ((argb >> 8) & 255) / 255f, b = (argb & 255) / 255f;
        double y = luminance(r, g, b);
        if (y >= PIVOT) {
            return argb;
        }
        double target = Math.min(0.75, PIVOT + (PIVOT - y) * 1.5);
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2;
        float d = max - min;
        float h = 0, s = 0;
        if (d > 0) {
            s = d / (1 - Math.abs(2 * l - 1));
            if (max == r) {
                h = ((g - b) / d + 6) % 6;
            } else if (max == g) {
                h = (b - r) / d + 2;
            } else {
                h = (r - g) / d + 4;
            }
            h /= 6;
        }
        if (max < 0.15f) {
            // the hue of a near-black pixel is noise; lift it as neutral grey
            s = 0;
        }
        // luminance grows with HSL lightness for a fixed hue and saturation: search for the lightness that hits it
        float lo = l, hi = 1f;
        float[] rgb = new float[3];
        for (int i = 0; i < 16; i++) {
            float mid = (lo + hi) / 2;
            hsl(h, s, mid, rgb);
            if (luminance(rgb[0], rgb[1], rgb[2]) < target) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        hsl(h, s, hi, rgb);
        return (alpha << 24) | (clamp(Math.round(255 * rgb[0])) << 16) | (clamp(Math.round(255 * rgb[1])) << 8)
                | clamp(Math.round(255 * rgb[2]));
    }

    private static double luminance(float r, float g, float b) {
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);
    }

    private static double linear(float c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static void hsl(float h, float s, float l, float[] out) {
        float q = l < 0.5f ? l * (1 + s) : l + s - l * s;
        float p = 2 * l - q;
        out[0] = hue(p, q, h + 1f / 3);
        out[1] = hue(p, q, h);
        out[2] = hue(p, q, h - 1f / 3);
    }

    private static float hue(float p, float q, float t) {
        if (t < 0) {
            t += 1;
        }
        if (t > 1) {
            t -= 1;
        }
        if (t < 1f / 6) {
            return p + (q - p) * 6 * t;
        }
        if (t < 0.5f) {
            return q;
        }
        if (t < 2f / 3) {
            return p + (q - p) * (2f / 3 - t) * 6;
        }
        return p;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
