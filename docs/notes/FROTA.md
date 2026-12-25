# Frota de NPC: notas técnicas e pra juntar

Guia de quem usa: [A frota](../FROTA_NPC.md). Feito em `frota-npc`, a partir de `5b5957aa`. Desde a 0.12.0 a branch já contém o merge de `manobras-e-velas` (`2af41d9`).

## Pra juntar em `navios-tripulados`

1. Traga `frota-npc` primeiro. Com ela vem `manobras-e-velas` inteira, então não precisa juntar as duas de novo. `navios-tripulados` não andou desde `5b5957aa`, então entra sem conflito.
2. Depois `agua-viva` (`f986412`). O único código que as duas mudaram é `hull/NavalPhysics.java`, e o Git junta sozinho. Sobra conflito em `PROGRESS.md`, `PROGRESSO_DOS_CHATS.md`, `gradle.properties` e nos dois scripts `tools/ci*.sh`.
3. `.github/workflows/frota.yml` só roda em `frota-npc`. Pode apagar na junção. Quem vale lá é `testes.yml`, e `tools/ci.sh` é o mesmo.

O que conferir depois de juntar:

- `navios` inteiro (48 testes). Os de casco (`cascos`, `cascos2`) comparam o calado no jogo com o do arquivo: se a água viva mudar a altura do navio, eles acusam.
- Encostar, abordar, rebocar e passar cabo dependem de dois cascos parados lado a lado. A água viva empurra navio, então repita `navios:visitas,saque,amarra` e `navios:reboque` com ela ligada.
- Navio que foge de onda e de redemoinho lê `SeaSwell`. A água viva soma nela, e o capitão pode passar a reagir a onda que antes não via.
- Modo combate: `navios:combate`. Pedido do Toin em 24/12, tem que estar na versão junta.
- Monstro que bate em navio de NPC chama socorro e guarda-costeira. Com a água viva a pancada também empurra: vale uma olhada em `fotos:cacada`.

## Peças

- `Habits` guarda os tipos de hábito e o codec do campo `habits`. O codec é lido só quando precisa, porque as ofertas da mercearia dependem dos registros de itens, e um cliente pode pedir uma parte do arquivo antes deles.
- `CrewShip` chama os hábitos a cada 5 ticks, na ordem do arquivo, antes do capitão. O primeiro que devolve `true` fica com o timão. O capitão continua olhando em volta, então quem é atacado reage no meio de uma visita.
- `Gangway` mede a boca dos dois cascos na linha d'água, põe o navio do lado e acha a borda mais perto pra pular (até 8,5 blocos). `Sailor` sabe andar no convés de outro navio e guarda uma sacola que cai com ele.
- `SeaPilot.moor` é a atracação: chega devagar, freia com remos e croques e corrige de lado. Longe do ponto, vira antes de acelerar.
- `Social` é a base das visitas: acha um jogador, vê se já foi visitado, encosta e vai embora.
- `SeaLedger` é salvo no mundo: procurados, datas de visita, navios roubados e cartas.
- `Thieves` tem quatro fases: passear, chegar, a bordo e fugir. `Robbery` responde o que dá pra levar.

- `Housekeeping` cuida do que ninguém manda: fogo, sino, velas de cera e peças que sumiram. `Blueprint` é a planta de cada modelo, lida uma vez da estrutura e dividida por todos os navios iguais. Fica de fora o que é máquina, canhão, baú e o leme colado no rolamento.
- Furo ou água embaixo do convés de barco pequeno não tem descida. `DeckMap.reach` procura até 7 blocos acima e o serviço é feito dali, como se levantassem uma tábua. Antes disso esses furos nunca eram tapados.
- `CrewShip.fill` tira gente do posto parado quando não sobra ninguém. Sem isso, no barco de pesca todo mundo tinha posto fixo e nada era consertado.
- Quando a verga cai, os guinchos e cunhos soltam o cabo. `CrewRig.loose` acha quem ficou sem linha e o carpinteiro amarra de novo com os dados da planta.
- `Station.Capstan` usa a âncora que já existe no mod. `AnchorBlockEntity` ganhou cinco métodos pra isso (`drop`, `lean`, `rig`, `handle` e o trabalho somado no tick) e continua igual pro jogador. O navio com âncora no chão não recebe empurrão do piloto.
- Içar uma âncora presa no fundo com onda alta puxa a proa pra baixo e vira barco leve. Num teste o barco chegou a voar. Por isso, enquanto a tripulação iça, o cabo e o ferro saem da física: só o cabrestante gira, e a âncora volta de verdade pendurada na proa no final. Pro jogador nada mudou, então vale conferir içar com onda alta num barco leve.
- A âncora fica na proa em cima da borda, com o cabo saindo pelas guias acima da linha d'água. Guia tem furo de verdade, então abaixo da água ela alaga o porão.

## Segunda leva: peças novas

- Seis hábitos: `Spur` (esporão), `Boarders` (abordagem), `Divers` (mergulho), `Salvage` (socorro e reboque), `Regatta` (corrida) e `Beacon` (farol). `Salvage` estende `Medics`, que ficou mais aberto pra isso.
- `ShipHabit.look` roda a cada 5 ticks mesmo quando outro hábito está com o timão. É onde se nota inimigo.
- `Station.Sweep` (remos) e `Station.Pump` (bomba) são postos simulados como os outros. O remo só anima: a força continua no piloto, e `Oars` não empurra casco com piloto (`CrewRig.piloted`), senão contava duas vezes.
- `course` aceita acelerador negativo até -0,6. O piloto dá ré com o pano por davante, com os remos ou com os dois.
- `CrewRig` é a porta entre a tripulação e o aparelho de `navigation/`: abrir, brasear, pano por davante, cabeços, turcos, beque, gávea e modo combate. Se uma peça mudar de nome ou de campo, é só ali.
- Barco com um tripulante só: a `Bitácula` segura o rumo enquanto ele mexe no pano. Antes disso ele nunca largava o timão. `ShipFilesTest` aceita tripulação só com capitão.
- Dois cascos no mesmo cabo: `CrewRig.moor` amarra de cabeço a cabeço, até 14 blocos. No reboque quem puxa é o cabo de verdade, e o rebocador anda a 70%.
- Antes de rebocar, `CrewShip.towing` solta o cabo que segurava os dois lado a lado. Ele ocupa o cabeço do outro barco, que muitas vezes é o único.
- `BeaconCue` diz ao cliente qual lanterna está girando, a cada dois segundos, e `BeaconLight` desenha o feixe por cima do mundo pronto, como as fitas de vento. Só vai pra quem está a menos de 320 blocos.
- Os testes de navio desligam os eventos e os monstros naturais. Uma erupção no meio do ensaio já matou a tripulação inteira do rebocador e reprovou o teste.
- Rode `manobras:marujos` num trabalho só dele. Depois de `prontos` e `calado` no mesmo servidor o barco de teste fica quase parado e perde o rumo (14 a 25 graus de erro). Sozinho passa, com 2,3. Não descobri o que os outros dois deixam pra trás.
- A canoa de explorador só nota quem está a menos de 64 blocos. A prova `visitas` lançava ela a 72 e às vezes o primeiro rumo da patrulha levava embora.
- Falar com alguém a bordo antes de o navio encostar conta como encontro (`Social.meet`). Sem isso o pedido era esquecido na chegada.
- Cesto da gávea já é posto de vigia. Um `posts` no mesmo lugar é ignorado, senão o vigia fica trocando de um pro outro sem subir.
- Esporão tem que passar pelo menos dois blocos de qualquer outra coisa na proa. Na primeira versão a figura da galé batia antes e o ferro não furava nada.

## Modo combate com NPC

- Quem liga é `CrewFleet.battle`, quando a tripulação acerta, é acertada ou aborda. Ela guarda a briga por casco em `fights` e chama `NavalCombat.engage` nos dois.
- A cada segundo `peace` olha se ainda existe inimigo com aquele casco em vista. Dez segundos sem ninguém fecham a briga: `NavalCombat.settle` recua o relógio e a janela de reparo abre na hora.
- `Battle.rival` guarda o último golpe que não veio de NPC. Com um desses há menos de 5 minutos, `settle` não faz nada e a espera antiga continua valendo.
- Estilhaço e explosão do Create Big Cannons às vezes chegam sem dono. `CrewFleet.blow` trata esses como da tripulação quando o casco está numa briga com ela.
- `Rival` vai no save. Save antigo sem ele usa `Last`, que é o jeito de antes.

## Cascos e flutuação

- As linhas d'água dos arquivos (`waterline`) valem pra flutuação de hoje, 1 de massa por bloco de água. Se a altura dos navios na água mudar, rode o teste `navios:cascos`: ele compara o calado no jogo com o do arquivo e acusa acima de 0,8 bloco. Depois corrija com `python3 tools/ships/frota.py`.
- O calado calculado fora do jogo bateu com o medido em até 0,06 bloco nos 14. O GM bateu em até 0,1, menos no trenó do Noel (dois patins, 3,1 no papel e 0,26 no jogo) e na canoa.
- Casco de 5 blocos de boca com mastro é instável. Alargar pra 7 no meio resolve mais que aprofundar ou pôr quilha.
- Canoa com um flutuador só vira pro lado sem flutuador numa onda alta. Com dois, não.

## Velas

Os 14 da primeira leva usam `sail_winch`, `sail_spool`, bloco de escota e lã como o corsário, pela função `mast` de `tools/ships/estaleiro.py`. Os dez da segunda usam as velas de `manobras-e-velas`, por `pole` (aro no mastro) e `jib` (estai e gurupés), em `tools/ships/armada.py`.

- Lanterna de navio pendura num suporte e precisa de madeira atrás. `lantern` acha a face de fora do casco, e o programa avisa se alguma ficou solta.
- `slab`, `stair`, `log`, `door` e `lamp` devolvem `State`, que `put` e `both` leem como propriedades do bloco. Um dicionário comum ali vira NBT, e era assim que a direção se perdia até a 0.11.0.
- `HullInteriorMap` só chama uma célula de porão se achar parede em 6 de 8 direções a até 32 blocos. Casco mais comprido que isso precisa de antepara no porão, como a do galeão em z 7 e -7.
- Escovém tem furo de verdade. No galeão ele fica em y 1, porque em y -1 entrava água.

## Arquivos que já existiam e mudaram

A lista completa sai com `git diff --stat 5b5957aa -- . ':!docs'`. O que merece atenção no merge:

| Arquivo | O quê |
| --- | --- |
| `crew/CrewShip.java`, `crew/Sailor.java`, `crew/Captain.java`, `crew/SeaPilot.java`, `crew/Station.java`, `crew/CrewFleet.java` | Hábitos, visita a outro convés, atracação, canhão de proa, escolta e socorro |
| `crew/ShipDefinition.java` | Campos `habits`, `escorts` e `months` |
| `crew/CrewConfig.java` | Seções `robbery`, `law` e `visits`. Surgimento padrão: chance 0,2, limite 8, distância 240 |
| `crew/ShipTraffic.java`, `crew/ShipLauncher.java`, `crew/ShipCommand.java`, `crew/BottledShip.java`, `crew/CrewModule.java`, `crew/CrewPose.java`, `client/CrewClient.java` | Uma a dez linhas cada |
| `api/crew/CaptainBrain.java`, `api/crew/CrewedShip.java`, `api/crew/SeaCrewApi.java`, `api/crew/CrewStation.java` | Métodos novos, nenhum removido. `CrewStation.Kind` ganhou `CAPSTAN`, `SWEEP` e `PUMP`. `course` aceita ré |
| `anchor/AnchorBlockEntity.java`, `anchor/AnchorAutoConnection.java` | Métodos pra tripulação usar a âncora. O caminho do jogador não mudou |
| `crew/DeckMap.java`, `crew/ShipDefinitions.java` | Escotilha em cima de escada e a planta que se renova no `/reload` |
| `data/sableseas/structure/ships/corsair.nbt`, `tools/ships/corsair.py` | Uma escotilha em cima da escada do porão |
| `assets/sableseas/lang/pt_br.json`, `en_us.json` | Chaves novas no fim |
| `data/sableseas/sableseas_ships/corsair.json` | O corsário também ataca pescador e guarda |
| `navigation/NavalCombat.java`, `navigation/Navigation.java`, `mixin/CannonImpactMixin.java` | Modo combate com NPC: quem deu o golpe vai junto, e a briga com tripulação tem começo e fim |
| `navigation/CrewRig.java` | De `manobras-e-velas`. Cabeços, turcos, bomba com mangueira, beque, gávea e combate pra tripulação |
| `navigation/Davits.java`, `navigation/Fittings.java`, `navigation/Oars.java`, `navigation/CourseKeeper.java` | De `manobras-e-velas`. O bote desce sem jogador, a bomba tira água de outro casco, remo não empurra navio com piloto e a bitácula aceita o timão que a tripulação já achou |
| `data/sableseas/sableseas_ships/cutter.json` | A guarda também ataca `raiders` |
| `tools/ship-test/ShipTrials.java`, `ShipGallery.java`, `tools/ci-entrega.sh`, `src/test/.../ShipFilesTest.java` | Só testes |
