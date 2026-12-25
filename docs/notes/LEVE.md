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

Ao soltar a âncora, o navio às vezes descia uns 10 blocos em segundo e meio, e às vezes levantava de proa. Vinha de antes da 0.13.0 e estava anotado como não reproduzido. Só aparece depois que outros cabos compridos já saíram do mundo, porque aí o motor deixa um cabo encostar no próprio navio.

A corrente sai pela última guia, e cada elo novo nasce ali. Encostando, o elo travava dentro da própria guia. Enquanto a âncora cai, a ponta de baixo fica presa no mundo no lugar da cabeça, e a cabeça descia puxando o elo travado com força sem limite: o empuxo chegava a 11.500 com o navio pesando 2.000, e ele descia mesmo assim.

- `HullColliders` não põe mais nada sólido na guia para o motor, como já fazia com o cabrestante. Peso, desenho e a colisão com jogador não mudam.
- `AnchorTetherMath.runOut` solta também tanto cabo quanto a cabeça caiu no tique. Antes media só a linha reta, que não cresce quando o navio vai junto.

Em 20 largadas, quatro rodadas do grupo inteiro de ensaios, a altura do navio mudou no máximo 0,1 bloco. Antes eram de 2 a 10. Prender a ponta na cabeça, prender as duas pontas no mundo ou encolher o cabo antes de tirá-lo do motor não resolveram. `tools/leve/volta.sh` com a parte `espia` conta tique por tique o que a corrente e a flutuação fizeram.

## Navio que perde a posição quando dois cascos se encostam

O registro do Sable mostra às vezes `Invalid position (NaN ...)` e `Attempting to recover physics state` no meio de uma batalha. Já acontecia na 0.13.0. A parte `nan` de `volta.sh` guarda os últimos 45 empurrões de cada navio e quem os deu. Em sete ocorrências, tudo que entrou no motor era número normal, e os navios que se perderam juntos estavam a 11 a 25 blocos um do outro, com os cascos encostados. A conta quebra dentro do passo do Rapier, no contato entre os dois.

É do motor do Sable, e ele mesmo põe os navios de volta no último lugar bom, parados. Do nosso lado, `NavalPhysics` não deixa mais uma velocidade quebrada entrar nas médias da flutuação, que sem isso ficariam quebradas pra sempre.

## Medir

`tools/leve` tem a bancada. A tag `[leve: ...]` no commit escolhe os trabalhos, e os resultados vão para a branch `leve-ci`.

- `medir:mar,praia,navios,tudo/antes,agora:BONITO,agora:FRACO`: cliente de verdade, uma variante depois da outra na mesma máquina. `antes` é a versão de `tools/leve/BASE`.
- `medir:servidor/...`: um jogador e mais oito simulados, cada um num navio, longe uns dos outros, e depois oito navios de NPC.
- `medir+puro:custo,tudo/antes,agora`: só servidor.
- `medir+memoria:...`: objetos, texturas e sons.
- `medir+hd:...`: 1280 × 720, com foto.
- `calma+<trabalho>`: o mesmo trabalho com o Calmaria 1.0.0 junto.
- `volta:<commit>+<parte>/<testes>`: repete os ensaios de navio quatro vezes, com partes do código como eram antes.

Só compare variantes do mesmo trabalho. As máquinas da nuvem variam até o dobro entre si. Navio de NPC que surge por acaso no meio da medida estraga a comparação, por isso a bancada desliga os surgimentos.
