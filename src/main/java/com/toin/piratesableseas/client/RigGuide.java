package com.toin.piratesableseas.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

final class RigGuide {
    static void show(ItemTooltipEvent event) {
        var id=BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!id.getNamespace().equals("sableseas") && !id.toString().equals("simulated:steering_wheel")) return;
        String[] steps=switch(id.getPath()) {
            case "mast_base" -> new String[]{"Comece no centro do convés.","Empilhe o mastro sobre a base."};
            case "mast" -> new String[]{"Suba 5 blocos para uma vela 5 × 4.","Ponha a cinta no alto e a verga","um bloco à frente da cinta."};
            case "mast_band" -> new String[]{"Intercale esta cinta no mastro.","Ligue cunhos dos dois bordos à cinta","para dividir a carga do vento."};
            case "yard" -> new String[]{"Monte 2 + 1 + 2 blocos em linha.","Meça o centro com a ferramenta.","Clique com a vela pelo lado da proa."};
            case "sail_loft" -> new String[]{"Escolha entre velas redondas e de lado.","Arraste os cantos com o direito para medir.","No molde livre, use o esquerdo para cortar.","Use pincel, balde ou foto em 128 × 128.","Clique no código da cor para colar #RRGGBB.","Salve e use a quantidade indicada de lã."};
            case "cut_sail" -> new String[]{"Redonda: clique na verga pela proa.","Cutelo: clique numa verga que já tem vela.","De lado: clique num aro de mastro pela popa.","Bujarrona e vela de estai: num estai ou no gurupés.","Use tesoura para retirar a vela."};
            case "sail_winch" -> new String[]{"Use a ferramenta aqui e depois na verga.","Leve uma linha no inventário.","Clique para assumir: W recolhe, S abre,","Espaço põe o pano por davante para dar ré."};
            case "rigging_tool" -> new String[]{"Selecione o guincho ou cunho.","Clique nos moitões e depois no pano ou verga.","A bordo, role para içar ou recolher.","Clique no cunho para girar a vela."};
            case "pulley" -> new String[]{"Ponha junto à verga ou à cinta.","Selecione até 6 moitões em ordem","entre o guincho e a verga."};
            case "cleat" -> new String[]{"Prenda à verga com a ferramenta e clique:","A D giram todas as vergas do mastro,","S dá ré, W volta a andar para a frente.","Linha no cunho troca entre braço e escota.","Para sustentar o mastro, ligue à cinta."};
            case "deck_wheel" -> new String[]{"Ligue o eixo inferior ao rolamento do leme.","Clique para assumir. A e D giram o timão,","S manda todas as velas darem ré, W avante.","Uma volta e meia dá 45° no eixo.","Shift para sair."};
            case "helm" -> new String[]{"Timão antigo para consulta e decoração.","Use a ferramenta para ver as avarias.","Para governar, use o timão do Aeronautics."};
            case "steering_wheel" -> new String[]{"Ligue a saída da base por eixos","ao rolamento mecânico do Create na popa.","140° na roda dão 35° na pá sem engrenagens.","Use a ferramenta para consultar o porão."};
            case "rudder" -> new String[]{"Na popa, aponte o rolamento mecânico","para baixo. Alinhe a pá com a proa.","Cole as pás entre si e deixe espaço","para girar. Mantenha a pá submersa.","Escolha recolocar só na posição inicial."};
            case "keel" -> new String[]{"Alinhe sob o casco, da proa à popa.","Mantenha submersa para reduzir a deriva."};
            case "wind_chicken" -> new String[]{"Instale acima do mastro.","Observe o bico para ler o vento.","Ajuste a verga para ganhar velocidade."};
            case "mast_hoop" -> new String[]{"Ponha no mastro, na altura do alto da vela.","Use uma vela de lado, clicando pela popa.","Depois clique no mastro para comandar:","W S sobem e descem, A D mexem na escota."};
            case "stay" -> new String[]{"Ponha na proa ou entre dois mastros,","com um mastro alinhado atrás, até 20 blocos.","Use uma bujarrona ou vela de estai.","Clique no estai para comandar a vela."};
            case "boom" -> new String[]{"Instale o suporte pelo eixo da vela.","Clique com a vela pelo lado da proa.","Gire com um cunho ligado à vela."};
            case "bowsprit" -> new String[]{"O mastro deitado que sai da proa.","Clique na ponta com uma bujarrona ou vela","de estai, com um mastro alinhado atrás.","Comande clicando num beque."};
            case "beakhead" -> new String[]{"A plataforma de grade da proa.","Clique para comandar todas as velas","à frente dos mastros de uma vez."};
            case "cutwater" -> new String[]{"A quina que abre a água, na ponta da proa.","Até 4 empilhados tiram 30% do arrasto."};
            case "figurehead" -> new String[]{"Pendure na proa. Uma vale por navio.","A ferramenta de aparelhamento troca a figura:","Carranca: menos monstros do mar.","Sereia: sorte na pesca, e surda para sereias.","Leão: menos dano em combate.","Serpente: respira na água perto do navio."};
            case "ram" -> new String[]{"Vai na proa, na linha da água.","Bata com ele no costado do inimigo","para abrir um rombo sem quebrar o seu."};
            case "hawsehole" -> new String[]{"Troque uma tábua do casco por ele.","Leva o cabo da âncora para fora, como uma","guia de cabo, sem deixar entrar água."};
            case "bilge_pump" -> new String[]{"Ponha no convés, com o bico para fora.","Clique e segure W ou S para bombear.","Um eixo do Create por baixo ou por trás","bombeia sem ninguém."};
            case "scupper" -> new String[]{"Vai na amurada, na altura do convés.","A água do convés escorre para fora","e a tampa não deixa o mar entrar."};
            case "fender" -> new String[]{"Pendure do lado de fora do casco.","Batidas a até 2 blocos dela","fazem um terço do estrago."};
            case "ship_bell" -> new String[]{"Toca sozinho quando entra água no porão","ou um monstro do mar chega perto,","e dá sinal de redstone.","Clique para chamar a tripulação."};
            case "crows_nest" -> new String[]{"Ponha no alto do mastro e entre nele.","Clique para vigiar: mostra navios, monstros","e jogadores com nome e distância.","W abre a luneta."};
            case "binnacle" -> new String[]{"Bússola do navio. A até 5 blocos do timão","de convés, clique para manter o rumo sozinha."};
            case "bollard" -> new String[]{"Ponha um no cais e outro no navio.","Clique nos dois com uma guia para amarrar.","Depois clique: W puxa, S dá cabo.","Agache e clique para soltar."};
            case "davit" -> new String[]{"Ponha na borda, virado para a água.","Clique com um bote para pendurar.","Clique com a mão vazia para descer nele,","e de novo, ao lado do navio, para içar."};
            case "ship_lantern" -> new String[]{"Acende sozinha ao anoitecer.","A ferramenta de aparelhamento troca o vidro:","âmbar, vermelho, verde ou branco."};
            case "sweep" -> new String[]{"Ponha na borda, virado para fora,","até uns 4 blocos acima da água.","Clique para remar: W avante, S ré, A D giram.","Todos os remos do navio acompanham."};
            case "ratlines" -> new String[]{"Ponha ao lado do mastro.","Os cabos de sustentação são ligados","separadamente entre cunho e cinta."};
            case "sail_patch" -> new String[]{"Use diretamente na peça atingida.","Cada remendo recupera um nível de dano."};
            case "ship_repair_kit" -> new String[]{"Espere 5 minutos sem novos impactos.","Leve os blocos originais no inventário.","Clique numa verga para repor até 15."};
            case "repair_extender" -> new String[]{"Use numa verga durante o reparo.","Cada uso acrescenta 5 minutos.","Limite de 6 extensões por combate."};
            default -> null;
        };
        if(id.getPath().equals("cut_sail")) {
            var kind=com.toin.piratesableseas.navigation.StationHud.describe(event.getItemStack());
            if(kind!=null) event.getToolTip().add(Component.literal(kind).withStyle(ChatFormatting.GRAY));
        }
        if(steps==null) return;
        if(!Screen.hasShiftDown())
            event.getToolTip().add(Component.literal("Segure Shift para ver como usar").withStyle(ChatFormatting.GOLD));
        else for(String step:steps) event.getToolTip().add(Component.literal(step).withStyle(ChatFormatting.AQUA));
    }
}
