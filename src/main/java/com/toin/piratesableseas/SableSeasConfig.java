package com.toin.piratesableseas;

import com.toin.piratesableseas.client.GraphicsPreset;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client configuration specifications for Sable Seas graphics quality and ocean rendering.
 */
public class SableSeasConfig {

    public static final ModConfigSpec CLIENT_SPEC;

    public static final ModConfigSpec.EnumValue<GraphicsPreset> preset;
    public static final ModConfigSpec.IntValue nearRadius;
    public static final ModConfigSpec.IntValue midRadius;
    public static final ModConfigSpec.IntValue farDistance;
    public static final ModConfigSpec.IntValue foamDistance;
    public static final ModConfigSpec.IntValue farOctaves;
    public static final ModConfigSpec.BooleanValue texturedFoam;
    public static final ModConfigSpec.BooleanValue enableCaustics;
    public static final ModConfigSpec.DoubleValue causticsIntensity;
    public static final ModConfigSpec.BooleanValue enableWhitecaps;
    public static final ModConfigSpec.DoubleValue whitecapsDensity;
    public static final ModConfigSpec.BooleanValue enableWavePeaks;
    public static final ModConfigSpec.DoubleValue wavePeakIntensity;
    public static final ModConfigSpec.BooleanValue useMinecraftRetroTextures;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Graphics quality preset and ocean rendering configuration.");

        preset = builder
                .comment("Graphics quality preset (LOW, MEDIUM, HIGH, ULTRA, CUSTOM).",
                        "If set to CUSTOM, the individual radius, distance, and octave settings below are used.")
                .defineEnum("preset", GraphicsPreset.HIGH);

        nearRadius = builder
                .comment("Ring 0 radius in blocks (high-detail 1m grid). Used when preset is CUSTOM.",
                        "Range: 8 to 48 blocks.")
                .defineInRange("nearRadius", GraphicsPreset.HIGH.nearRadius, 8, 48);

        midRadius = builder
                .comment("Ring 1 radius in blocks (mid-detail 4m grid). Used when preset is CUSTOM.",
                        "Must be greater than nearRadius. Range: 8 to 128 blocks.")
                .defineInRange("midRadius", GraphicsPreset.HIGH.midRadius, 8, 128);

        farDistance = builder
                .comment("Ring 2 render distance in blocks (far 16m grid). Used when preset is CUSTOM.",
                        "Must be greater than midRadius. Range: 64 to 512 blocks.")
                .defineInRange("farDistance", GraphicsPreset.HIGH.farDistance, 64, 512);

        foamDistance = builder
                .comment("Maximum distance in blocks from camera where ocean foam is rendered. Used when preset is CUSTOM.",
                        "Range: 0 to 512 blocks.")
                .defineInRange("foamDistance", GraphicsPreset.HIGH.foamDistance, 0, 512);

        farOctaves = builder
                .comment("Number of wave octaves evaluated for far ocean mesh vertices. Used when preset is CUSTOM.",
                        "Range: 1 to 16 octaves.")
                .defineInRange("farOctaves", GraphicsPreset.HIGH.farOctaves, 1, 16);

        texturedFoam = builder
                .comment("Whether textured foam is rendered on ocean wave crests.")
                .define("texturedFoam", true);

        enableCaustics = builder
                .comment("Whether trailing caustics and dissolving sea lace are rendered behind passing wave crests.")
                .define("enableCaustics", true);

        causticsIntensity = builder
                .comment("Intensity multiplier for trailing caustics. Range: 0.0 to 2.0.")
                .defineInRange("causticsIntensity", 1.0, 0.0, 2.0);

        enableWhitecaps = builder
                .comment("Whether ambient transient whitecaps are rendered across open ocean swells.")
                .define("enableWhitecaps", true);

        whitecapsDensity = builder
                .comment("Density / frequency multiplier for ambient whitecaps. Range: 0.0 to 2.0.")
                .defineInRange("whitecapsDensity", 1.0, 0.0, 2.0);

        enableWavePeaks = builder
                .comment("Whether sharp apex foam is rendered on peaked wave crests.")
                .define("enableWavePeaks", true);

        wavePeakIntensity = builder
                .comment("Intensity multiplier for sharp wave peak apex foam. Range: 0.0 to 2.0.")
                .defineInRange("wavePeakIntensity", 1.0, 0.0, 2.0);

        useMinecraftRetroTextures = builder
                .comment("Whether to use pixelated Minecraft retro textures (_minecraft.png) instead of smooth transparent textures.")
                .define("useMinecraftRetroTextures", false);

        CLIENT_SPEC = builder.build();
    }

    /**
     * Resolves active graphics settings based on preset or custom overrides,
     * enforcing ordering invariants (nearRadius < midRadius < farDistance).
     */
    public static final class Resolved {

        public static int clampMidRadius(int nearRadius, int midRadius) {
            return Math.max(nearRadius + 1, midRadius);
        }

        public static int clampFarDistance(int midRadius, int farDistance) {
            return Math.max(midRadius + 1, farDistance);
        }

        public static GraphicsPreset preset() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return GraphicsPreset.HIGH;
            }
            try {
                GraphicsPreset p = SableSeasConfig.preset.get();
                return p != null ? p : GraphicsPreset.HIGH;
            } catch (Throwable ignored) {
                return GraphicsPreset.HIGH;
            }
        }

        public static int nearRadius() {
            GraphicsPreset p = preset();
            if (p != GraphicsPreset.CUSTOM) {
                return p.nearRadius;
            }
            return Math.max(8, Math.min(48, getRawNearRadius()));
        }

        public static int midRadius() {
            GraphicsPreset p = preset();
            if (p != GraphicsPreset.CUSTOM) {
                return p.midRadius;
            }
            int near = nearRadius();
            int mid = getRawMidRadius();
            return clampMidRadius(near, mid);
        }

        public static int farDistance() {
            GraphicsPreset p = preset();
            if (p != GraphicsPreset.CUSTOM) {
                return p.farDistance;
            }
            int mid = midRadius();
            int far = getRawFarDistance();
            return clampFarDistance(mid, far);
        }

        public static int foamDistance() {
            GraphicsPreset p = preset();
            if (p != GraphicsPreset.CUSTOM) {
                return p.foamDistance;
            }
            return Math.max(0, Math.min(512, getRawFoamDistance()));
        }

        public static int farOctaves() {
            GraphicsPreset p = preset();
            if (p != GraphicsPreset.CUSTOM) {
                return p.farOctaves;
            }
            return Math.max(1, Math.min(16, getRawFarOctaves()));
        }

        public static boolean texturedFoam() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return true;
            }
            try {
                return SableSeasConfig.texturedFoam.get();
            } catch (Throwable ignored) {
                return true;
            }
        }

        public static boolean enableCaustics() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return true;
            }
            try {
                return SableSeasConfig.enableCaustics.get();
            } catch (Throwable ignored) {
                return true;
            }
        }

        public static double causticsIntensity() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.0, Math.min(2.0, SableSeasConfig.causticsIntensity.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static boolean enableWhitecaps() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return true;
            }
            try {
                return SableSeasConfig.enableWhitecaps.get();
            } catch (Throwable ignored) {
                return true;
            }
        }

        public static double whitecapsDensity() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.0, Math.min(2.0, SableSeasConfig.whitecapsDensity.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static boolean enableWavePeaks() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return true;
            }
            try {
                return SableSeasConfig.enableWavePeaks.get();
            } catch (Throwable ignored) {
                return true;
            }
        }

        public static double wavePeakIntensity() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.0, Math.min(2.0, SableSeasConfig.wavePeakIntensity.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static boolean useMinecraftRetroTextures() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return false;
            }
            try {
                return SableSeasConfig.useMinecraftRetroTextures.get();
            } catch (Throwable ignored) {
                return false;
            }
        }

        private static int getRawNearRadius() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return GraphicsPreset.HIGH.nearRadius;
            }
            try {
                return SableSeasConfig.nearRadius.get();
            } catch (Throwable ignored) {
                return GraphicsPreset.HIGH.nearRadius;
            }
        }

        private static int getRawMidRadius() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return GraphicsPreset.HIGH.midRadius;
            }
            try {
                return SableSeasConfig.midRadius.get();
            } catch (Throwable ignored) {
                return GraphicsPreset.HIGH.midRadius;
            }
        }

        private static int getRawFarDistance() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return GraphicsPreset.HIGH.farDistance;
            }
            try {
                return SableSeasConfig.farDistance.get();
            } catch (Throwable ignored) {
                return GraphicsPreset.HIGH.farDistance;
            }
        }

        private static int getRawFoamDistance() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return GraphicsPreset.HIGH.foamDistance;
            }
            try {
                return SableSeasConfig.foamDistance.get();
            } catch (Throwable ignored) {
                return GraphicsPreset.HIGH.foamDistance;
            }
        }

        private static int getRawFarOctaves() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return GraphicsPreset.HIGH.farOctaves;
            }
            try {
                return SableSeasConfig.farOctaves.get();
            } catch (Throwable ignored) {
                return GraphicsPreset.HIGH.farOctaves;
            }
        }
    }
}
