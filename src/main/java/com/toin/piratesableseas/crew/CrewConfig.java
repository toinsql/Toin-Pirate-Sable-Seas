package com.toin.piratesableseas.crew;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config, in its own file so that merging this work never touches the rest of the mod's settings. */
public final class CrewConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue enabled,natural,shipBattles,shouts;
    static final ModConfigSpec.IntValue interval,limit,distance,release;
    static final ModConfigSpec.DoubleValue chance,speed,sight,reload,accuracy,cannonRange;
    static final ModConfigSpec.ConfigValue<List<? extends String>> blocked,lawful;
    static final ModConfigSpec.BooleanValue robbery,witness,robCrews,ramming,boarding,law,letters;
    static final ModConfigSpec.IntValue stacks,truce;
    static final ModConfigSpec.DoubleValue wanted,visits;
    static final ModConfigSpec.ConfigValue<String> robber;
    static {
        var b=new ModConfigSpec.Builder();
        b.comment("Navios com tripulação / crewed ships").push("ships");
        enabled=b.comment("Liga a tripulação. Desligado, os navios já criados viram navios comuns.").define("enabled",true);
        natural=b.comment("Permite que navios surjam sozinhos no mar.").define("natural_spawning",true);
        interval=b.comment("Ticks entre as tentativas de surgimento.").defineInRange("spawn_interval",1200,20,1_000_000);
        chance=b.comment("Chance de cada tentativa, por jogador perto do mar.").defineInRange("spawn_chance",.2,0,1);
        limit=b.comment("Navios tripulados carregados ao mesmo tempo, por dimensão.").defineInRange("ship_limit",8,0,256);
        distance=b.comment("Distância mínima entre dois navios que surgem sozinhos, em blocos.").defineInRange("spacing",240,0,10_000);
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
        b.pop().comment("Navios ladrões. O que eles levam vai para o baú do navio deles, e volta com quem os alcançar.").push("robbery");
        robbery=b.comment("Liga os roubos. Desligado, os ladrões só passeiam.").define("enabled",true);
        witness=b.comment("Só roubam navio com algum jogador a bordo ou por perto.").define("only_with_players_near",true);
        robCrews=b.comment("Também roubam navios de NPC.").define("rob_crewed_ships",true);
        stacks=b.comment("Pilhas de itens que um roubo inteiro pode levar. O arquivo de cada navio pode pedir menos.").defineInRange("max_stacks",6,0,256);
        truce=b.comment("Minutos de sossego do navio que acabou de ser roubado.").defineInRange("truce_minutes",20,0,100_000);
        robber=b.comment("Sistema de roubo que vale para todos os navios ladrões, por exemplo \"meusmp:roubo\". Vazio usa o que cada navio pede.").define("system","");
        b.pop().comment("A guarda-costeira e quem ela procura.").push("law");
        law=b.comment("Atacar navios do bem deixa o jogador procurado pela guarda.").define("enabled",true);
        wanted=b.comment("Pontos para a guarda começar a caçar. Cada acerto vale meio, cada morte quatro, e um ponto some por minuto ou por pirata derrotado.").defineInRange("wanted_points",5.,.5,1000);
        lawful=b.comment("Facções protegidas pela guarda.").defineListAllowEmpty("lawful_factions",List.of("folk","merchants","navy","hunters"),()->"",o->o instanceof String);
        b.pop().comment("Correio, cura, festa, loja e outras visitas.").push("visits");
        visits=b.comment("Multiplica o tempo entre duas visitas do mesmo tipo de navio.").defineInRange("cooldown",1.,0,100);
        letters=b.comment("O correio leva itens com o nome de um jogador até ele.").define("letters",true);
        ramming=b.comment("Brulotes explodem quando encostam, e galés batem com o esporão.").define("fire_ships",true);
        boarding=b.comment("Saqueadores pulam no convés do outro navio para lutar.").define("boarding",true);
        b.pop();
        SPEC=b.build();
    }
    private CrewConfig() {}
    static boolean lawful(String faction) { return SPEC.isLoaded()?lawful.get().contains(faction):faction.equals("folk"); }
    static boolean on() { return !SPEC.isLoaded() || enabled.get(); }
    static boolean spareFar() { return com.toin.piratesableseas.SableSeasConfig.farCrews.get(); }
    static int releaseDelay() { return SPEC.isLoaded()?release.get():60; }
}
