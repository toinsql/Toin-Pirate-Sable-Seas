package com.toin.piratesableseas.surf;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings of the surf, in files of their own so this work never touches the rest of the mod's settings. */
public final class SurfConfig {
    /** What every player has to agree on: the waves are the same for all. */
    static final ModConfigSpec SERVER;
    /** What each player picks for their own machine. */
    static final ModConfigSpec CLIENT;
    private static final ModConfigSpec.BooleanValue enabled, physics, capsize, wetGround, spray, glow;
    private static final ModConfigSpec.DoubleValue height, current, volume;
    private static final ModConfigSpec.IntValue distance;

    static {
        var s = new ModConfigSpec.Builder();
        enabled = s.comment("Ondas que quebram na praia / waves that break on the beach.").define("enabled", true);
        height = s.comment("Multiplica a altura das ondas na praia. O vento e o clima continuam valendo.")
                .defineInRange("wave_height", 1.0, 0.1, 2.0);
        physics = s.comment("As ondas da praia levantam, puxam e empurram jogador, bicho, item, barco e navio.").define("physics", true);
        current = s.comment("Força do puxão e do empurrão da água.").defineInRange("current", 1.0, 0.0, 2.0);
        capsize = s.comment("Onda que quebra de lado vira o barco pequeno e joga quem está nele na água.").define("capsize_boats", true);
        SERVER = s.build();
        var c = new ModConfigSpec.Builder();
        distance = c.comment("Até quantos blocos da câmera as ondas e a areia molhada aparecem.").defineInRange("distance", 128, 32, 160);
        wetGround = c.comment("Areia, terra e outros blocos ficam molhados onde a água passou.").define("wet_ground", true);
        spray = c.comment("Névoa que sai da crista e do estouro.").define("spray", true);
        glow = c.comment("Nas noites mais escuras da lua a espuma brilha em azul.").define("night_glow", true);
        volume = c.comment("Som de cada onda que quebra.").defineInRange("volume", 1.0, 0.0, 2.0);
        CLIENT = c.build();
    }

    private SurfConfig() {}

    public static boolean on() { return !SERVER.isLoaded() || enabled.get(); }
    public static double height() { return SERVER.isLoaded() ? height.get() : 1; }
    public static boolean physics() { return on() && (!SERVER.isLoaded() || physics.get()); }
    public static double current() { return SERVER.isLoaded() ? current.get() : 1; }
    public static boolean capsize() { return !SERVER.isLoaded() || capsize.get(); }
    /** The profile of the machine can bring this closer, never further. */
    public static int distance() {
        return Math.min(CLIENT.isLoaded() ? distance.get() : 128, com.toin.piratesableseas.client.Quality.now().surf());
    }
    /** The closest setting is also the plainest one: coarse waves, redrawn a few times per second, and dry sand. */
    public static boolean plain() { return distance() <= 32; }
    public static boolean wetGround() { return !plain() && (!CLIENT.isLoaded() || wetGround.get()); }
    public static boolean spray() { return (!CLIENT.isLoaded() || spray.get()) && com.toin.piratesableseas.client.Quality.now().drops() > 0; }
    public static boolean glow() { return !CLIENT.isLoaded() || glow.get(); }
    public static double volume() { return CLIENT.isLoaded() ? volume.get() : 1; }
}
