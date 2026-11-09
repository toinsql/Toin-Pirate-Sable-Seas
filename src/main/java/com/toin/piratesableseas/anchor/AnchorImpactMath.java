package com.toin.piratesableseas.anchor;

/** Camera impulse at an anchor impact, in degrees and ticks. */
public final class AnchorImpactMath {
    public record Shake(float amplitude, int durationTicks) {}

    private AnchorImpactMath() {}

    public static Shake shake(AnchorSize size, boolean underwater, double distance) {
        if (size == null || !Double.isFinite(distance) || size == AnchorSize.SMALL) {
            return new Shake(0.0F, 0);
        }
        double radius = size == AnchorSize.LARGE ? 64.0 : 32.0;
        double falloff = Math.max(0.0, 1.0 - Math.max(0.0, distance) / radius);
        float base = underwater
                ? (size == AnchorSize.LARGE ? 1.2F : size == AnchorSize.MEDIUM ? 0.7F : 0.4F)
                : (size == AnchorSize.LARGE ? 4.0F : 0.55F);
        int duration = !underwater && size == AnchorSize.LARGE ? 60 : 16;
        return new Shake((float) (base * falloff), duration);
    }
}
