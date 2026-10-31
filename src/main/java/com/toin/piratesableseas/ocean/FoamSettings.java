package com.toin.piratesableseas.ocean;

import java.util.Locale;

/**
 * Tunable ocean foam parameters (ported Physics Mod foam mechanics: accumulation/decay, noise mask,
 * texture contrast/scale, opacity), plus crest foam generation, wave transport, and shape dynamics.
 * <p>
 * The active settings are held statically and synced from server to clients (see FoamConfigSyncPayload).
 */
public record FoamSettings(
        double density,
        double opacity,
        double contrast,
        double textureScale,
        double heightGain,
        double concentration,
        double spacing,
        double lifetime,
        double strength,
        double drift,
        double mixing,
        double stretch,
        double brightness
) {

    public static final String[] KEYS = {
            "density", "opacity", "brightness", "contrast", "scale", "height", "concentration", "spacing", "lifetime", "strength", "drift", "mixing", "stretch"
    };

    public static final FoamSettings DEFAULT = new FoamSettings(
            1.0, 0.75, 2.25, 1.0, 1.0, 0.0, 11.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0
    );

    private static volatile FoamSettings current = DEFAULT;

    public FoamSettings {
        density = clamp(density, 0.0, 3.0);               // amount of foam shown (Physics Mod "foam amount")
        opacity = clamp(opacity, 0.0, 8.0);               // final foam opacity
        contrast = clamp(contrast, 0.1, 8.0);             // texture contrast (smaller = more foam coverage)
        textureScale = clamp(textureScale, 0.05, 8.0);    // foam texture size
        heightGain = clamp(heightGain, 0.0, 4.0);         // foam quantity gained per wave height
        concentration = clamp(concentration, 0.0, 1.0);   // 0 = spread evenly, 1 = few dense patches
        spacing = clamp(spacing, 2.0, 200.0);             // distance between foam patches (blocks)
        lifetime = clamp(lifetime, 0.1, 5.0);             // foam linger time multiplier
        strength = clamp(strength, 0.0, 5.0);             // foam generation rate multiplier
        drift = clamp(drift, 0.0, 5.0);                   // wave direction drift speed multiplier
        mixing = clamp(mixing, 0.0, 5.0);                 // foam coalescence & diffusion rate
        stretch = clamp(stretch, 0.0, 3.0);               // wave surge elongation & deformation
        brightness = clamp(brightness, 0.0, 4.0);
    }

    /**
     * Backwards-compatible 9-parameter constructor.
     */
    public FoamSettings(
            double density,
            double opacity,
            double contrast,
            double textureScale,
            double heightGain,
            double concentration,
            double spacing,
            double lifetime,
            double strength
    ) {
        this(density, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, 1.0, 1.0, 1.0, 1.0);
    }

    private static double clamp(double v, double lo, double hi) {
        return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v));
    }

    public static FoamSettings get() {
        return current;
    }

    public static void set(FoamSettings settings) {
        current = settings == null ? DEFAULT : settings;
    }

    public double get(String key) {
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "density" -> density;
            case "opacity" -> opacity;
            case "brightness" -> brightness;
            case "contrast" -> contrast;
            case "scale" -> textureScale;
            case "height" -> heightGain;
            case "concentration" -> concentration;
            case "spacing" -> spacing;
            case "lifetime" -> lifetime;
            case "strength" -> strength;
            case "drift" -> drift;
            case "mixing" -> mixing;
            case "stretch" -> stretch;
            default -> throw new IllegalArgumentException(key);
        };
    }

    public FoamSettings with(String key, double v) {
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "density" -> new FoamSettings(v, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, drift, mixing, stretch, brightness);
            case "opacity" -> new FoamSettings(density, v, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, drift, mixing, stretch, brightness);
            case "brightness" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, drift, mixing, stretch, v);
            case "contrast" -> new FoamSettings(density, opacity, v, textureScale, heightGain, concentration, spacing, lifetime, strength, drift, mixing, stretch, brightness);
            case "scale" -> new FoamSettings(density, opacity, contrast, v, heightGain, concentration, spacing, lifetime, strength, drift, mixing, stretch, brightness);
            case "height" -> new FoamSettings(density, opacity, contrast, textureScale, v, concentration, spacing, lifetime, strength, drift, mixing, stretch, brightness);
            case "concentration" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, v, spacing, lifetime, strength, drift, mixing, stretch, brightness);
            case "spacing" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, v, lifetime, strength, drift, mixing, stretch, brightness);
            case "lifetime" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, spacing, v, strength, drift, mixing, stretch, brightness);
            case "strength" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, v, drift, mixing, stretch, brightness);
            case "drift" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, v, mixing, stretch, brightness);
            case "mixing" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, drift, v, stretch, brightness);
            case "stretch" -> new FoamSettings(density, opacity, contrast, textureScale, heightGain, concentration, spacing, lifetime, strength, drift, mixing, v, brightness);
            default -> throw new IllegalArgumentException(key);
        };
    }
}
