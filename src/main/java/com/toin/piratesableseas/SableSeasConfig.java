package com.toin.piratesableseas;

import com.toin.piratesableseas.client.GraphicsPreset;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client configuration specifications for Sable Seas graphics quality and ocean rendering.
 */
public class SableSeasConfig {

    public static final ModConfigSpec.DoubleValue seaVolume, surfVolume, vesselVolume;
    public static final ModConfigSpec CLIENT_SPEC;
    public static final ModConfigSpec COMMON_SPEC;
    public static final ModConfigSpec.ConfigValue<String> marineProfiles;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.ConfigValue<String> calmZones;
    public static final ModConfigSpec.BooleanValue displacement;
    public static final ModConfigSpec.DoubleValue hullAssist, balanceAssist;
    public static final ModConfigSpec.IntValue farShips;
    public static final ModConfigSpec.BooleanValue farCrews;
    public static final ModConfigSpec.BooleanValue sailImages;
    public static final ModConfigSpec.BooleanValue floodingEnabled;
    public static final ModConfigSpec.DoubleValue floodRate;
    public static final ModConfigSpec.DoubleValue waterMassPerCell;

    public static final ModConfigSpec.EnumValue<GraphicsPreset> preset;
    public static final ModConfigSpec.IntValue nearRadius;
    public static final ModConfigSpec.IntValue midRadius;
    public static final ModConfigSpec.IntValue farDistance;
    public static final ModConfigSpec.IntValue foamDistance;
    public static final ModConfigSpec.IntValue farOctaves;
    public static final ModConfigSpec.BooleanValue texturedFoam;
    public static final ModConfigSpec.BooleanValue enableWhitecaps;
    public static final ModConfigSpec.DoubleValue whitecapsDensity;
    public static final ModConfigSpec.DoubleValue whitecapsQuantity;
    public static final ModConfigSpec.DoubleValue whitecapsConcentration;
    public static final ModConfigSpec.DoubleValue whitecapsSeparation;

    public static final ModConfigSpec.BooleanValue enableWaveSurge;
    public static final ModConfigSpec.DoubleValue waveSurgeMultiplier;
    public static final ModConfigSpec.BooleanValue enableCoastalRefraction;
    public static final ModConfigSpec.DoubleValue coastalRefractionRadius;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Graphics quality preset and ocean rendering configuration.");

        preset = builder
                .comment("Mesh of the sea (LOW, MEDIUM, HIGH, ULTRA, CUSTOM). HIGH follows the profile in sableseas-qualidade.toml; any other value wins over it.",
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

        enableWhitecaps = builder
                .comment("Whether ambient transient whitecaps are rendered across open ocean swells.")
                .define("enableWhitecaps", true);

        whitecapsDensity = builder
                .comment("Density / frequency multiplier for ambient whitecaps. Range: 0.0 to 2.0.")
                .defineInRange("whitecapsDensity", 1.0, 0.0, 2.0);

        whitecapsQuantity = builder
                .comment("Quantity / frequency multiplier for ambient whitecaps. Range: 0.0 to 3.0.")
                .defineInRange("whitecapsQuantity", 3.0, 0.0, 3.0);

        whitecapsConcentration = builder
                .comment("Concentration / compactness multiplier for ambient whitecaps core. Range: 0.1 to 3.0.")
                .defineInRange("whitecapsConcentration", 0.1, 0.1, 3.0);

        whitecapsSeparation = builder
                .comment("Separation / spacing multiplier for ambient whitecaps. Range: 0.2 to 3.0.")
                .defineInRange("whitecapsSeparation", 3.0, 0.2, 3.0);

        builder.push("audio");
        seaVolume = builder.comment("Open sea and submerged water. Uses the Ambient slider.")
                .defineInRange("seaVolume", 1.0, 0.0, 2.0);
        surfVolume = builder.comment("Waves breaking along the coast. Uses the Ambient slider.")
                .defineInRange("surfVolume", 1.0, 0.0, 2.0);
        vesselVolume = builder.comment("Bow wash, wave impacts and timber creaks. Uses the Blocks slider.")
                .defineInRange("vesselVolume", 1.0, 0.0, 2.0);
        builder.pop();
        CLIENT_SPEC = builder.build();

        ModConfigSpec.Builder commonBuilder = new ModConfigSpec.Builder();
        commonBuilder.comment("Server and common physics configuration for Sable Seas.");

        enableWaveSurge = commonBuilder
                .comment("Whether large ocean waves apply horizontal undertow (pulling back on approaching swells) and crest surge (pushing forward on passing crests).")
                .define("enableWaveSurge", true);

        waveSurgeMultiplier = commonBuilder
                .comment("Strength multiplier for wave undertow and crest surge forces. Range: 0.0 to 2.0.")
                .defineInRange("waveSurgeMultiplier", 1.0, 0.0, 2.0);

        enableCoastalRefraction = commonBuilder
                .comment("Whether waves near solid land (clusters of >= 9 blocks) bend towards the shore, steering swimmers and boats onto the beach.")
                .define("enableCoastalRefraction", true);

        coastalRefractionRadius = commonBuilder
                .comment("Distance in blocks from solid land within which waves refract towards shore. Range: 10.0 to 64.0.")
                .defineInRange("coastalRefractionRadius", 35.0, 10.0, 64.0);

        COMMON_SPEC = commonBuilder.build();

        ModConfigSpec.Builder serverBuilder = new ModConfigSpec.Builder();
        marineProfiles = serverBuilder.comment(
                "Separate biome profiles with ;. Optional weather, wind speed (1-50 m/s) and bearing (degrees).",
                "Example: minecraft:ocean=sailing|10|90;minecraft:ocean@thunder=rough|22|130")
                .define("marineProfiles", "");
        calmZones=serverBuilder.comment("Separate rules with ; e.g. dimension minecraft:the_nether;biome minecraft:plains;box minecraft:overworld 0 50 0 100 90 100")
                .define("calmZones","dimension minecraft:the_nether");
        displacement=serverBuilder.comment("Use geometry and physical mass instead of legacy water support.")
                .worldRestart().define("displacement",true);
        hullAssist=serverBuilder.comment("Help for hulls heavier than wood, so they ride higher than their weight alone would let them.",
                        "0 is fully realistic. Wooden hulls and the ready-made ships do not need it and never change. Flood water cancels it.")
                .defineInRange("hullAssist",0.6,0.0,1.0);
        balanceAssist=serverBuilder.comment("Hidden ballast for hulls with tall masts and high cabins. 0 is fully realistic and lets top-heavy ships capsize.")
                .defineInRange("balanceAssist",1.0,0.0,1.0);
        serverBuilder.push("performance");
        farShips=serverBuilder.comment("Distância em blocos do jogador mais perto a partir da qual um navio é calculado por alto: o casco vira poucos pedaços grandes",
                        "com o mesmo volume e o mesmo peso, e porão seco é olhado duas vezes por segundo. 0 desliga e tudo fica na conta cheia.")
                .defineInRange("far_ships",96,0,1024);
        farCrews=serverBuilder.comment("Tripulação de NPC tão longe assim, em paz, mantém o rumo e pensa quatro vezes por segundo. Tiro, abordagem ou alguém por perto acordam na hora.")
                .define("far_crews",true);
        serverBuilder.pop();
        serverBuilder.push("flooding");
        floodingEnabled = serverBuilder.define("enabled", true);
        floodRate = serverBuilder.defineInRange("rate", 0.3, 0.0, 10.0);
        waterMassPerCell = serverBuilder.comment("Mass scale: 1000 gives 100 flooded cells half the dry hull mass.",
                        "Flood water load is capped at 1.25 times the dry hull mass. Zero disables weight and buoyancy loss.")
                .defineInRange("waterMassPerCell", 1000.0, 0.0, 1000000.0);
        serverBuilder.pop();
        sailImages = serverBuilder.comment("Allow players to import 128x128 RGB artwork at the sail loft.")
                .define("navigation.sailImages",true);
        SERVER_SPEC = serverBuilder.build();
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
            return com.toin.piratesableseas.client.Quality.now().sea();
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

        public static double whitecapsQuantity() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.0, Math.min(3.0, SableSeasConfig.whitecapsQuantity.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static double whitecapsConcentration() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.1, Math.min(3.0, SableSeasConfig.whitecapsConcentration.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static double whitecapsSeparation() {
            if (CLIENT_SPEC == null || !CLIENT_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.2, Math.min(3.0, SableSeasConfig.whitecapsSeparation.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static boolean enableWaveSurge() {
            if (COMMON_SPEC == null || !COMMON_SPEC.isLoaded()) {
                return true;
            }
            try {
                return SableSeasConfig.enableWaveSurge.get();
            } catch (Throwable ignored) {
                return true;
            }
        }

        public static double waveSurgeMultiplier() {
            if (!enableWaveSurge()) {
                return 0.0;
            }
            if (COMMON_SPEC == null || !COMMON_SPEC.isLoaded()) {
                return 1.0;
            }
            try {
                return Math.max(0.0, Math.min(2.0, SableSeasConfig.waveSurgeMultiplier.get()));
            } catch (Throwable ignored) {
                return 1.0;
            }
        }

        public static boolean enableCoastalRefraction() {
            if (COMMON_SPEC == null || !COMMON_SPEC.isLoaded()) {
                return true;
            }
            try {
                return SableSeasConfig.enableCoastalRefraction.get();
            } catch (Throwable ignored) {
                return true;
            }
        }

        public static double coastalRefractionRadius() {
            if (COMMON_SPEC == null || !COMMON_SPEC.isLoaded()) {
                return 35.0;
            }
            try {
                return Math.max(10.0, Math.min(64.0, SableSeasConfig.coastalRefractionRadius.get()));
            } catch (Throwable ignored) {
                return 35.0;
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
