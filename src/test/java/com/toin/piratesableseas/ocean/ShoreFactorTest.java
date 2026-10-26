package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for OceanEnvironment shoreline factor computation and parameter clamping.
 */
public class ShoreFactorTest {

    @BeforeEach
    public void setup() {
        OceanEnvironment.setFlatRadius(OceanEnvironment.DEFAULT_FLAT_RADIUS);
        OceanEnvironment.setBlendWidth(OceanEnvironment.DEFAULT_BLEND_WIDTH);
        OceanEnvironment.setMinFactor(OceanEnvironment.DEFAULT_MIN_FACTOR);
        OceanEnvironment.setFalloffRadius(OceanEnvironment.DEFAULT_FALLOFF_RADIUS);
    }

    @Test
    @DisplayName("Factor is 0 at dist 0 and at dist == flat")
    public void testFactorZeroAtShoreAndFlat() {
        double flat = 1.5;
        double blend = 2.0;
        double min = 0.45;
        double falloff = 24.0;

        assertEquals(0.0f, OceanEnvironment.shoreFactorForDistance(0.0, flat, blend, min, falloff), 1e-6f);
        assertEquals(0.0f, OceanEnvironment.shoreFactorForDistance(flat, flat, blend, min, falloff), 1e-6f);

        // Convenience overload using static fields
        assertEquals(0.0f, OceanEnvironment.shoreFactorForDistance(0.0), 1e-6f);
        assertEquals(0.0f, OceanEnvironment.shoreFactorForDistance(OceanEnvironment.getFlatRadius()), 1e-6f);
    }

    @Test
    @DisplayName("Factor is monotonic non-decreasing over dist 0..40")
    public void testFactorMonotonicNonDecreasing() {
        float prev = -1.0f;
        for (double dist = 0.0; dist <= 40.0; dist += 0.05) {
            float factor = OceanEnvironment.shoreFactorForDistance(dist);
            assertTrue(factor >= prev, "Factor must be non-decreasing: at dist=" + dist + " got " + factor + " < prev " + prev);
            prev = factor;
        }
    }

    @Test
    @DisplayName("Factor at dist 100 equals 1.0 (within 1e-4)")
    public void testFactorAtDistance100IsOne() {
        assertEquals(1.0f, OceanEnvironment.shoreFactorForDistance(100.0), 1e-4);
        assertEquals(1.0f, OceanEnvironment.shoreFactorForDistance(100.0, 1.5, 2.0, 0.45, 24.0), 1e-4);
    }

    @Test
    @DisplayName("Factor at dist = flat + blend is approximately min + (1-min)*smoothstep(0, falloff, dist) (within 1e-3)")
    public void testFactorAtFlatPlusBlendMatchesAttenuated() {
        double flat = 1.5;
        double blend = 2.0;
        double min = 0.45;
        double falloff = 24.0;
        double dist = flat + blend;

        float actual = OceanEnvironment.shoreFactorForDistance(dist, flat, blend, min, falloff);

        double t = Math.clamp(dist / falloff, 0.0, 1.0);
        double smooth = t * t * (3.0 - 2.0 * t);
        double expected = min + (1.0 - min) * smooth;

        assertEquals(expected, actual, 1e-3);
    }

    @Test
    @DisplayName("With min=0.45 the factor never drops below 0.4 once dist >= flat + blend")
    public void testFactorNeverDropsBelowFloorAfterBlend() {
        double flat = 1.5;
        double blend = 2.0;
        double min = 0.45;
        double falloff = 24.0;

        for (double dist = flat + blend; dist <= 100.0; dist += 0.25) {
            float factor = OceanEnvironment.shoreFactorForDistance(dist, flat, blend, min, falloff);
            assertTrue(factor >= 0.4f, "Factor at dist=" + dist + " was " + factor + ", expected >= 0.4");
        }
    }

    @Test
    @DisplayName("Parameter setters clamp bounds and shorelineRadius delegates to falloffRadius")
    public void testParameterClampingAndDelegation() {
        // flatRadius: 0.5 .. 4.0
        OceanEnvironment.setFlatRadius(0.1);
        assertEquals(0.5, OceanEnvironment.getFlatRadius(), 1e-6);
        OceanEnvironment.setFlatRadius(10.0);
        assertEquals(4.0, OceanEnvironment.getFlatRadius(), 1e-6);

        // blendWidth: 0.5 .. 8.0
        OceanEnvironment.setBlendWidth(0.1);
        assertEquals(0.5, OceanEnvironment.getBlendWidth(), 1e-6);
        OceanEnvironment.setBlendWidth(20.0);
        assertEquals(8.0, OceanEnvironment.getBlendWidth(), 1e-6);

        // minFactor: 0.0 .. 1.0
        OceanEnvironment.setMinFactor(-0.5);
        assertEquals(0.0, OceanEnvironment.getMinFactor(), 1e-6);
        OceanEnvironment.setMinFactor(1.5);
        assertEquals(1.0, OceanEnvironment.getMinFactor(), 1e-6);

        // falloffRadius: 4.0 .. 64.0
        OceanEnvironment.setFalloffRadius(1.0);
        assertEquals(4.0, OceanEnvironment.getFalloffRadius(), 1e-6);
        OceanEnvironment.setFalloffRadius(100.0);
        assertEquals(64.0, OceanEnvironment.getFalloffRadius(), 1e-6);

        // shorelineRadius delegates to falloffRadius
        OceanEnvironment.setShorelineRadius(16.0);
        assertEquals(16.0, OceanEnvironment.getShorelineRadius(), 1e-6);
        assertEquals(16.0, OceanEnvironment.getFalloffRadius(), 1e-6);

        OceanEnvironment.setShorelineRadius(2.0); // Clamped by setFalloffRadius to 4.0
        assertEquals(4.0, OceanEnvironment.getShorelineRadius(), 1e-6);
        assertEquals(4.0, OceanEnvironment.getFalloffRadius(), 1e-6);
    }
}
