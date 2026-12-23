package com.toin.piratesableseas.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterColorBlendTest {

    @Test
    void boundedGridMatchesFullGridAcrossSnapBoundaryAndOuterClamp() {
        int[] reads = {0};
        var limited = new BiomeWaterColorGrid((x, z) -> {
            reads[0]++;
            return biomeColor(x, z);
        });
        var full = new BiomeWaterColorGrid(WaterColorBlendTest::biomeColor);
        int centerX = -256, centerZ = 96;
        limited.refresh(centerX, centerZ, 128);
        full.refresh(centerX, centerZ, 512);
        assertEquals(1_521, reads[0]);
        int prefetched = reads[0];

        for (int x = -144; x <= 144; x += 3) {
            for (int z = -144; z <= 144; z += 5) {
                assertEquals(full.sample(centerX + x, centerZ + z), limited.sample(centerX + x, centerZ + z));
            }
        }
        assertEquals(prefetched, reads[0], "A render snap crossing must stay inside the prefetched rows");
        for (float x : new float[]{-513, -152.5f, 152, 155.5f, 511.75f, 520}) {
            for (float z : new float[]{-514, -155.125f, 15.25f, 155.5f, 512.25f}) {
                assertEquals(full.sample(centerX + x, centerZ + z), limited.sample(centerX + x, centerZ + z));
            }
        }
        assertTrue(reads[0] > prefetched, "Outlying tint queries use the same original lattice coordinates");
    }

    @Test
    void distantGapsUseLocalTintUntilRealBiomeArrives() {
        int warm = 0x43D5EE, blue = 0x3F76E4;
        int[] incoming = {BiomeWaterColorGrid.MISSING};
        var grid = new BiomeWaterColorGrid((x, z) -> x < -64 ? blue : x < 80 ? warm : incoming[0]);
        grid.refresh(0, 0, 128);
        assertEquals(blue, grid.sample(-128, 0));
        assertEquals(warm, grid.sample(76, 0));
        assertEquals(warm, grid.sample(128, -128));
        assertEquals(warm, grid.sample(160, 0));
        incoming[0] = blue;
        grid.refresh(0, 0, 128);
        assertEquals(blue, grid.sample(128, -128));
        assertEquals(WaterColorBlend.lerpRgb(warm, blue, 0.5f), grid.sample(76, 0));
    }

    @Test
    void emptyRefreshCannotReuseTintFromPreviousWorld() {
        var grid = new BiomeWaterColorGrid((x, z) -> x < 0 ? 0x43D5EE : BiomeWaterColorGrid.MISSING);
        grid.refresh(-128, 0, 64);
        grid.refresh(128, 0, 64);
        assertEquals(0x3F76E4, grid.sample(128, 0));
    }

    private static int biomeColor(int x, int z) {
        return (Integer.rotateLeft(x * 31, 12) ^ z * 17) & 0x00ff_ffff;
    }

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
