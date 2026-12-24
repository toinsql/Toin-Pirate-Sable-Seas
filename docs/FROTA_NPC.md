# A frota: 14 navios com vida própria

Além do corsário, do mercador e do navio amaldiçoado, o mar agora tem 14 barcos menores. Cada um tem casco próprio, tripulação própria e um motivo pra estar ali. Todos boiam, viram, furam e afundam como os outros, e todos viram seus se você tomar.

Pra ver qualquer um: `/sableseas ship spawn sableseas:<nome>` olhando pro mar, ou o item **Navio na garrafa** (Shift troca).

## Os do bem

| Nome | Navio | O que ele faz quando te encontra |
| --- | --- | --- |
| `canoe` | Canoa do explorador | Encosta, te chama e guia até o naufrágio, a ruína ou o monumento mais perto. Se você ficar pra trás, ele espera |
| `fisher` | Barco de pesca | Para, joga a linha, puxa peixe e guarda no barril. Se você estiver do lado, às vezes ganha um |
| `courier` | Correio do mar | Joga no seu convés o jornal do mar, com notícias de verdade do seu mundo, e as cartas que mandaram pra você |
| `trader` | Barco-loja | Encosta e abre a loja. Você compra direto com o vendedor |
| `healer` | Barco da cura | Vem quando você está ferido ou com o casco furado. Joga poção de cura e manda gente a bordo tapar os furos |
| `cutter` | Guarda-costeira | Quatro canhões. Patrulha, responde a pedido de socorro e caça pirata, ladrão e jogador procurado |
| `hunter` | Caça-monstros | Procura os monstros gigantes do mod e briga com eles, com ou sem você. Quando ganha, a tripulação faz festa |
| `bards` | Barca da festa | Encosta e toca uma música que eu compus pro mod, com fogos à noite. Quem ouve ganha sorte e velocidade |
| `noel` | Barca de Natal | Só surge em dezembro, pelo relógio do computador. Joga três presentes no seu convés |

## Os que não são do bem

| Nome | Navio | O que ele faz |
| --- | --- | --- |
| `skiff` | Bote dos trombadinhas | Pequeno e rápido, sem canhão. Dois pulam no seu barco, pegam até 3 pilhas e somem |
| `thief` | Chalupa dos ladrões | Sem canhão. Vem mais à noite. Quatro pulam a bordo e levam até 8 pilhas |
| `smuggler` | Contrabandista | Só à noite. Não rouba: vende o que o barco-loja não vende |
| `gunboat` | Canhoneira | Um canhão só, na proa. Anda em bando de até três, em formação |
| `fireship` | Brulote | Vem reto pra cima de você cheio de pólvora e explode no seu casco. Atire de longe |

Só `cutter`, `gunboat` e `hunter` usam canhão do Create Big Cannons. Os outros funcionam sem ele.

## Socorro e procurados

- Navio do bem atacado solta um sinalizador vermelho. A guarda ou o caçador mais perto larga o que está fazendo e vem.
- Atacar navio do bem soma pontos: meio por acerto, quatro por morte, um por mexer no baú deles. Com cinco, você fica **procurado** e a guarda passa a te atacar. Some um ponto por minuto, e cada pirata que você derrota tira mais um.
- Tudo isso muda ou desliga na config, em `[law]`.

## Cartas entre jogadores

Renomeie qualquer item na bigorna com o nome do jogador que vai receber e clique com ele em alguém do barco do correio. O próximo carteiro que achar essa pessoa entrega. Funciona com quem está fora do servidor.

## O que a tripulação faz sozinha a bordo

Vale pra todos os navios com tripulação, dos 14 ao corsário. Cada linha tem um teste que mostra acontecendo (`navios:oficio` e `navios:escotilha`).

| O que tem no navio | O que eles fazem |
| --- | --- |
| Furo no casco | Vão até ele e tapam com martelo |
| Água no porão | Tiram de balde depois de tapar |
| Tábua, mastro, verga, cunho ou escada que sumiu | Repõem no lugar, igual era, com a vela e os cabos. Usam a madeira de reserva do navio (96 peças) e depois as tábuas e toras do porão |
| Vela rasgada | Costuram |
| Fogo no convés | Correm com balde, até no meio da briga |
| Timão e leme | O timoneiro gira a roda, e o leme gira junto |
| Guincho e escota | Abrem, recolhem e giram as velas com o vento |
| Canhão | Limpam, carregam, miram e atiram |
| Âncora | Largam quando param, e à noite se o fundo estiver perto. Dois giram o cabrestante pra subir. Em fundo de pedra ela escorrega, igual à sua |
| Sino | Tocam quando começa briga ou fogo |
| Vela de cera e fogueira | Acendem quando escurece e apagam de manhã |
| Porta, portão e escotilha em cima de escada | Abrem pra passar e fecham atrás |

Máquinas, canhões e baús quebrados não voltam: isso é prejuízo de verdade, e é o que faz valer a pena atirar.

Quando ninguém está mexendo, tudo isso é bloco normal. Se você toma o navio, a âncora, o timão, os guinchos e os canhões são seus pra usar.

# Ladrões e o sistema de roubo do seu SMP

Os ladrões fazem a parte do mar sozinhos: escolhem a vítima, encostam, pulam a borda, andam até o baú, voltam e fogem. **O que pode ser roubado, quanto demora e o que acontece depois** é uma peça separada que você troca.

O que vem pronto abre baús e barris (qualquer bloco com inventário), leva uma pilha por vez e guarda no porão do navio deles. Quem alcançar o navio pega tudo de volta. Bater em um ladrão faz ele derrubar o que carrega.

## Ajustar sem código

No arquivo do navio (`data/sableseas/sableseas_ships/thief.json`, ou um seu):

```json
"habits": [ {
  "type": "sableseas:rob",
  "robbery": "sableseas:containers",
  "victims": ["players", "merchants", "folk"],
  "thieves": 4,
  "max_stacks": 8,
  "search_ticks": 70,
  "sight": 112,
  "cooldown_ticks": 9000,
  "only_at_night": false,
  "commands": {
    "start": "execute as @a[distance=..48] run title @s actionbar \"Ladrões a bordo!\"",
    "take": "playsound minecraft:block.chest.locked hostile @a ~ ~ ~",
    "end": "scoreboard players add roubos mar 1"
  }
} ]
```

Os comandos rodam como o ladrão, no lugar dele, com permissão 2.

- `data/sableseas/tags/block/thief_proof.json`: blocos em que eles não mexem (cofres do seu SMP, por exemplo).
- `data/sableseas/tags/item/thieves_ignore.json`: itens que eles nunca levam.
- Baú com `Lock` do jogo também fica de fora.
- `serverconfig/sableseas-crew.toml`, em `[robbery]`: liga e desliga, exige jogador por perto, máximo de pilhas, sossego depois de um roubo e **`system`**, que põe um sistema de roubo em todos os ladrões de uma vez.

## Ligar o seu sistema

No seu mod, com o Sable Seas como dependência:

```java
// No construtor do mod ou no FMLCommonSetupEvent
SeaCrewApi.registerRobbery(ResourceLocation.parse("meusmp:roubo"), new Robbery() {
    @Override public boolean allowed(Heist roubo) {
        // Área protegida, clã aliado, horário, o que você quiser
        return !MeuSmp.protegido(roubo.victim());
    }
    @Override public List<BlockPos> targets(Heist roubo) {
        return MeuSmp.bausQueDaPraRoubar(roubo.level(), roubo.victim());
    }
    @Override public int effort(Heist roubo, Mob ladrao, BlockPos bau, int padrao) {
        return MeuSmp.nivelDaTranca(bau) * 40;
    }
    @Override public void working(Heist roubo, Mob ladrao, BlockPos bau, double feito) {
        // Quatro vezes por segundo: barra de arrombamento, alarme, barulho
        if (feito > 0.5) MeuSmp.tocarAlarme(roubo.witnesses());
    }
    @Override public List<ItemStack> take(Heist roubo, Mob ladrao, BlockPos bau) {
        return MeuSmp.roubar(bau, ladrao);   // tire do baú aqui e devolva o que saiu
    }
    @Override public void delivered(Heist roubo, Mob ladrao, List<ItemStack> saque) { }
    @Override public void finished(Heist roubo, boolean limpo) {
        MeuSmp.registrarCrime(roubo.victim(), limpo);
    }
});
```

Depois escolha onde ele vale:

- em todos: `system = "meusmp:roubo"` na config;
- em um navio: `"robbery": "meusmp:roubo"` no arquivo dele.

Só `targets` e `take` são obrigatórios. As posições são as do bloco dentro do navio, as mesmas que `level.getBlockEntity` usa.

Se você só quer reagir sem trocar o sistema, ouça os eventos `HeistEvent.Start` (dá pra cancelar), `HeistEvent.Take` (dá pra cancelar ou trocar a lista) e `HeistEvent.End` no barramento do NeoForge.

O nível de procurado também é seu: `SeaCrewApi.wanted(jogador)` lê e `SeaCrewApi.wanted(jogador, pontos)` soma ou tira.

# Criar navios com hábitos

`habits` aceita um nome (`"sableseas:fish"`) ou um objeto com ajustes. Um navio pode ter vários.

| Tipo | Ajustes |
| --- | --- |
| `sableseas:rob` | os da seção de cima |
| `sableseas:fish` | `work_ticks`, `rest_ticks`, `catch` (lista de itens) |
| `sableseas:deliver` | `news`, `letters`, `gifts` (loot table), `gift_count` |
| `sableseas:trade` | `trades` (ofertas no formato do jogo), `stay_ticks` |
| `sableseas:heal` | `potion`, `repair` |
| `sableseas:perform` | `play_ticks`, `effects`, `fireworks` |
| `sableseas:guide` | `structures` (ids ou #tags), `reach_chunks` |
| `sableseas:ram` | `power`, `fuse_range` |
| `sableseas:hunt` | `range` |
| `sableseas:guard` | `range` |

Os que fazem visita (`deliver`, `trade`, `heal`, `perform` e `guide`) aceitam mais três: `range` é a distância em que ele te nota, `cooldown_ticks` é quanto tempo leva pra visitar o mesmo jogador de novo e `shout` é a frase da chegada.

Outros campos novos no arquivo do navio:

- `"escorts": [ { "ship": "sableseas:gunboat", "count": 2, "chance": 0.5 } ]` faz ele surgir com companhia em formação.
- `"months": [12]` dentro de um item de `spawns` limita os meses do ano.

Um hábito novo em Java:

```java
SeaCrewApi.registerHabit(ResourceLocation.parse("meusmp:cobrar_pedagio"),
        Codec.INT.optionalFieldOf("preco", 5),
        (navio, preco) -> new ShipHabit() {
            @Override public boolean think(CrewedShip navio) {
                // A cada 5 ticks. true segura o timão, false devolve pro capitão
                return false;
            }
        });
```

Ele entra no arquivo como `{ "type": "meusmp:cobrar_pedagio", "preco": 8 }`. `ShipHabit` também recebe clique do jogador em um tripulante (`talk`), tick (`tick`) e salva o que você quiser (`save`, `load`).

O `CrewedShip` ganhou `alongside(navio, folga)` pra encostar, `cross(npc, navio)` pra pular a borda, `walk`, `say` e `troubled`.

# Estaleiro

Os cascos são desenhados por código em `tools/ships/frota.py`. Mudou um, rode:

```
python3 tools/ships/frota.py thief --preview /tmp
```

Ele grava a estrutura, calcula calado, GM e lastro, atualiza `waterline`, `glue` e `posts` nos arquivos que usam aquele casco e desenha uma prévia. O teste `navios:cascos` lança os 14 no mar, tira a tripulação, dá um empurrão de lado em cada um e confere se voltou a ficar em pé.
