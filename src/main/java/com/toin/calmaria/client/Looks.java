package com.toin.calmaria.client;

import com.toin.calmaria.CalmariaMod;
import java.lang.management.ManagementFactory;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.*;

/** calmaria-client.toml. Only what this machine draws. */
public final class Looks {
    public enum Profile { AUTO, LEVE, COMPLETO }
    private static final EnumValue<Profile> profile;
    private static final BooleanValue cut,fog,patient,machines;
    public static final ModConfigSpec SPEC;
    static {
        var b=new ModConfigSpec.Builder();
        profile=b.comment("LEVE desliga três enfeites do Sable que pesam em vídeo integrado: a luz que muda no casco quando o navio vira, o recorte da água comum dentro do casco e a sombra do navio no chão.",
                "Com o Toin Pirate Sable Seas o recorte da água não faz falta, porque o mar dele já se recorta sozinho.",
                "COMPLETO deixa como está na configuração do Sable. AUTO escolhe LEVE com menos de 9 GB de memória no computador.").defineEnum("perfil",Profile.AUTO);
        cut=b.comment("Desenha só os pedaços do navio que estão na tela, em vez do navio inteiro.").define("recorte",true);
        fog=b.comment("Não desenha o pedaço do navio que a neblina já escondeu.").define("neblina",true);
        patient=b.comment("Casco que muda fora da tela só é redesenhado quando aparece, e o de longe espera até um segundo e meio. Alivia o processador numa batalha.").define("esperar",true);
        machines=b.comment("Máquina de navio longe ou fora da tela se mexe menos vezes por segundo neste computador. O servidor continua igual.",
                "Com o Toin Pirate Sable Seas quem cuida disso é ele.").define("maquinas",true);
        SPEC=b.build();
    }
    private static boolean on(BooleanValue v) { return !SPEC.isLoaded() || v.get(); }
    static boolean cut() { return on(cut); }
    static boolean fog() { return on(fog); }
    static boolean patient() { return on(patient); }
    public static boolean machines() { return !SEAS && on(machines); }
    private static final boolean SEAS=ModList.get().isLoaded("sableseas");

    private static final boolean SMALL=small();
    private static boolean small() {
        try { return ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os && os.getTotalMemorySize()<9L<<30; }
        catch(RuntimeException | LinkageError unknown) { return false; }
    }
    public static boolean plain() {
        var p=SPEC.isLoaded()?profile.get():Profile.AUTO;
        return p==Profile.LEVE || p==Profile.AUTO && SMALL;
    }
    /** Lets Sable read its own settings again, through ours. */
    static void changed() {
        try { if(dev.ryanhcode.sable.SableClientConfig.SPEC.isLoaded()) dev.ryanhcode.sable.SableClientConfig.onUpdate(true); }
        catch(RuntimeException | LinkageError e) { CalmariaMod.LOG.warn("Não deu pra passar o perfil pro Sable",e); }
    }
    private Looks() {}
}
