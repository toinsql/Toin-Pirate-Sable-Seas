package com.toin.calmaria;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.*;

/** calmaria-server.toml. Every part can be switched off by itself; off means Sable's own way. */
public final class Settings {
    private static final BooleanValue lightWater,lightTerrain,lightTouch,rest,sway,reach,relief,slices;
    private static final IntValue farDistance,farPace,calmSeconds,restDistance,wakeDistance,driftDistance,swayDistance,awakeSeconds,reachMargin,busyAt,sliceTime;
    private static final DoubleValue wander;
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

        b.comment("Bicho, tripulante e item em cima ou do lado do navio, batendo nos blocos dele.").push("contato");
        lightTouch=b.comment("Faz a conta de encostar por um caminho mais curto. O resultado é o mesmo.").define("leve",true);
        b.pop();

        b.comment("Navio parado sai do motor de física e volta na hora em que alguém precisa dele.",
                "Continua sendo de blocos de verdade: baú, fornalha e redstone a bordo seguem funcionando.").push("repouso");
        rest=b.define("ligado",true);
        calmSeconds=b.comment("Quantos segundos o navio precisa ficar quieto antes de dormir.").defineInRange("segundosQuieto",8,2,19);
        wander=b.comment("Quanto ele pode ter andado nesse tempo e ainda contar como quieto, em blocos. Navio ancorado gira um pouco no cabo.").defineInRange("folga",4.,.1,16);
        restDistance=b.comment("Só dorme sem nenhum jogador a menos blocos que isto do casco.").defineInRange("distanciaDormir",24,4,512);
        wakeDistance=b.comment("Acorda quando um jogador chega a esta distância do casco. Deixe menor que distanciaDormir, senão ele fica dormindo e acordando.").defineInRange("distanciaAcordar",12,2,512);
        driftDistance=b.comment("Navio à deriva, sem âncora nem cabo, só dorme quando não há jogador a menos blocos que isto. Dormindo, ele para de ser levado pela corrente. 0 desliga.").defineInRange("distanciaDeriva",96,0,1024);
        sway=b.comment("Navio dormindo continua subindo, descendo e inclinando com a onda.").define("balancar",true);
        swayDistance=b.comment("Mais longe que isto de todo jogador, o navio dormindo nem balança.").defineInRange("distanciaBalancar",160,16,1024);
        awakeSeconds=b.comment("Quantos segundos o navio fica acordado depois de acordar, no mínimo.").defineInRange("segundosAcordado",10,1,600);
        b.pop();

        b.comment("O que o servidor manda pra cada jogador.").push("rede");
        reach=b.comment("Cada jogador só recebe os navios que cabem na distância de visão dele. Quem joga com visão curta guarda menos navio na memória.",
                "Desligado, todo mundo recebe tudo até a distância da configuração do Sable (320 blocos).").define("alcancePorJogador",true);
        reachMargin=b.comment("Quantos blocos além do último chunk visível o navio ainda é mandado. O navio é medido pelo meio dele.").defineInRange("folga",48,0,512);
        b.pop();

        b.comment("Salvar o mundo sem engasgo.").push("salvar");
        slices=b.comment("No salvamento automático, grava os navios aos poucos em vez de todos no mesmo tick. Ao fechar o servidor e no /save-all grava tudo de uma vez.").define("aosPoucos",true);
        sliceTime=b.comment("Quantos milissegundos por tick podem ir pra isso. Pelo menos um navio é gravado por tick.").defineInRange("msPorTick",3,1,40);
        b.pop();

        b.comment("Última defesa quando o servidor não dá conta.").push("alivio");
        relief=b.comment("Com o servidor perto do limite, a física faz um passo por tick em vez de dois, até ele folgar de novo.",
                "Enquanto isso, batida forte entre navios fica menos precisa.").define("passos",true);
        busyAt=b.comment("Média de milissegundos por tick em que o alívio entra. Ele sai 10 ms abaixo disto. O limite do jogo é 50. Com 1, o passo único vale sempre.").defineInRange("comecaEm",45,1,200);
        b.pop();
        SPEC=b.build();
    }
    private static boolean on(BooleanValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }
    private static int of(IntValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }
    private static double of(DoubleValue v) { return SPEC.isLoaded()?v.get():v.getDefault(); }

    public static boolean lightWater() { return on(lightWater); }
    public static boolean lightTerrain() { return on(lightTerrain); }
    public static boolean lightTouch() { return on(lightTouch); }
    public static int farDistance() { return of(farDistance); }
    public static int farPace() { return of(farPace); }
    public static boolean rest() { return on(rest); }
    public static int calmTicks() { return of(calmSeconds)*20; }
    public static double wander() { return of(wander); }
    public static int restDistance() { return of(restDistance); }
    public static int wakeDistance() { return Math.min(of(wakeDistance),of(restDistance)); }
    public static int driftDistance() { return of(driftDistance); }
    public static int swayDistance() { return on(sway)?of(swayDistance):0; }
    public static int awakeTicks() { return of(awakeSeconds)*20; }
    public static boolean reach() { return on(reach); }
    public static int reachMargin() { return of(reachMargin); }
    public static boolean slices() { return on(slices); }
    public static int sliceTime() { return of(sliceTime); }
    public static boolean relief() { return on(relief); }
    public static int busyAt() { return of(busyAt); }
    private Settings() {}
}
