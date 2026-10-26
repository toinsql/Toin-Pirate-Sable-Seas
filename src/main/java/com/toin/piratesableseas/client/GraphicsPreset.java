package com.toin.piratesableseas.client;

/**
 * Graphics quality presets for ocean wave LOD mesh rendering, foam distance,
 * and wave simulation octave count.
 */
public enum GraphicsPreset {
    LOW(8, 24, 128, 24, 3),
    MEDIUM(16, 48, 256, 64, 4),
    HIGH(24, 64, 384, 128, 6),
    ULTRA(32, 96, 512, 256, 8),
    CUSTOM(24, 64, 384, 128, 6);

    public final int nearRadius;
    public final int midRadius;
    public final int farDistance;
    public final int foamDistance;
    public final int farOctaves;

    GraphicsPreset(int nearRadius, int midRadius, int farDistance, int foamDistance, int farOctaves) {
        this.nearRadius = nearRadius;
        this.midRadius = midRadius;
        this.farDistance = farDistance;
        this.foamDistance = foamDistance;
        this.farOctaves = farOctaves;
    }
}
