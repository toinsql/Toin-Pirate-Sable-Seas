# Notas da 0.14.0: cliente e servidor mais leves

Branch `leve`, a partir da 0.13.0 (`345ae410`). O guia de quem joga e de quem cuida do servidor está em [DESEMPENHO.md](../DESEMPENHO.md).

## Regra

O perfil só muda o desenho. `GerstnerOcean`, `SurfWater`, `LiveWater`, `SeaSwell` e tudo que o servidor soma dão o mesmo número em qualquer perfil, então o convés que o jogador pisa é o que o servidor calcula.

## Cliente

- **Perfis.** `client/Quality` com arquivo próprio, `sableseas-qualidade.toml`. `Quality.now()` é o que o resto do código lê. A variável `SABLESEAS_PERFIL` escolhe um nas máquinas de teste.
- **Mar.** `OceanRenderer` guarda duas leituras inteiras do mar e mistura as duas a cada quadro (`Keys`). No Fraco há uma leitura a cada dois tiques.
- **Costa e lagos.** `OceanEnvironment` renova os pedaços aos poucos, em vez de um chunk inteiro no meio de um quadro.
- **Casco contra onda.** `HullWaveContact` só olha os quadrados de 4 blocos onde a onda pode passar do convés. `HullViewMaskTest.skippingCalmTilesLeavesTheSameContact` compara com a conta inteira. `HullInteriorQuery.RenderHulls` separa os cascos do quadro e `HullInteriorMap.BoxGrid` acha as caixas de perto sem percorrer todas.
- **Cabos, vela e peças.** `RigLoom` tece as cordas num trabalho só por navio e `RigBrush` escreve direto no buffer. Corda longe não balança e vira fita. `CanvasTexture` e `CardTexture` seguram as texturas prontas.
- **Alagamento.** `FloodRenderer` e `ClientFloodCache` só refazem a malha do porão que mudou.
- **Rastro.** `OceanTrails` só pinta até onde o perfil desenha espuma, no ritmo de `mar_ticks`.
- **Vistas.** A passada extra da janela do navio e da água atrás do vidro não roda no Fraco.
- **Borrifo.** `SeaFx` e `WaterSpray` seguem a parte pedida pelo perfil.

## Servidor

- **Mar por navio.** `SeaField` lê o mar numa grade por casco, guarda por 1 a 5 tiques conforme o mar e quem está perto, e pula pedaço de casco que nem a crista alcança.
- **Navio longe.** Com todos a mais de `performance.far_ships` blocos, `HullShape.few()` troca até 384 pedaços por até 48 de mesmo volume e mesmo momento. O porão seco é olhado duas vezes por segundo.
- **Tripulação longe.** `CrewShip` em paz e longe mantém o rumo e pensa a cada 5 tiques (`performance.far_crews`).
- **Porão.** `ShipFloodManager` manda só o que mudou. `FloodGrid.inside` evita perguntar ao mapa do casco célula por célula.
- **Costa.** `CoastalWaveField` reaproveita chunks entre jogadores, não calcula mar aberto e guarda o tipo de cada chunk.
- **Lagos.** `LakeEnclosureScheduler.corners` responde os quatro chunks em volta de uma vez, com uma trava só.
- **Sable.** `SableSubLevelHandler` chama os tipos do Sable direto, sem procurar método por reflexão a cada tique.

`solid`, `awash` e `ENGINE_DRAG` em `NavalPhysics`, e os nomes `NavalPhysics.tick(ServerLevel, ServerSubLevel)` e `ShipFloodManager.tick(ServerLevel, ...)`, ficam como estão. O mod separado que alivia o Sable conta com eles e se encaixa por cima. O Sable Seas não sabe que ele existe.

## Âncora que levava o navio

Ao soltar a âncora, o navio às vezes descia uns 10 blocos em segundo e meio. Vinha da 0.13.0 e de antes, e estava anotado como não reproduzido. Aparece depois que outros cabos compridos já saíram do mundo: aí o cabo encosta nas tábuas do próprio casco e fica mais comprido que a linha reta entre o cabrestante e a cabeça.

Enquanto a âncora cai, a ponta do cabo fica presa no mundo, no lugar da cabeça. O cabo só corria quando a linha reta passava do comprimento dele. Preso no casco, ele esticava antes disso e a cabeça descia puxando o navio com força sem limite: o empuxo chegava a 11.500 com o navio pesando 2.000, e ele descia mesmo assim. E como o navio ia junto, a linha reta não crescia.

`AnchorTetherMath.runOut` agora solta também tanto cabo quanto a cabeça caiu no tique, faça o navio o que fizer. `tools/leve/volta.sh` com a parte `espia` conta tique por tique o que a corrente e a flutuação fizeram.

## Medir

`tools/leve` tem a bancada. A tag `[leve: ...]` no commit escolhe os trabalhos, e os resultados vão para a branch `leve-ci`.

- `medir:mar,praia,navios,tudo/antes,agora:BONITO,agora:FRACO`: cliente de verdade, uma variante depois da outra na mesma máquina. `antes` é a versão de `tools/leve/BASE`.
- `medir:servidor/...`: um jogador e mais oito simulados, cada um num navio, longe uns dos outros, e depois oito navios de NPC.
- `medir+puro:custo,tudo/antes,agora`: só servidor.
- `medir+memoria:...`: objetos, texturas e sons.
- `medir+hd:...`: 1280 × 720, com foto.
- `volta:<commit>+<parte>/<testes>`: repete os ensaios de navio quatro vezes, com partes do código como eram antes.

Só compare variantes do mesmo trabalho. As máquinas da nuvem variam até o dobro entre si. Navio de NPC que surge por acaso no meio da medida estraga a comparação, por isso a bancada desliga os surgimentos.
