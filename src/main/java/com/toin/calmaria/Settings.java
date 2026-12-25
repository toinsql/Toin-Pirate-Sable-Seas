package com.toin.calmaria;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.*;

/** calmaria-server.toml. Every part can be switched off by itself; off means Sable's own way. */
public final class Settings {
    private static final BooleanValue lightWater,lightTerrain;
    private static final IntValue farDistance,farPace;
    static final ModConfigSpec SPEC;

    static {
        var b=new ModConfigSpec.Builder();
        b.comment("A água que segura e freia os navios. É a parte mais pesada do Sable no servidor.").push("agua");
        lightWater=b.comment("Faz a conta da água fora do motor de física: mesmo resultado, muito mais barata, e a água deixa de ser mandada pro motor.",
                "Só muda quando o mundo abre de novo.").worldRestart().define("leve",true);
        farDistance=b.comment("Navio acordado a mais blocos que isto de todo jogador refaz a parte molhada do casco com menos frequência. 0 desliga.").defineInRange("distanciaLonge",64,0,1024);
        farPace=b.comment("De quantos em quantos ticks o navio longe refaz essa conta.").defineInRange("intervaloLonge",4,1,20);
        b.pop();
        b.comment("O terreno que o Sable entrega pro motor de física em volta de cada navio.").push("terreno");
        lightTerrain=b.comment("Pedaço de mundo que só tem ar e água não vai pro motor, e o resto é lido de uma vez.").define("leve",true);
        b.pop();
        SPEC=b.build();
    }
    private static boolean on(BooleanValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }
    private static int of(IntValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }

    public static boolean lightWater() { return on(lightWater); }
    public static boolean lightTerrain() { return on(lightTerrain); }
    public static int farDistance() { return of(farDistance); }
    public static int farPace() { return of(farPace); }
    private Settings() {}
}
