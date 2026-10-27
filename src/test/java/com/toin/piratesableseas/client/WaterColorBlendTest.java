package com.toin.piratesableseas.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterColorBlendTest {

    @Test
    @DisplayName("t=0 gives a, t=1 gives b, out-of-range t clamps safely")
    void testEndpointsAndClamping() {
        int colorA = 0x3F76E4;
        int colorB = 0x050533;

        assertEquals(colorA, WaterColorBlend.lerpRgb(colorA, colorB, 0.0f));
        assertEquals(colorA, WaterColorBlend.lerpRgb(colorA, colorB, -0.5f));
        assertEquals(colorB, WaterColorBlend.lerpRgb(colorA, colorB, 1.0f));
        assertEquals(colorB, WaterColorBlend.lerpRgb(colorA, colorB, 1.5f));
        assertEquals(colorA, WaterColorBlend.lerpRgb(colorA, colorB, Float.NaN));
    }

    @Test
    @DisplayName("t=0.5 is the per-channel average")
    void testHalfInterpolation() {
        int a = 0x102030;
        int b = 0x306090;

        int blended = WaterColorBlend.lerpRgb(a, b, 0.5f);

        int rBlended = (blended >> 16) & 0xFF;
        int gBlended = (blended >> 8) & 0xFF;
        int bBlended = blended & 0xFF;

        assertEquals((0x10 + 0x30) / 2, rBlended);
        assertEquals((0x20 + 0x60) / 2, gBlended);
        assertEquals((0x30 + 0x90) / 2, bBlended);
        assertEquals(0x204060, blended);

        // Test with odd channel differences where rounding occurs
        int c1 = 0x000000;
        int c2 = 0x010305;
        int blendedOdd = WaterColorBlend.lerpRgb(c1, c2, 0.5f);
        int rOdd = (blendedOdd >> 16) & 0xFF;
        int gOdd = (blendedOdd >> 8) & 0xFF;
        int bOdd = blendedOdd & 0xFF;

        assertEquals(Math.round(1 * 0.5f), rOdd);
        assertEquals(Math.round(3 * 0.5f), gOdd);
        assertEquals(Math.round(5 * 0.5f), bOdd);
    }

    @Test
    @DisplayName("Channels never overflow beyond [0, 255]")
    void testChannelsNeverOverflow() {
        int black = 0x000000;
        int white = 0xFFFFFF;

        for (float t = -1.0f; t <= 2.0f; t += 0.1f) {
            int blended = WaterColorBlend.lerpRgb(black, white, t);
            int r = (blended >> 16) & 0xFF;
            int g = (blended >> 8) & 0xFF;
            int b = blended & 0xFF;

            assertTrue(r >= 0 && r <= 255, "Red channel overflow: " + r);
            assertTrue(g >= 0 && g <= 255, "Green channel overflow: " + g);
            assertTrue(b >= 0 && b <= 255, "Blue channel overflow: " + b);
            assertTrue(blended >= 0 && blended <= 0xFFFFFF, "Packed color overflow: " + Integer.toHexString(blended));
        }
    }
}
