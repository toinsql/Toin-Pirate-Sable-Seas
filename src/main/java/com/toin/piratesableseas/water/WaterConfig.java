package com.toin.piratesableseas.water;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings of the moving water, in files of their own. */
public final class WaterConfig {
    /** The same for everyone: both sides work out the same water. */
    static final ModConfigSpec SERVER;
    static final ModConfigSpec CLIENT;
    private static final ModConfigSpec.BooleanValue enabled,giants,hulls,entities,blasts,spray;
    private static final ModConfigSpec.DoubleValue strength,ships,swimmers,wake;
    private static final ModConfigSpec.IntValue tiles;
    static {
        var s=new ModConfigSpec.Builder();
        enabled=s.comment("A água do mar se move de verdade: anéis, ondas e rastros que empurram / sea water that really moves.").define("enabled",true);
        strength=s.comment("Multiplica o tamanho de tudo que mexe a água.").defineInRange("strength",1.,.1,3);
        ships=s.comment("Quanto a água em movimento empurra os navios. Zero só balança.").defineInRange("ship_push",1.,0,4);
        swimmers=s.comment("Quanto ela empurra jogador, bicho, item e barco pequeno.").defineInRange("swimmer_push",1.,0,4);
        giants=s.comment("Monstros e animais gigantes mexem a água com o corpo.").define("giants",true);
        hulls=s.comment("Cascos mexem a água: onda de proa, rastro e a pancada de quem cai no mar.").define("hulls",true);
        wake=s.comment("Tamanho da onda que um casco faz ao navegar.").defineInRange("hull_wake",1.,0,3);
        entities=s.comment("Jogador, bicho, barco, item e projétil fazem onda ao cair e ao nadar.").define("entities",true);
        blasts=s.comment("Explosões perto da superfície levantam a água.").define("explosions",true);
        tiles=s.comment("Pedaços de 16 por 16 blocos que podem estar em movimento ao mesmo tempo, por mundo. Mais longe que isso a onda some.")
                .defineInRange("max_tiles",600,50,4000);
        SERVER=s.build();
        var c=new ModConfigSpec.Builder();
        spray=c.comment("Borrifo na crista das ondas que quebram.").define("spray",true);
        CLIENT=c.build();
    }
    private WaterConfig() {}
    private static boolean get(ModConfigSpec.BooleanValue v) { return !SERVER.isLoaded() || v.get(); }
    private static double get(ModConfigSpec.DoubleValue v) { return SERVER.isLoaded()?v.get():1; }
    public static boolean on() { return get(enabled); }
    public static double strength() { return get(strength); }
    public static double ships() { return get(ships); }
    static double swimmers() { return get(swimmers); }
    static double wake() { return get(wake); }
    static boolean giants() { return get(giants); }
    static boolean hulls() { return get(hulls); }
    static boolean entities() { return get(entities); }
    static boolean blasts() { return get(blasts); }
    static int tiles() { return SERVER.isLoaded()?tiles.get():600; }
    public static boolean spray() { return !CLIENT.isLoaded() || spray.get(); }
}
