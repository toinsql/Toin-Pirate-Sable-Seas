package com.toin.piratesableseas.giants;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config, in its own file so that merging this work never touches the rest of the mod's settings. */
public final class GiantsConfig {
    static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue natural,events,hurtShips,islands,crews;
    public static final ModConfigSpec.IntValue monsterMinutes,animalMinutes,eventMinutes,limit,carcassMinutes,ghostMobs;
    public static final ModConfigSpec.DoubleValue health,damage,hull,swallow;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> weights;
    static {
        var b=new ModConfigSpec.Builder();
        b.comment("Monstros, animais gigantes e eventos do mar / sea giants and events").push("spawning");
        natural=b.comment("Deixa os gigantes surgirem sozinhos em mar fundo.").define("natural",true);
        monsterMinutes=b.comment("Minutos, em média, entre um monstro e outro para quem está em alto-mar.").defineInRange("monster_minutes",45,1,100_000);
        animalMinutes=b.comment("Minutos, em média, entre um animal gigante e outro.").defineInRange("animal_minutes",14,1,100_000);
        limit=b.comment("Gigantes vivos carregados ao mesmo tempo, por dimensão.").defineInRange("limit",6,0,64);
        weights=b.comment("Peso de cada criatura ou evento no sorteio, por nome: \"boiuna=10\". Zero nunca aparece sozinho.",
                        "Nomes: os mesmos de /sableseas giant e /sableseas event.")
                .defineListAllowEmpty("weights",List.of(),()->"nome=10",o->o instanceof String s && s.matches("[a-z_]+=\\d+(\\.\\d+)?"));
        b.pop().push("events");
        events=b.comment("Deixa os eventos do mar acontecerem sozinhos.").define("natural",true);
        eventMinutes=b.comment("Minutos, em média, entre um evento e outro para quem está em alto-mar.").defineInRange("event_minutes",20,1,100_000);
        ghostMobs=b.comment("Máximo de mobs que o navio fantasma traz.").defineInRange("ghost_mobs",7,0,64);
        islands=b.comment("A erupção submarina deixa uma ilhota de verdade no mapa.").define("eruption_island",true);
        b.pop().push("fight");
        health=b.comment("Multiplica a vida dos gigantes.").defineInRange("health",1.,.05,20);
        damage=b.comment("Multiplica o dano dos gigantes e dos eventos em criaturas.").defineInRange("damage",1.,0,20);
        hurtShips=b.comment("Gigantes e eventos furam o casco dos navios.").define("hurt_ships",true);
        crews=b.comment("Navios tripulados por perto entram na briga contra os monstros: quem tem canhão atira, quem não tem foge.").define("crews_fight_giants",true);
        hull=b.comment("Multiplica a força dos golpes no casco.").defineInRange("hull",1.,0,20);
        swallow=b.comment("Chance de a Baleia-Catedral engolir quem cai na frente da boca dela.").defineInRange("swallow",1.,0,1);
        carcassMinutes=b.comment("Minutos que a carcaça boia antes de afundar.").defineInRange("carcass_minutes",20,1,10_000);
        b.pop();
        SPEC=b.build();
    }
    private GiantsConfig() {}
    public static double get(ModConfigSpec.DoubleValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }
    public static int get(ModConfigSpec.IntValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }
    public static boolean get(ModConfigSpec.BooleanValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }
    public static double weight(String name,double usual) {
        if(!SPEC.isLoaded()) return usual;
        for(var s:weights.get()) if(s.startsWith(name+"=")) try { return Double.parseDouble(s.substring(name.length()+1)); } catch(NumberFormatException e) { return usual; }
        return usual;
    }
}
