# M8 — balde de madeira, oclusão física e furo de debug

Entrega de 2026-11-19 para NeoForge 1.21.1 / Java 21.

## Uso

- Obtenha com `/give @s sableseas:wooden_bucket`, pela aba do mod ou fabricando com cinco tábuas de qualquer madeira em U: `P P / P P /  P `.
- Clique com o balde de madeira vazio no piso/água alagada. Coleta até 1 célula, aceita qualquer quantidade positiva e troca pelo balde de madeira com água. Procura primeiro perto do bloco apontado e depois perto dos pés, no navio acompanhado pelo jogador ou no compartimento encontrado. A busca local continua limitada a 5×3×5.
- O balde de ferro vazio fica com seu comportamento vanilla; não recolhe água simulada. O balde de madeira não coloca blocos de água vanilla.
- Shift + botão direito despeja a água guardada. O balde de madeira volta a ficar vazio também no criativo. O balde de água vanilla mantém o despejo com Shift e a colocação vanilla sem Shift.
- A nuvem fina fica parada na posição de saída e desaparece suavemente. As lâminas/gotas avançam devagar e caem. O volume autoritativo continua separado das partículas: chão/convés recebe água simulada, interior recebe o FloodGrid e o mar absorve a água.
- `/sableseas flood puncture`: mire uma parede de casco a até **6 blocos**. Exige jogador e permissão 2. Ignora fluidos no raio; não atravessa blocos sólidos. Cria o mesmo dano de impacto, preservando o bloco original. A parede precisa pertencer a um sublevel e separar interior e exterior em uma face horizontal. Repita sobre um furo remendado para reabri-lo. Use Tábuas de Remendo na face desejada para vedar novamente.

## Causas encontradas e mudanças

O recorte em perspectiva da câmera até a borda retirava triângulos de oceano que estavam fora do navio. Uma estrutura fechada também projetava esse recorte para cima do teto. Dois testes do caminho completo de renderização reproduziram ambas as falhas antes da correção. Foi removida essa projeção: caixas finitas da oclusão M7 continuam ativas, e a extensão acima da borda fica somente nas colunas físicas de compartimentos abertos. Colunas com teto não recebem essa extensão. Oceano, espuma e Wakes usam a mesma máscara. Não alterei a matemática de altura das ondas nem os arquivos dos shaders M7/M8.

A coleta antiga passava pelos eventos do balde vanilla, criava um balde de água completo para qualquer quantidade retirada e podia manter o vazio na mão em criativo. O novo item tem seu próprio caminho de uso, inclusive antes da interação com blocos. A quantidade retirada é retornada pelo gerenciador, guardada em `CUSTOM_DATA/SableSeasFloodVolume` e transferida para o campo persistente `FloodVolume` da parcela despejada. Coletar 0,02 transporta 0,02; não vira 1,0. A remoção marca as grades para sincronização/persistência existentes. Isso corrige falhas concretas do código; ainda é necessário confirmar o caso do usuário no jogo.

O despejo anterior lançava a parcela a 1,2 bloco/tick e transportava a textura de névoa junto com as gotas. Agora usa 0,24 bloco/tick, sem somar a velocidade do jogador; a névoa tem velocidade zero e dura 14 ticks. As gotas visuais recebem amortecimento horizontal e gravidade, com os mesmos recortes e bordas suaves existentes. Jatos dos furos não recebem essa imobilização.

O modelo nativo JSON do balde é oco, com fundo, quatro paredes de madeira, duas cintas e alça. A variante com água acrescenta uma superfície com a cor de água do bioma. Foram reutilizadas texturas vanilla nesses modelos; não foi usado Blockbench nesta correção.

## Verificação realizada

- Reprodução: `./gradlew test --tests '*HullViewMaskTest' --no-daemon`: 5 casos, os 2 novos falharam antes da correção. Log: `build/qa/m8-wooden-bucket-reproduction.log`.
- Primeira verificação: `./gradlew compileJava test --no-daemon`: passou. Log: `build/qa/m8-wooden-bucket-verified.log`.
- Verificação final: `./gradlew -I tools/verify-sdv-marine.gradle compileJava test sdvMarineCheck --no-daemon`: passou, **367 testes JUnit**, incluindo volume parcial/conservação, névoa parada, alcance curto, máscaras finitas, exterior preservado, teto, rotação e coordenadas distantes. Log: `build/qa/m8-wooden-bucket-final.log`.
- Checagens GPU existentes do SDV/M7/janela independente passaram no driver AMD, incluindo seleção acima/abaixo do mar, vidro e composição. Isso não equivale a uma validação visual dentro do jogo.
- Modelos: 16/17 elementos, limites numéricos válidos; receita, desbloqueio e traduções em JSON válidos. `git diff --check` passou.

## Reteste manual pendente

1. Reinicie o cliente para carregar as classes novas. Repita a vista externa da estrutura com teto da imagem: o mar na frente das paredes e sobre o teto deve permanecer contínuo. Compare com barco aberto, onda alta e vista de dentro; a água do mar não deve reaparecer no compartimento protegido.
2. Para isolar a coleta de entrada nova, use `/sableseas flood rate 0`, `/sableseas flood fill 0.02` e consulte `/sableseas flood status`. Colete com madeira mirando o piso e depois uma parede alta; confira troca do item e queda do volume. Teste criativo e sobrevivência. Compare com balde de ferro, que não deve recolher o alagamento.
3. Despeje uma coleta parcial de volta em um local seco, sem entradas de onda, e confira que não aparece uma célula cheia artificial. Repita fora do navio, no convés e sobre o mar. Ondas de transbordamento são outra fonte de água e podem dificultar comparar os totais.
4. Observe parado e andando: névoa permanece no ponto emitido; gotas saem lentamente, sem formato de ovo ou balde voador. Gotas e a parcela invisível usam trajetórias aproximadas separadas; a coincidência visual exata do ponto de queda permanece para avaliação no jogo.
5. Mire um bloco de parede do casco, execute o comando de furo, retome `/sableseas flood rate 0.3` e espere a onda alcançar o furo. Verifique decal/jato/volume, remende de um lado, repita para reabrir e confira save/reload e outro jogador. O comando deve recusar ar, terreno comum, piso ou parede sem interior adjacente.

Não foram realizados novos testes no cliente Minecraft, multiplayer ou medições de FPS nesta entrega. A exclusão preexistente de `run/mods/aero_cam_sync-1.4.0.jar` permanece fora do commit.

## Arquivos alterados

- docs/notes/M8_breaches_and_buckets.md
- docs/notes/M8_wooden_bucket_and_occlusion.md
- PROGRESS.md
- src/main/java/com/toin/piratesableseas/client/HullSurfaceMask.java
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java
- src/main/java/com/toin/piratesableseas/client/SableSeasClient.java
- src/main/java/com/toin/piratesableseas/client/WaterSprayRenderer.java
- src/main/java/com/toin/piratesableseas/command/FloodDebugCommand.java
- src/main/java/com/toin/piratesableseas/entity/ThrownWaterEntity.java
- src/main/java/com/toin/piratesableseas/entity/ThrowWaterEvents.java
- src/main/java/com/toin/piratesableseas/flood/BucketPourMath.java
- src/main/java/com/toin/piratesableseas/flood/FloodBucketEvents.java
- src/main/java/com/toin/piratesableseas/flood/FloodBucketMath.java
- src/main/java/com/toin/piratesableseas/flood/ShipFloodManager.java
- src/main/java/com/toin/piratesableseas/flood/SurfaceFloodData.java
- src/main/java/com/toin/piratesableseas/hull/HullCrestMask.java
- src/main/java/com/toin/piratesableseas/hull/HullDamageManager.java
- src/main/java/com/toin/piratesableseas/hull/HullInteriorQuery.java
- src/main/java/com/toin/piratesableseas/hull/HullQuadClip.java
- src/main/java/com/toin/piratesableseas/item/WoodenBucketItem.java
- src/main/java/com/toin/piratesableseas/mixin/client/WakeRendererMixin.java
- src/main/java/com/toin/piratesableseas/registry/ModItems.java
- src/main/java/com/toin/piratesableseas/SableSeasMod.java
- src/main/resources/assets/sableseas/lang/en_us.json
- src/main/resources/assets/sableseas/lang/pt_br.json
- src/main/resources/assets/sableseas/models/item/wooden_bucket.json
- src/main/resources/assets/sableseas/models/item/wooden_water_bucket.json
- src/main/resources/data/sableseas/advancement/recipes/wooden_bucket.json
- src/main/resources/data/sableseas/recipe/wooden_bucket.json
- src/test/java/com/toin/piratesableseas/client/HullViewMaskTest.java
- src/test/java/com/toin/piratesableseas/flood/BucketPourMathTest.java
- src/test/java/com/toin/piratesableseas/flood/FloodBucketMathTest.java
- src/test/java/com/toin/piratesableseas/hull/HullQuadClipTest.java
