# Frota de NPC: notas técnicas e pra juntar

Guia de quem usa: [A frota](../FROTA_NPC.md). Feito em `frota-npc`, a partir de `5b5957aa`.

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

## Cascos e flutuação

- As linhas d'água dos arquivos (`waterline`) valem pra flutuação de hoje, 1 de massa por bloco de água. Se a altura dos navios na água mudar, rode o teste `navios:cascos`: ele compara o calado no jogo com o do arquivo e acusa acima de 0,8 bloco. Depois corrija com `python3 tools/ships/frota.py`.
- O calado calculado fora do jogo bateu com o medido em até 0,06 bloco nos 14. O GM bateu em até 0,1, menos no trenó do Noel (dois patins, 3,1 no papel e 0,26 no jogo) e na canoa.
- Casco de 5 blocos de boca com mastro é instável. Alargar pra 7 no meio resolve mais que aprofundar ou pôr quilha.
- Canoa com um flutuador só vira pro lado sem flutuador numa onda alta. Com dois, não.

## Velas

Os navios usam `sail_winch`, `sail_spool`, bloco de escota e lã como o corsário, pela função `mast` de `tools/ships/estaleiro.py`. Pra trocar por velas novas, mude ali e rode `frota.py`: os 13 cascos saem de novo.

## Arquivos que já existiam e mudaram

A lista completa sai com `git diff --stat 5b5957aa -- . ':!docs'`. O que merece atenção no merge:

| Arquivo | O quê |
| --- | --- |
| `crew/CrewShip.java`, `crew/Sailor.java`, `crew/Captain.java`, `crew/SeaPilot.java`, `crew/Station.java`, `crew/CrewFleet.java` | Hábitos, visita a outro convés, atracação, canhão de proa, escolta e socorro |
| `crew/ShipDefinition.java` | Campos `habits`, `escorts` e `months` |
| `crew/CrewConfig.java` | Seções `robbery`, `law` e `visits`. Surgimento padrão: chance 0,2, limite 8, distância 240 |
| `crew/ShipTraffic.java`, `crew/ShipLauncher.java`, `crew/ShipCommand.java`, `crew/BottledShip.java`, `crew/CrewModule.java`, `crew/CrewPose.java`, `client/CrewClient.java` | Uma a dez linhas cada |
| `api/crew/CaptainBrain.java`, `api/crew/CrewedShip.java`, `api/crew/SeaCrewApi.java`, `api/crew/CrewStation.java` | Métodos novos, nenhum removido. `CrewStation.Kind` ganhou `CAPSTAN` |
| `anchor/AnchorBlockEntity.java`, `anchor/AnchorAutoConnection.java` | Métodos pra tripulação usar a âncora. O caminho do jogador não mudou |
| `crew/DeckMap.java`, `crew/ShipDefinitions.java` | Escotilha em cima de escada e a planta que se renova no `/reload` |
| `data/sableseas/structure/ships/corsair.nbt`, `tools/ships/corsair.py` | Uma escotilha em cima da escada do porão |
| `assets/sableseas/lang/pt_br.json`, `en_us.json` | Chaves novas no fim |
| `data/sableseas/sableseas_ships/corsair.json` | O corsário também ataca pescador e guarda |
| `tools/ship-test/ShipTrials.java`, `ShipGallery.java`, `tools/ci-entrega.sh`, `src/test/.../ShipFilesTest.java` | Só testes |
