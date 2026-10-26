package com.toin.piratesableseas.client;

import com.toin.piratesableseas.SableSeasConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure unit tests verifying graphics quality presets and radial distance invariants.
 */
public class GraphicsPresetTest {

    @Test
    @DisplayName("All presets satisfy invariant nearRadius < midRadius < farDistance")
    public void testPresetDistanceOrdering() {
        for (GraphicsPreset preset : GraphicsPreset.values()) {
            assertTrue(
                    preset.nearRadius < preset.midRadius,
                    preset.name() + ": nearRadius (" + preset.nearRadius + ") must be < midRadius (" + preset.midRadius + ")"
            );
            assertTrue(
                    preset.midRadius < preset.farDistance,
                    preset.name() + ": midRadius (" + preset.midRadius + ") must be < farDistance (" + preset.farDistance + ")"
            );
        }
    }

    @Test
    @DisplayName("Preset exact values match specification")
    public void testPresetExactValues() {
        // LOW
        assertEquals(8, GraphicsPreset.LOW.nearRadius);
        assertEquals(24, GraphicsPreset.LOW.midRadius);
        assertEquals(128, GraphicsPreset.LOW.farDistance);
        assertEquals(24, GraphicsPreset.LOW.foamDistance);
        assertEquals(3, GraphicsPreset.LOW.farOctaves);

        // MEDIUM
        assertEquals(16, GraphicsPreset.MEDIUM.nearRadius);
        assertEquals(48, GraphicsPreset.MEDIUM.midRadius);
        assertEquals(256, GraphicsPreset.MEDIUM.farDistance);
        assertEquals(64, GraphicsPreset.MEDIUM.foamDistance);
        assertEquals(4, GraphicsPreset.MEDIUM.farOctaves);

        // HIGH
        assertEquals(24, GraphicsPreset.HIGH.nearRadius);
        assertEquals(64, GraphicsPreset.HIGH.midRadius);
        assertEquals(384, GraphicsPreset.HIGH.farDistance);
        assertEquals(128, GraphicsPreset.HIGH.foamDistance);
        assertEquals(6, GraphicsPreset.HIGH.farOctaves);

        // ULTRA
        assertEquals(32, GraphicsPreset.ULTRA.nearRadius);
        assertEquals(96, GraphicsPreset.ULTRA.midRadius);
        assertEquals(512, GraphicsPreset.ULTRA.farDistance);
        assertEquals(256, GraphicsPreset.ULTRA.foamDistance);
        assertEquals(8, GraphicsPreset.ULTRA.farOctaves);

        // CUSTOM placeholders match HIGH
        assertEquals(24, GraphicsPreset.CUSTOM.nearRadius);
        assertEquals(64, GraphicsPreset.CUSTOM.midRadius);
        assertEquals(384, GraphicsPreset.CUSTOM.farDistance);
        assertEquals(128, GraphicsPreset.CUSTOM.foamDistance);
        assertEquals(6, GraphicsPreset.CUSTOM.farOctaves);
    }

    @Test
    @DisplayName("Resolved clamping helpers guarantee strict monotonic ordering")
    public void testResolvedClampingHelpers() {
        // If raw mid is smaller than or equal to near, mid is clamped to near + 1
        assertEquals(25, SableSeasConfig.Resolved.clampMidRadius(24, 20));
        assertEquals(25, SableSeasConfig.Resolved.clampMidRadius(24, 24));
        assertEquals(30, SableSeasConfig.Resolved.clampMidRadius(24, 30));

        // If raw far is smaller than or equal to mid, far is clamped to mid + 1
        assertEquals(65, SableSeasConfig.Resolved.clampFarDistance(64, 50));
        assertEquals(65, SableSeasConfig.Resolved.clampFarDistance(64, 64));
        assertEquals(100, SableSeasConfig.Resolved.clampFarDistance(64, 100));
    }

    @Test
    @DisplayName("Resolved getters satisfy ordering invariant")
    public void testResolvedGettersInvariant() {
        int near = SableSeasConfig.Resolved.nearRadius();
        int mid = SableSeasConfig.Resolved.midRadius();
        int far = SableSeasConfig.Resolved.farDistance();

        assertTrue(near < mid, "Resolved nearRadius (" + near + ") must be < midRadius (" + mid + ")");
        assertTrue(mid < far, "Resolved midRadius (" + mid + ") must be < farDistance (" + far + ")");
    }
}
