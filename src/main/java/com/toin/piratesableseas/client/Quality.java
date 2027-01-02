package com.toin.piratesableseas.client;

import com.mojang.logging.LogUtils;
import com.toin.piratesableseas.SableSeasConfig;
import java.lang.management.ManagementFactory;
import java.util.Locale;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * How much of the machine the sea, the ships and the giants may use on this client. Only the drawing changes: the height of
 * the waves, the way ships float and everything the server decides are the same in every profile.
 */
public final class Quality {
    /** What the player picks. AUTO looks at the machine once, when the game opens. */
    public enum Choice { AUTO, FRACO, MEDIO, BONITO, ULTRA, PERSONALIZADO }

    /**
     * @param seaTicks how many ticks pass between two full readings of the sea. The drawing blends them on every frame
     * @param ropeMotion up to how many blocks a rope swings by itself. Further away it hangs in the same curve, but still
     * @param ropeRound up to how many blocks a rope is a solid body instead of a ribbon that faces the eye
     * @param cloth cells across a sail in front of the eye
     * @param surf up to how many blocks the breaking waves and the wet ground are drawn
     * @param drops share of spray, mist and splashes
     * @param looks the pictures of the mod are this many times smaller on each side
     * @param windows views through ship windows and the clean water behind glass
     * @param small up to how many blocks the small things on deck are drawn
     */
    public record Profile(GraphicsPreset sea, int seaTicks, int ropeMotion, int ropeRound, int cloth, int surf, double drops, int looks,
                          boolean windows, int small) {}

    static final Profile WEAK = new Profile(GraphicsPreset.LOW, 2, 10, 4, 12, 64, .4, 2, false, 48);
    static final Profile MIDDLE = new Profile(GraphicsPreset.MEDIUM, 1, 20, 8, 16, 96, .7, 1, true, 96);
    static final Profile PRETTY = new Profile(GraphicsPreset.HIGH, 1, 40, 14, 24, 160, 1, 1, true, 256);
    static final Profile BEST = new Profile(GraphicsPreset.ULTRA, 1, 64, 24, 24, 160, 1, 1, true, 256);

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Choice> choice;
    private static final ModConfigSpec.EnumValue<GraphicsPreset> sea;
    private static final ModConfigSpec.IntValue seaTicks, ropeMotion, ropeRound, cloth, surf, drops, looks, windows, small;
    private static final int OFF = -1;

    static {
        var b = new ModConfigSpec.Builder();
        choice = b.comment("Perfil de desempenho. Nenhum deles muda a altura das ondas nem a física: o mar é o mesmo pra todo mundo.",
                        "AUTO: olha a memória, o processador e a placa de vídeo quando o jogo abre e escolhe sozinho.",
                        "FRACO: notebook com 8 GB de RAM e vídeo integrado. MEDIO: vídeo integrado mais novo ou placa antiga.",
                        "BONITO: o visual completo. ULTRA: mar detalhado até mais longe. PERSONALIZADO: usa só o que está escrito aqui embaixo.")
                .defineEnum("perfil", Choice.AUTO);
        b.comment("Ajuste fino. O valor -1 (ou CUSTOM, no mar) segue o perfil; qualquer outro valor manda no lugar dele, em qualquer perfil.")
                .push("ajustes");
        sea = b.comment("Malha do mar: LOW, MEDIUM, HIGH ou ULTRA. CUSTOM segue o perfil; com o perfil PERSONALIZADO usa os raios de sableseas-client.toml.")
                .defineEnum("mar", GraphicsPreset.CUSTOM);
        seaTicks = b.comment("De quantos em quantos ticks o mar inteiro é recalculado. Entre um e outro a imagem é suavizada. Maior é mais leve.")
                .defineInRange("mar_ticks", OFF, OFF, 4);
        surf = b.comment("Até quantos blocos aparecem as ondas quebrando e o chão molhado (32 a 160).").defineInRange("praia", OFF, OFF, 160);
        ropeMotion = b.comment("Até quantos blocos a corda balança sozinha. Mais longe ela fica na mesma curva, parada.")
                .defineInRange("corda_balanca", OFF, OFF, 128);
        ropeRound = b.comment("Até quantos blocos a corda tem volume. Mais longe vira uma fita virada pra câmera.")
                .defineInRange("corda_volume", OFF, OFF, 64);
        cloth = b.comment("Quadrados no pano da vela de perto: 8, 12, 16 ou 24.").defineInRange("vela", OFF, OFF, 24);
        drops = b.comment("Quantidade de borrifo, névoa e respingo, em porcento.").defineInRange("borrifo", OFF, OFF, 100);
        looks = b.comment("Texturas do mod: 1 inteiras, 2 pela metade, 4 um quarto. Vale na hora.")
                .defineInRange("texturas", OFF, OFF, 4);
        windows = b.comment("Vista limpa através das janelas do navio debaixo da água: 1 liga, 0 desliga.").defineInRange("janelas", OFF, OFF, 1);
        small = b.comment("Até quantos blocos aparecem as peças pequenas do convés (canhão e leme de navio NPC, sino, bomba).")
                .defineInRange("pecas", OFF, OFF, 256);
        b.pop();
        SPEC = b.build();
    }

    private static volatile Profile now = PRETTY, chosen = PRETTY;
    private static int relief;
    /** The first full load of the game is over: from here on a new size of picture has to be read again on its own. */
    private static boolean drawing;
    /** Test machines draw without a card, so they say which look they want here. */
    private static Choice found, forced = named(System.getenv("SABLESEAS_PERFIL"));
    private static String why = "";

    private Quality() {}

    public static Profile now() { return now; }
    static void drawing() { drawing = true; }
    /** Pictures change size by themselves, so whoever changes the settings has nothing to reload. */
    public static boolean redraws() { return true; }
    /** What the player asked for, before any relief. */
    public static Profile chosen() { return chosen; }
    /** Draws less for a while, from 0 (as chosen) to 3, without touching the settings. Another mod may call this when the machine cannot keep up. */
    public static void relief(int level) {
        level = Math.clamp(level, 0, 3);
        if (level == relief) return;
        relief = level;
        refresh();
    }
    private static void take(Profile p) {
        int before = chosen.looks;
        chosen = p;
        int r = relief;
        if (r > 0) p = new Profile(r == 1 || p.sea == GraphicsPreset.CUSTOM || p.sea == GraphicsPreset.LOW ? p.sea : r > 2 ? GraphicsPreset.LOW : GraphicsPreset.MEDIUM,
                r > 1 ? Math.max(2, p.seaTicks) : p.seaTicks, Math.min(p.ropeMotion, r > 1 ? 5 : 10), Math.min(p.ropeRound, r > 1 ? 0 : 4),
                p.cloth, Math.min(p.surf, r > 2 ? 32 : r > 1 ? 48 : 64), p.drops * (r > 1 ? .4 : .6), p.looks, p.windows && r < 3, Math.min(p.small, r > 1 ? 32 : 64));
        now = p;
        if (before != p.looks && drawing) SableSeasClient.redrawPictures();
    }
    /** What AUTO came to on this machine, and why. */
    public static String reason() { return why; }
    public static Choice picked() {
        var c = forced != null ? forced : SPEC.isLoaded() ? choice.get() : Choice.AUTO;
        return c == Choice.AUTO ? found == null ? Choice.BONITO : found : c;
    }
    public static boolean custom() { return forced == null && SPEC.isLoaded() && choice.get() == Choice.PERSONALIZADO; }

    /** Picks a profile in place of the settings, for tests and measurements. Null gives them back. */
    public static void force(String name) {
        forced = named(name);
        refresh();
    }
    private static Choice named(String name) { return name == null || name.isEmpty() ? null : Choice.valueOf(name.toUpperCase(Locale.ROOT)); }
    public static void choose(Choice c) {
        choice.set(c);
        try { SPEC.save(); } catch (RuntimeException broken) { LogUtils.getLogger().warn("Could not save the quality profile", broken); }
        refresh();
    }

    /** Reads the settings again. Called when they load or change, and once the graphics card is known. */
    public static void refresh() {
        var base = switch (picked()) {
            case FRACO -> WEAK;
            case MEDIO -> MIDDLE;
            case ULTRA -> BEST;
            default -> PRETTY;
        };
        if (forced != null || !SPEC.isLoaded()) { take(base); return; }
        // The older setting still counts for whoever changed it.
        var older = SableSeasConfig.CLIENT_SPEC.isLoaded() ? SableSeasConfig.preset.get() : GraphicsPreset.HIGH;
        take(new Profile(sea.get() != GraphicsPreset.CUSTOM ? sea.get() : custom() || older != GraphicsPreset.HIGH ? older : base.sea,
                Math.max(1, or(seaTicks, base.seaTicks)), or(ropeMotion, base.ropeMotion), or(ropeRound, base.ropeRound),
                cells(or(cloth, base.cloth)), Math.max(32, or(surf, base.surf)), or(drops, (int) (base.drops * 100)) / 100.,
                texture(or(looks, base.looks)), or(windows, base.windows ? 1 : 0) != 0, or(small, base.small)));
    }
    private static int or(ModConfigSpec.IntValue value, int otherwise) { return value.get() == OFF ? otherwise : value.get(); }
    static int cells(int n) { return n >= 24 ? 24 : n >= 16 ? 16 : n >= 12 ? 12 : 8; }
    static int texture(int n) { return n >= 4 ? 4 : n >= 2 ? 2 : 1; }

    /** Looks at the machine. The name of the card is only known on the thread that draws. */
    public static void look(String card) {
        double gigabytes = memory() / (double) (1L << 30);
        int threads = Runtime.getRuntime().availableProcessors();
        double heap = Runtime.getRuntime().maxMemory() / (double) (1L << 30);
        found = judge(gigabytes, heap, threads, card);
        why = String.format(Locale.ROOT, "%.1f GB de RAM, %.1f GB pro jogo, %d linhas de processador, vídeo %s", gigabytes, heap, threads, card);
        LogUtils.getLogger().info("Sable Seas quality profile {} ({})", found, why);
        refresh();
    }

    static Choice judge(double gigabytes, double heap, int threads, String card) {
        String name = card == null ? "" : card.toLowerCase(Locale.ROOT);
        boolean software = name.contains("llvmpipe") || name.contains("softpipe") || name.contains("swiftshader") || name.contains("basic render");
        boolean arc = name.contains("arc") && name.contains("intel");
        boolean old = !arc && name.contains("intel") || name.contains("mali") || name.contains("adreno");
        // Radeon cards sold on their own carry a model such as RX 580. The ones inside a processor only say Graphics or Vega.
        boolean inside = old || (name.contains("radeon") || name.contains("amd")) && !name.contains(" rx ") && !name.contains(" pro ")
                && (name.contains("graphics") || name.contains("vega"));
        // Windows keeps part of 8 GB for the card, so the machine reports less.
        boolean small = gigabytes > 0 && gigabytes < 9 || heap < 2.2;
        if (software || threads <= 2 || small && (inside || threads <= 4) || old && threads <= 8) return Choice.FRACO;
        if (small || inside || threads <= 4) return Choice.MEDIO;
        return Choice.BONITO;
    }
    private static long memory() {
        try {
            return ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os ? os.getTotalMemorySize() : 0;
        } catch (RuntimeException | LinkageError unknown) {
            return 0;
        }
    }
}
