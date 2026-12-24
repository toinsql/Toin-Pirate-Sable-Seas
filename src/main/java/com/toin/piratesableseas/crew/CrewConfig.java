package com.toin.piratesableseas.crew;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config, in its own file so that merging this work never touches the rest of the mod's settings. */
public final class CrewConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue enabled,natural,shipBattles,shouts;
    static final ModConfigSpec.IntValue interval,limit,distance,release;
    static final ModConfigSpec.DoubleValue chance,speed,sight,reload,accuracy,cannonRange;
    static final ModConfigSpec.ConfigValue<List<? extends String>> blocked;
    static {
        var b=new ModConfigSpec.Builder();
        b.comment("Navios com tripulação / crewed ships").push("ships");
        enabled=b.comment("Liga a tripulação. Desligado, os navios já criados viram navios comuns.").define("enabled",true);
        natural=b.comment("Permite que navios surjam sozinhos no mar.").define("natural_spawning",true);
        interval=b.comment("Ticks entre as tentativas de surgimento.").defineInRange("spawn_interval",1200,20,1_000_000);
        chance=b.comment("Chance de cada tentativa, por jogador perto do mar.").defineInRange("spawn_chance",.12,0,1);
        limit=b.comment("Navios tripulados carregados ao mesmo tempo, por dimensão.").defineInRange("ship_limit",6,0,256);
        distance=b.comment("Distância mínima entre dois navios que surgem sozinhos, em blocos.").defineInRange("spacing",320,0,10_000);
        blocked=b.comment("Navios que nunca surgem sozinhos, por exemplo [\"sableseas:corsair\"].")
                .defineListAllowEmpty("blocked",List.of(),()->"",o->o instanceof String);
        b.pop().push("combat");
        speed=b.comment("Multiplica a velocidade de todos os navios tripulados.").defineInRange("speed",1.,.1,5);
        sight=b.comment("Multiplica a distância em que a tripulação enxerga.").defineInRange("sight",1.,.1,5);
        cannonRange=b.comment("Distância máxima de tiro, em blocos. A balística ainda limita cada canhão.").defineInRange("cannon_range",150.,8,512);
        reload=b.comment("Multiplica o tempo de recarga.").defineInRange("reload",1.,.1,10);
        accuracy=b.comment("Multiplica a pontaria. 1 usa a do navio, 0 atira a esmo.").defineInRange("accuracy",1.,0,3);
        shipBattles=b.comment("Navios de facções rivais lutam entre si.").define("ship_battles",true);
        shouts=b.comment("Mostra as ordens do capitão para quem está perto.").define("shouts",true);
        b.pop().push("machines");
        release=b.comment("Ticks sem ninguém no posto até o canhão ou o timão voltarem a ser blocos de verdade.").defineInRange("release_ticks",60,5,1200);
        b.pop();
        SPEC=b.build();
    }
    private CrewConfig() {}
    static boolean on() { return !SPEC.isLoaded() || enabled.get(); }
    static int releaseDelay() { return SPEC.isLoaded()?release.get():60; }
}
