# Sable Seas 0.4.0 · mapa do código e pedidos reservados

23/12/2026 · `codex/m8-flooding` · referência `709eb78` · [Plano para revisão](CASCO_PLANO.md)

O Sable Seas transforma o mar em parte da navegação. A crista que o jogador vê pode erguer a proa, passar pela borda e deixar água no porão. A tripulação controla pano, leme e âncora, sofre avarias e precisa tirar a água mesmo depois de vedar o rombo. Sable move a construção como corpo rígido. Create e Aeronautics fornecem mecanismos que convivem com essa simulação. O próximo passo é fazer a própria construção decidir quanto peso o mar consegue sustentar.

## Alcance da leitura

Inventário estático de todos os 231 Java de produção e 91 de teste em `src`, com leitura dirigida dos caminhos abaixo, registros, referências entre pacotes, recursos e notas de integração. Inclui os dois programas Main no inventário. Não é revisão linha a linha nem prova de comportamento em jogo. Fontes descompiladas externas servem de referência de integração. Não fazem parte da contagem. Plataforma conferida em [gradle.properties](../../gradle.properties), Minecraft 1.21.1, NeoForge 21.1.244, Java 21. [Raiz do código](../../src/main/java/com/toin/piratesableseas/) · [Testes](../../src/test/java/com/toin/piratesableseas/).

| Caminho | O que já existe | Consequência para o projeto |
|---|---|---|
| SableSeasMod, SableSeasConfig, registry, network, command | Registros, configurações cliente/comum/servidor, eventos, comandos e mensagens de sincronização | O servidor decide física, dano e permissões. O cliente interpola. Reutilizar a inspeção e sincronizar deltas. |
| ocean | RegionalSea, OceanEnvironment, GerstnerOcean, correntes, costa, classificação de lagos e espuma | Consultar a onda incidente onde há água. Respeitar cache, limites de chunks e água calma. |
| client e mixin/client | OceanRenderer, LevelWaveMixin, malhas, máscaras, visão marinha, janelas, Iris/SDV, esteiras, espuma, sons e partículas | A crista deformada junto ao casco é visual. Mantê-la fora da força e da entrada de água. Verificar dentro e fora do porão. |
| mixin | Jogadores, barcos, entidades, estados de fluido, edições, colisões, canhões, rolamento e cordas | Não aplicar a um passageiro ou barco vanilla o suporte calculado para o navio. |
| compat/aeronautics | SableSubLevelHandler, HullCollisionCallback | Existe um segundo cálculo em AeronauticsHydrodynamicsHandler usado pelo Main de demonstração. Seus valores SI não estabelecem as unidades do caminho ativo. |
| hull | HullInteriorManager/Map/Query, transformações, vidro, recorte, HullDamageManager/Data e BreachMath | A máscara inclui bordas sólidas. Contá-la junto com todos os blocos em duplicidade inflaria o volume. |
| flood, item, entity | FloodGrid, ShipFloodManager, FloodSavedData, água superficial, balde, lançamento e impacto | Conservar volume e ponto de aplicação. Água superficial transferida para o porão sai da origem. |
| navigation | Navigation, RigEntity, RunningRigging, SailingMath, RudderDrive, DeckWheel, NavalCombat, bancada, pintura, pano, cabos e Ponder | A assistência de velocidade pode esconder diferenças de resistência. Comparar primeiro com reboque controlado. |
| anchor e Steel Rope | Cabrestante, cabeça destacável, guias, tensão, impacto, animação e rede | Tensão pelo ponto de amarração. Não incluir cabeça destacada no volume e na massa do casco. |
| Recursos e testes | Modelos, idiomas, receitas, áudio, shaders, mixins e testes de geometria, alagamento, navegação, renderização e rede | Aproveitar SailingDraftTest, HullInteriorMapTest, HullPartialShapeTest, FloodBuoyancyMathTest, RigPhysicsTest e os ensaios de [NAV](NAV.md). Teste matemático não comprova a integração física. |

## Por que revisar a flutuação agora

- [SableSubLevelHandler](../../src/main/java/com/toin/piratesableseas/compat/aeronautics/SableSubLevelHandler.java) limita o ciclo ao Overworld perto da linha 280 e consulta ShipFloodManager antes das forças. Nas linhas 1820 e 1923, área, altura e massa estimam o calado. Duas construções com os mesmos limites externos e massa podem ter interiores e linhas d’água muito diferentes.
- Nas linhas 684–724, peso multiplicado pela fração de contato entra no suporte, junto com reserva, sustentação retida e auxílio para afundar. Mais adiante há alinhamento à onda e amortecimento. Acrescentar um segundo empuxo completo falsearia o teste. A superfície de alagamento já distingue onda ativa de água vanilla, mas isso não resolve lava.
- [Navigation](../../src/main/java/com/toin/piratesableseas/navigation/Navigation.java) transforma coordenadas locais, lê o vento regional, calcula exposição e pressão, reparte aceleração por vela e aplica força com limite de 5,6. A quilha consulta a superfície de água. A velocidade assistida, a deriva e o leme precisam ser medidos juntos. Preservar a decisão de evitar arfagem artificial pela altura da verga.
- No ambiente local há Sable 2.0.5 e Aeronautics 1.3.2. Na referência descompilada, WoodenPropellerBlockEntity deriva de BasePropellerBlockEntity e configura tração, fluxo de ar e raio. Serve para estudar eixo, direção e montagem. Falta verificar o que o binário carregado aplica dentro de cada fluido.
- O índice antigo menciona uma conciliação do cabrestante com outra branch. A árvore atual já contém animação, câmera e mensagens. Comparar diferenças antes de transplantar código.

## Pedidos guardados, sem implementação

### 1 · Chegada ao timão e ao cabrestante da âncora

Adaptar as caminhadas ao estilo Cinematic Interactions, inclusive barras pretas animadas, transição de câmera, passos, giro de tronco e encaixe das mãos. Conferir a referência e a eventual API do modpack antes de escolher integração. Não identifiquei JAR com “cinem” no nome em run/mods. Compatibilidade direta continua por verificar.

Partir de WheelControl, WheelArms, WheelGrip, CapstanAnimation, CapstanPlayerAnimation, CapstanCameraMixin e mensagens do cabrestante. Reservar o posto no servidor, aproximar em coordenadas do convés móvel, cancelar se a passagem fechar. Testar dois operadores, primeira e terceira pessoa, observador e latência. Devolver câmera, barras, FOV, movimento e mãos ao sair, morrer, desmontar, perder conexão ou quebrar o posto. Manter A/D e os limites do timão após o encaixe.

### 2 · Guincho da vela

Reprojetar o **sail_winch** com tambor, cabo e pega legíveis e interação inspirada em Sea of Thieves. Caminhar até o guincho, firmar os pés, mirar a vela vinculada e travar a visão em relação ao navio. **Segurar W recolhe, segurar S abre, soltar mantém a abertura.** Usar ações remapeáveis. As duas juntas param. Sincronizar o movimento alternado das mãos, ombros, inclinação do tronco, tambor, som e pano com a distância de cabo percorrida. Inverter sem salto. Se houver várias velas, indicar o alvo ou grupo antes de assumir o posto.

Hoje Navigation avança uma unidade por tick na escala 0–60 e sincroniza a cada quatro unidades ou no destino. CanvasMesh limita a aproximação a 0,013 por passo interno. Verificar os dois relógios, a entrada de SheetInput e o alvo em RigEntity. Proposta para ensaio futuro de curso completo em 1,5–2 s contra os 3 s nominais do servidor atual a 20 TPS. Interpolar por tempo, reconciliar com o servidor e parar no limite. Medir a 30/60/144 FPS e com atraso. Preservar conexões, ferramenta, salvamentos, pintura, dano e atualizar NavigationPonder e textos.

### 3 · Destruição, rombo e reparo

Melhorar a leitura do impacto e a evolução local da avaria. Depois do casco, discutir uma sequência de dano superficial, perfuração com vazão por profundidade e reabertura por novo golpe. Separar colisão contínua de novo impacto. Conferir canhões, materiais, faces internas e externas, edição e persistência. Não decidir agora se haverá perda física de blocos.

Em HullDamageRenderer, desenhar o rombo em grade vanilla de 16 pixels por bloco, com contorno quebrado, miolo escuro e lascas alinhadas ao material. Evitar esticar pixels em faces parciais. Usar **uma tábua por remendo**, atualizar fonte Blockbench, modelo, item e HullRepairAssetsTest. Rotacionar no plano da face. Sortear no servidor entre ângulos que ainda cobrem o furo, excluindo o anterior naquele ponto. Persistir e sincronizar o índice da colocação, inclusive ao reabrir. Uma semente só por posição repetiria a rotação. Conferir em dois clientes e após recarregar. Preservar o fechamento por face e a água já acumulada.
