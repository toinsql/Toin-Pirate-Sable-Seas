# Navios com tripulação

Navios de verdade, com gente de verdade a bordo. O casco é um sublevel do Sable e segue ondas, calado, rombos e colisões como qualquer outro. Quem está no timão, nos canhões e nos guinchos trabalha em blocos **simulados**. Quando ninguém usa o posto, ele volta a ser o bloco de verdade, com o que tinha dentro.

Use a 0.7.0 ou mais nova em servidor. O 0.6.0 fecha o jogo de quem entra no mundo de outra pessoa.

## Testar em cinco minutos

1. Instale o Create Big Cannons 5.11.7 junto dos mods que o Sable Seas já pede. Sem ele o jogo abre normal, mas os três navios prontos ficam desligados, porque o modelo usa canhões do CBC.
2. Num oceano fundo, use `/sableseas ship spawn sableseas:corsair` olhando pro mar. Ele nasce a 70 blocos. O número depois do nome muda a distância: `... sableseas:corsair 140`.
3. No sobrevivência ele te vê, persegue e abre fogo. No criativo ele te ignora.
4. Suba a bordo. A tripulação larga os canhões e vem brigar. Quando o último cai, aparece "O navio é seu" e o timão, o leme e os canhões viram blocos de verdade na hora. Os canhões ficam carregados com a pólvora e a bala que a tripulação tinha posto.
5. `/sableseas ship info` mostra humor, velocidade, água no porão e quantos postos estão simulados ou reais.

Outros comandos: `ship strike` faz a tripulação mais próxima se render, `ship disband` transforma o navio em comum na hora e `ship hire` contrata os mobs em volta de você pro navio em que você está.

Desde a 0.12.0 há mais 24 navios, da canoa ao galeão do tesouro: pesca, correio, mercearia, hospital, regata, reboque, farol, guarda-costeira, ladrões, corsários e outros. [Quem é quem, e como ligar os ladrões ao seu sistema de roubo](FROTA_NPC.md).

Os três primeiros são `sableseas:corsair` (corsário), `sableseas:merchant` (mercador) e `sableseas:ghost` (**Navio amaldiçoado**, só de noite). O Navio fantasma translúcido é outra coisa: é um [evento](MONSTROS_E_EVENTOS.md#os-eventos) e não dá pra tomar. Um não surge sozinho enquanto o outro está por perto.

Desde a 0.10.0 o capitão põe a proa ou a popa na onda gigante, foge de redemoinho e erupção e atira em monstro mergulhado mirando na parte que está fora d'água.

O item **Navio na garrafa** (aba do mod) faz o mesmo que o comando de spawn. Shift troca de navio, inclusive entre os de outros mods.

## Um navio novo sem código

Um arquivo em `data/<seu mod>/sableseas_ships/<nome>.json` e uma estrutura em `data/<seu mod>/structure/`. A estrutura pode ser salva com o bloco de estrutura do jogo. Timão, eixo, rolamento, leme, canhões e guinchos são achados sozinhos.

```json
{
  "required_mods": ["createbigcannons"],
  "name": { "translate": "ship.meumod.galeao" },
  "model": {
    "structure": [ { "id": "meumod:navios/galeao", "weight": 3 }, "meumod:navios/galeao_velho" ],
    "bow": "north",
    "waterline": 6,
    "glue": [ [ [6, 2, 33], [6, 5, 33] ] ],
    "replace": { "minecraft:spruce_planks": "minecraft:mangrove_planks" },
    "sails": { "color": "#a83232", "fabric": 1 }
  },
  "handling": { "speed": 7, "acceleration": 0.9, "turn_rate": 11, "draft": 8, "wind_influence": 0.4 },
  "behavior": { "stance": "aggressive", "sight": 144, "preferred_range": 44, "courage": 0.65, "patrol_radius": 600 },
  "gunnery": { "round": "createbigcannons:shot", "accuracy": 0.6, "reload_ticks": 180, "charge": 4 },
  "crew": [
    { "role": "captain", "entity": "minecraft:vindicator", "names": ["Capitã Dente de Sal"], "health": 40 },
    { "role": "helmsman", "entity": "minecraft:pillager" },
    { "role": "gunner", "entity": "minecraft:pillager", "count": 6 },
    { "role": "sailor", "entity": "minecraft:pillager", "count": 3 }
  ],
  "posts": [ { "role": "lookout", "pos": [7, 24, 22] } ],
  "spawns": [
    { "type": "sea", "weight": 10, "biomes": ["#minecraft:is_ocean"] },
    { "type": "structure", "structures": ["minecraft:pillager_outpost"], "radius": 120, "respawn_ticks": 48000 },
    { "type": "position", "x": 1200, "z": -300, "radius": 40 }
  ],
  "allegiance": { "faction": "pirates", "hostile_to": ["players", "merchants"] }
}
```

Só `model.structure` e `crew` são obrigatórios. O resto tem padrão.

Ponha lastro no fundo do porão. Com tripulação o piloto ajuda a manter o navio em pé, mas depois da tomada quem segura é o peso. O corsário leva pedra no fundo, e o relatório do casco do mod mostra o GM: acima de 0,8 ele aguenta mar e vela.

| Campo | O que faz |
| --- | --- |
| `model.bow` | Pra que lado a proa olha na estrutura |
| `model.waterline` | Altura da linha d'água, em blocos a partir do fundo da estrutura |
| `model.glue` | Pares de cantos com supercola do Create, pro leme sair inteiro no rolamento |
| `model.replace` | Troca blocos e mantém as propriedades. Um casco serve pra vários navios |
| `handling.draft` | Profundidade mínima que o piloto aceita. Conte o calado e mais uns dois blocos de onda |
| `handling.wind_influence` | 0 ignora o vento, 1 sente tudo |
| `behavior.stance` | `aggressive` ataca ao ver, `defensive` só revida, `evasive` foge e atira em quem chega perto |
| `behavior.courage` | Quanto dano aguenta antes de fugir. Com 1 nunca se rende |
| `behavior.brain` | Capitão usado. O padrão é `sableseas:captain` |
| `gunnery.charge` | Velocidade na boca do canhão. Cada carga de pólvora do CBC vale 2 |
| `gunnery.round`, `close_round` | Entidade do projétil, de longe e de perto. Serve qualquer uma do CBC ou de um addon |
| `crew.role` | `captain`, `helmsman`, `gunner`, `sailor`, `lookout`, `marine`. Só com `captain` também funciona: ponha uma bitácula perto do timão, que ela segura o rumo enquanto ele mexe nas velas |
| `crew.entity` | Qualquer mob, de qualquer mod |
| `spawns.type` | `sea`, `structure` ou `position` |
| `spawns.months` | Meses do ano em que esse surgimento vale, de 1 a 12 |
| `habits` | O que ele faz além de navegar e lutar. [Lista](FROTA_NPC.md#criar-navios-com-hábitos) |
| `escorts` | Navios que surgem junto e andam em formação |

`/reload` relê tudo. Um arquivo com o mesmo id de um navio do mod substitui o do mod.

## API

Tudo fica em `com.toin.piratesableseas.api.crew` e roda na thread do servidor.

```java
// Lançar um navio e mandar ele pra um lugar
SeaCrewApi.spawn(level, ResourceLocation.parse("sableseas:corsair"), pos, rumo)
        .ifPresent(navio -> navio.sailTo(destino, 0.8));

// Botar NPCs pra trabalhar em qualquer navio do Sable, até no do jogador
CrewedShip navio = SeaCrewApi.crew(subLevel, "players");
navio.hire(meuNpc, CrewedShip.Role.GUNNER);
navio.hire(outroNpc, CrewedShip.Role.HELMSMAN);
navio.target(inimigo);          // os artilheiros miram, atiram e recarregam sozinhos
navio.course(90, 1, true);      // rumo, acelerador, desviar de terra e de outros navios
navio.course(90, -0.4, true);   // de ré, com a proa nesse rumo

// Escolher o posto à mão
for (CrewStation posto : navio.stations())
    if (posto instanceof CrewStation.Cannon canhao) {
        navio.assign(meuNpc, canhao);
        if (canhao.aim(alvo, velocidade) && canhao.laid()) canhao.fire();
    } else if (posto instanceof CrewStation.Sail vela) vela.canvas(0.5);
    else if (posto instanceof CrewStation.Capstan ancora) ancora.drop();
    else if (posto instanceof CrewStation.Sweep remos) remos.row(1, 0);
    else if (posto instanceof CrewStation.Pump bomba) bomba.pump();

navio.release(meuNpc);          // devolve a vontade própria do NPC, e o posto vira bloco de verdade
```

Um capitão próprio:

```java
SeaCrewApi.registerBrain(ResourceLocation.parse("meumod:comboio"), navio -> new CaptainBrain() {
    public void think(CrewedShip navio) { navio.sailTo(proximoPorto(navio), 0.6); }
});
```

Eventos no barramento do NeoForge, em `CrewedShipEvent`: `Spawning` (dá pra cancelar), `Spawned`, `Fire` (dá pra cancelar ou trocar o projétil), `StationChanged`, `Struck` (rendição) e `Defeated`.

## Configuração

`serverconfig/sableseas-crew.toml`, separado do resto do mod: liga e desliga o módulo e o spawn natural, intervalo, chance, limite por dimensão, distância entre navios, lista de navios bloqueados, multiplicadores de velocidade, visão, recarga e pontaria, distância de tiro, briga entre facções, gritos do capitão e o tempo que um posto vazio leva pra virar bloco de verdade.

## Como funciona por dentro

- `ShipLauncher` monta a estrutura num plot do Sable e põe a tripulação nos postos.
- `CrewShip` decide quem fica onde a cada meio segundo. Os marinheiros ficam sem IA e presos a um ponto do convés, então custam uma transformação de posição por tick.
- `Station` é o posto. Com alguém nele, `FixtureEntity` guarda os blocos reais com todos os dados e anima o conjunto. Sem ninguém por 3 segundos, devolve. Se o servidor cair no meio, os blocos se devolvem sozinhos.
- `SeaPilot` empurra e gira o casco como se o navio andasse. Onda, empuxo, arrasto e batida continuam na física.
- `SeaChart` e `RoutePlanner` leem a profundidade em células de 8 blocos e traçam a rota.
- `Captain` é a tática: intercepta, escolhe o bordo carregado, evita ficar na mira dos canhões do outro, foge a favor do vento e volta consertado.
- `Ballistics` resolve a mira com a mesma conta de voo do CBC, com alvo e navio em movimento.
- `CannonBridge` é a única classe que conhece o CBC, por nome de registro.
