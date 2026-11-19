# M8 — furos, remendos e água lançada pelo balde

Implementação de 2026-11-19, NeoForge 1.21.1 / Java 21.

Atualização: coleta agora é exclusiva do **balde de madeira**, preservando volumes parciais; a névoa do despejo fica parada e a água avança devagar. O comando de furo e a correção do recorte externo estão em [M8_wooden_bucket_and_occlusion.md](M8_wooden_bucket_and_occlusion.md). As instruções históricas abaixo sobre balde vazio referem-se agora ao de madeira.

O furo e o remendo agora usam a matriz com que o Sable desenha o casco e ficam ancorados na face do bloco. Cada furo ativo tem um jato curvo e contínuo, com a textura de pressão animada ao longo da água. Confira em movimento, de dentro e de fora, primeiro com o furo submerso e depois com o remendo aplicado. Em multiplayer, atualize o mod no servidor e nos clientes para usar o pacote de pressão.

Nesta correção, `compileJava test sdvMarineCheck` passou com 369 testes e o servidor dedicado de QA iniciou e se conectou ao subsistema físico do Sable. O teste de servidor foi encerrado após a inicialização. A confirmação visual no cliente continua pendente.

O jato agora termina no primeiro contato com o piso ou com a superfície interpolada do alagamento. O impacto espalha gotículas curtas e forma ondulações quando cai na água. Uma abertura já submersa por dentro deixa de mostrar o jato no ar e o respingo, enquanto a entrada de água continua seguindo a simulação do servidor. O furo e a tábua são desenhados antes da água. O respingo é desenhado depois da superfície, com teste de profundidade. A opacidade máxima do alagamento passou de 80% para 64% para dar mais contraste aos detalhes encobertos.

O movimento normal em água é ativado a partir do nível de alagamento `0.4` na célula dos pés, mesmo com a célula de cima vazia. Uma lâmina mais rasa continua com a desaceleração leve. Para retestar, alterne `/sableseas flood fill 0.39` e `/sableseas flood fill 0.4`, em um piso plano, e compare a caminhada. Para o visual, mire um furo submerso pelo mar e observe o jato no piso seco, na água abaixo do furo e com a água acima dele. Em seguida aplique um remendo e observe de cima, através do alagamento.

## Como usar

- Shift + botão direito com balde de água lança um jato com os materiais personalizados de lâminas/gotas e névoa dos impactos de ondas. O balde não aparece voando. Sem Shift, continua a colocação vanilla de água.
- O lançamento transporta uma parcela de até 1 célula de água. Ao atingir o interior classificado do navio, entra no FloodGrid existente. Ao atingir terra ou um convés fora do compartimento, vira uma poça simulada, que desce e se espalha somente para células vizinhas. Não cria blocos de água vanilla. Ao atingir água, a parcela é descartada.
- A poça pode ser recolhida com o balde vazio mesmo tendo menos de 1 célula, como o alagamento anterior. Água solta do convés que chega a uma célula do compartimento é transferida para o FloodGrid, sem duplicação de volume.
- Impactos sólidos do Sable e projéteis podem deixar um bloco do casco furado, dependendo da força e da resistência do material. O bloco original e sua entidade de bloco são preservados; o dano é um estado persistente associado ao bloco, não uma substituição de todos os BlockStates vanilla.
- O furo aparece em duas faces horizontais opostas: exterior e interior. É um decal de dano, sem abrir passagem para entidades ou retirar a oclusão do casco. A entrada de água é calculada separadamente.
- Faça **Tábuas de Remendo** com **três blocos de tábuas de qualquer madeira na diagonal**. Madeiras diferentes podem ser misturadas. A receita produz um item de reparo.
- Clique com o item na face furada. Consome um item fora do criativo e coloca a peça fina só naquela face. Um remendo veda o vazamento; a outra face mantém o aspecto furado até ser remendada também. Não são colocadas duas peças automaticamente.
- Gotas dos baldes ficam brevemente na superfície atingida antes de desaparecer. As poças têm persistência independente desses efeitos visuais temporários.

## Implementação

`HullDamageData` guarda posição no plot, UUID do navio, face externa, identificação do bloco original e bits de reparo por face. Furo e remendos sobrevivem a save/reload. Quebrar/substituir o bloco remove o estado. Os limites são 4096 danos e 4096 células de água solta por dimensão.

O callback novo é fornecido somente para blocos sólidos sem callback especial anterior. Mantém a resposta física original (`CollisionResult.NONE`) e não substitui callbacks de vidro/frágeis, explosivos ou máquinas. As alterações de dano são encaminhadas à thread do servidor. Apenas o bloco que recebe o contato é marcado; não há explosão artificial de dano em área.

A resistência inicial é `3 + 2.5 * dureza + 1.5 * sqrt(resistência a explosão)`. Há furo quando `abs(velocidade) * fatorDoImpacto` atinge esse valor. Blocos indestrutíveis são excluídos. No contato sólido, o material do outro bloco modula o fator. Para projéteis: tridente 0.9, flecha 0.35, projéteis leves de item 0.025; outros usam seu tamanho, limitado a 0.25–2. Velocidade de projétil é convertida de blocos/tick para blocos/segundo. Esses valores são um primeiro balanceamento, não uma calibração física de resistência estrutural.

Cada seis ticks, um furo não vedado amostra o mar no lado de fora, com a pose lógica do navio e o mesmo sampler hidrodinâmico de antes. Só há entrada quando a superfície está acima do ponto amostrado. O volume por pulso é `floodRate * sqrt(clamp(head, 0, 4)) * 0.12`, limitado à capacidade da célula interior adjacente. O alagamento daí em diante usa assentamento, espalhamento, peso, save e sincronização existentes. Maré/onda seca não injeta água. Não altera a matemática das ondas nem os shaders M7/M8.

`SurfaceFloodGrid` conserva o volume fora de absorção por água/remoção por terreno, usando assentamento para baixo e equalização horizontal por buffer secundário. Não carrega chunks para seguir água. `SurfaceFloodData` salva níveis como float para não perder películas muito pequenas por quantização; envia snapshots limitados a cada quatro ticks somente quando mudam, além do login/troca de dimensão. Renderização segue a pose do navio quando a célula pertence a um plot. Água solta só passa a contribuir para o peso existente quando entra no FloodGrid do compartimento; a consulta de nado/câmera existente continua ligada ao compartimento.

`HullDamageRenderer` começa no pivô interpolado do Sable e desloca até o bloco antes de emitir os vértices. Para furo e remendo, escolhe uma face da forma do bloco e descarrega os seus lotes no mesmo estágio de renderização. O cliente recebe pressão do servidor enquanto entra água pelo furo, interpola as mudanças e desenha um único jato que afina e curva para baixo. A textura desliza no sentido do fluxo. O jato se limita pela primeira colisão do seu eixo com o casco. Quando a pressão para de chegar, o cliente mantém o último valor por até 12 ticks contados desde a amostra, depois dissipa o jato em 6 ticks. Remendar qualquer lado encerra o desenho assim que a atualização de dano é recebida.

`WaterSprayRenderer` usa os recortes dos impactos grandes para o balde, com colisão e resíduos de aproximadamente dois segundos. Limita a 384 gotas e 96 blocos de distância. A parcela física do balde é uma entidade invisível e autoritativa. A pressão do furo é enviada a jogadores em até 128 blocos.

Os snapshots de dano são enviados quando há alterações (até a cada quatro ticks) e a novos jogadores; reparos não dependem de alteração do BlockState. O cache de dano, poças e gotas é limpo na saída/troca de mundo.

## Modelo e texturas

- `docs/models/repair_plank.bbmodel`: criado no Blockbench Desktop pelo MCP de Jason J. Gardner, com Computer Use para inspecionar a interface e conferir o resultado. Duas tábuas, travessa e quatro pregos; sete elementos. O plugin já estava instalado (1.10.1); a cópia solicitada foi baixada para `build/qa/hull-breaches/blockbench-mcp.js`. Não foi necessário reinstalar nem modificar a configuração global do Codex. Projeto e modelo foram exportados pelo plugin.
- `assets/sableseas/models/item/repair_plank.json`: geometria exportada e adaptada para 1.21.1, com referências vanilla de madeira/metal e transformações de exibição do item. Não contém o cabeçalho 26.3 do formato padrão atual do Blockbench.
- `assets/sableseas/textures/environment/hull_leak_spray_v1.png`: máscara original de densidade de água pressurizada, preto e branco. O renderizador espelha um recorte para gerar a textura contínua que percorre o jato.
- `assets/sableseas/textures/environment/hull_puncture_v1.png`: novo decal original com centro escuro e perímetro transparente. Tingido conforme madeira/outros materiais.

As duas imagens foram geradas pelo imagegen integrado. Os PNGs anteriores de espuma/espirros não foram substituídos. Repositório do plugin: https://github.com/jasonjgardner/blockbench-mcp-plugin

Prompts finais usados:

```text
Create one production GAME VFX MATERIAL TEXTURE, square, strictly front-on flat 2D density map, monochrome WHITE water on pure BLACK background. This is a reusable close-up of a pressure jet of water escaping a small puncture in a ship hull: tightly clustered bright atomized microdroplets and denser irregular torn liquid streaks in the centre, breaking into scattered separate fine droplets toward all edges. Fill the central 75 percent with interesting detailed organic material, black empty border of at least 10 percent on every side, smoothly thinning to black. No scene, no ship, no hole, no ocean, no splash silhouette, no complete distant impact, no perspective, no rectangular crop edges, no text. High-resolution physically plausible spray morphology, like magnified clustered perfume spray mixed with thin liquid ligaments. This is an alpha density material to tint and cut into irregular patches in a renderer, not an illustration. Make it visibly different from foamy ocean lace.

One square game damage DECAL TEXTURE with actual transparent background. Strictly flat front-facing orthographic material, no scene, no wall square, no perspective, no text. A small irregular hull PUNCTURE: dark nearly black central jagged oval opening, surrounded by a thin edge of neutral grey chipped splinters and cracks radiating a little outward. The central dark hole occupies about 35% of the square, total damage including sparse cracks occupies central 65%; outer 15% of every image edge is completely transparent. Soft irregular alpha transitions outside, no rectangular boundaries. Desaturated monochrome so renderer can tint to wood/stone/metal; do not draw brown wood planks, no complete panel, no rounded bullet target, no water. Realistic close-up material relief with neutral illumination, crisp convincing ragged fractured edges. This will be a transparent overlay on an existing ship hull block face, not a standalone illustration.
```

## Verificação realizada

- `./gradlew compileJava test --no-daemon`: passou, **365 testes**, incluindo conservação/assentamento/espalhamento, absorção pelo mar, chunks indisponíveis, resistência por impacto/material, reparo independente, NBT, codecs e arquivos de arte/modelo/receita. Log final: `build/qa/hull-breaches/final.log`.
- A prévia do remendo foi inspecionada na janela do Blockbench. Os testes verificam transparência dos cantos e centro escuro do decal.
- Servidor dedicado isolado em `build/qa/hull-breaches/server`, porta local 25579: chegou a `Done` e registrou `Successfully linked to Sable SubLevel physics subsystem`. Depois foi encerrado; não usou o mundo do jogador. Log: `build/qa/hull-breaches/server/logs/latest.log`.
- Esse teste revelou dependências de cliente preexistentes que impediam o servidor de iniciar/conectar ao Sable. Rotinas gráficas dos comandos e da compatibilidade foram marcadas como cliente; o acesso opcional ao Minecraft em Gerstner ficou em um holder separado; a busca do container do servidor agora usa assinatura exata com MethodHandle, evitando resolver o overload ClientLevel da biblioteca. A fórmula das ondas não mudou.
- Nenhuma colisão manual com um navio, comparação visual no Minecraft, sessão multiplayer ou medição de FPS foi realizada nesta alteração. A inicialização do servidor não comprova sozinha a detecção de um impacto em movimento.

## Feedback a testar no jogo

1. Reiniciar o cliente; lançar água com Shift + botão direito para terra, para dentro do navio e para o mar. Confirmar que a água do chão se espalha, pode ser recolhida e não vira uma fonte vanilla. Sem Shift, a água vanilla deve continuar sendo colocada normalmente.
2. Conferir água/gotas em convés móvel, inclinação e piso com lajes; procurar deslocamento de posição, sobreposição com o alagamento existente e bordas retangulares nos efeitos.
3. Atingir uma parede de madeira com flecha/tridente e fazer um contato sólido forte com o navio. Só o bloco atingido deve ganhar dano; comparar com metal e com um impacto leve.
4. Conferir o decal nas duas faces horizontais do mesmo bloco e o jato entrando pelo lado interior quando passa água do lado externo. O mar deve continuar ocluído pelo casco.
5. Fabricar o item com três madeiras na diagonal. Reparar somente o lado interno: parar o vazamento, mostrar madeira somente ali e manter o dano externo. Repetir pelo lado externo, depois reparar ambos. No criativo, não consumir o item; num bloco intacto, não gastar material.
6. Salvar/sair/recarregar: preservar dano, cada remendo e volume de água. Quebrar o bloco danificado e colocar outro não deve deixar decal ou reparo flutuando.
7. Segundo jogador entrar depois da pancada/reparo e trocar de dimensão: conferir os mesmos furos, remendos, jatos e níveis de alagamento. Comparar shaders ligados/desligados, iluminação noturna e recarga F3+T.

O balanceamento dos impactos, aparência dos efeitos em movimento e integração de colisões Sable em cascos complexos precisam desse feedback antes de ampliar a mecânica.

## Arquivos alterados nesta entrega

- docs/models/repair_plank.bbmodel
- docs/notes/M8_breaches_and_buckets.md
- PROGRESS.md
- src/main/java/com/toin/piratesableseas/client/HullDamageRenderer.java
- src/main/java/com/toin/piratesableseas/client/SableSeasClient.java
- src/main/java/com/toin/piratesableseas/client/SurfaceFloodRenderer.java
- src/main/java/com/toin/piratesableseas/client/WaterSprayRenderer.java
- src/main/java/com/toin/piratesableseas/client/WaveImpactRenderer.java
- src/main/java/com/toin/piratesableseas/command/WaveCommands.java
- src/main/java/com/toin/piratesableseas/compat/aeronautics/HullCollisionCallback.java
- src/main/java/com/toin/piratesableseas/compat/aeronautics/SableSubLevelHandler.java
- src/main/java/com/toin/piratesableseas/entity/ThrownWaterEntity.java
- src/main/java/com/toin/piratesableseas/entity/ThrowWaterEvents.java
- src/main/java/com/toin/piratesableseas/flood/FloodBucketEvents.java
- src/main/java/com/toin/piratesableseas/flood/ShipFloodManager.java
- src/main/java/com/toin/piratesableseas/flood/SurfaceFloodData.java
- src/main/java/com/toin/piratesableseas/flood/SurfaceFloodGrid.java
- src/main/java/com/toin/piratesableseas/hull/BreachMath.java
- src/main/java/com/toin/piratesableseas/hull/HullDamageData.java
- src/main/java/com/toin/piratesableseas/hull/HullDamageManager.java
- src/main/java/com/toin/piratesableseas/mixin/HullCollisionMixin.java
- src/main/java/com/toin/piratesableseas/network/HullDamagePayload.java
- src/main/java/com/toin/piratesableseas/network/SurfaceFloodPayload.java
- src/main/java/com/toin/piratesableseas/network/WaterSprayPayload.java
- src/main/java/com/toin/piratesableseas/ocean/GerstnerOcean.java
- src/main/java/com/toin/piratesableseas/registry/ModItems.java
- src/main/java/com/toin/piratesableseas/SableSeasMod.java
- src/main/resources/assets/sableseas/lang/en_us.json
- src/main/resources/assets/sableseas/lang/pt_br.json
- src/main/resources/assets/sableseas/models/item/repair_plank.json
- src/main/resources/assets/sableseas/textures/environment/hull_leak_spray_v1.png
- src/main/resources/assets/sableseas/textures/environment/hull_puncture_v1.png
- src/main/resources/data/sableseas/advancement/recipes/repair_plank.json
- src/main/resources/data/sableseas/recipe/repair_plank.json
- src/main/resources/sableseas.mixins.json
- src/test/java/com/toin/piratesableseas/flood/SurfaceFloodDataTest.java
- src/test/java/com/toin/piratesableseas/flood/SurfaceFloodGridTest.java
- src/test/java/com/toin/piratesableseas/hull/BreachMathTest.java
- src/test/java/com/toin/piratesableseas/hull/HullDamageDataTest.java
- src/test/java/com/toin/piratesableseas/hull/HullRepairAssetsTest.java
