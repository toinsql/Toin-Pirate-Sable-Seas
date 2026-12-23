# Oficina naval · como construir e corrigir um casco

[Plano para revisão](CASCO_PLANO.md) · 23/12/2026 · Projetos de referência para o futuro manual. As contas usam unidades fictícias. Na 0.4.0 ainda vale a física anterior.

## O primeiro barco

Comece pela lancha de carga abaixo. Aprenda primeiro onde fica a linha d’água, depois afine a proa. Um casco perfeito para transportar minério pode ser uma escolha ruim para perseguir outro barco.

1. Marque uma linha central da popa à proa. Use-a como guia para manter os dois lados simétricos. Construa o fundo de 11 × 7 blocos.
2. Suba três anéis sobre o fundo. Feche as pontas. Deixe o meio oco e o topo aberto. Não conte diagonais que só se tocam por uma quina como uma parede contínua.
3. Monte a carga mais pesada perto do fundo e do meio. Deixe acesso ao porão para retirar água. Acrescente divisórias depois de medir o barco vazio.
4. Instale o leme atrás, livre para girar. Distribua a propulsão em torno do eixo central. No projeto a vela, reserve passagem do guincho à verga e espaço de operação no convés.
5. Compare a altura da água nas quatro extremidades antes de sair. Se a popa afundar, mova carga à frente. Se adernar, redistribua para o outro lado. Embarque a tripulação e confira de novo.

### Planta A · balsa de ensaio

Cada caractere é um bloco. As linhas vão da popa à proa. # é material e . é vazio. O fundo é a camada y=0. Copie a direita em y=1, 2 e 3. O convés, os equipamentos e a tripulação ficam fora das contagens geométricas abaixo.

```text
fundo     cada anel       corte transversal central
#######   #######         y=3  #.....#   borda
#######   #.....#         y=2  #.....#
#######   #.....#         y=1  #.....#   porão
#######   #.....#         y=0  #######   fundo
#######   #.....#
#######   #.....#
#######   #.....#
#######   #.....#
#######   #.....#
#######   #.....#
#######   #######
```

São 77 blocos no fundo e 32 por anel. Total de 173 sólidos e 135 células internas. Até a borda, 308 unidades de volume externo. Com água de densidade 1, massa total de 154 e casco nivelado, o calado é 154/77 = **2 blocos**. Sobram 2 até a borda. Acrescentar 38,5 de carga centrada aumenta o calado em meio bloco. Com meta didática de 1 bloco livre, o limite estático é 231 de massa, restando 77 sobre a condição inicial. É uma margem para testar, sem garantia em ondas.

**Faça o ensaio do mastro.** Com calado 2, o centro de empuxo está 1 bloco acima da base. O raio metacêntrico transversal é 7²/(12 × 2) ≈ 2,04. Se o centro de gravidade estiver a 1,5, GM ≈ +1,54. Movendo a mesma massa para cima até o centro chegar a 3,5, GM ≈ −0,46. O calado inicial é igual, mas uma inclinação pequena tende a crescer no segundo caso. Desça máquinas antes de alargar todo o navio.

### Planta B · proa afinada

Mantenha as primeiras sete linhas da planta A. Nas últimas quatro linhas, substitua fundo e anéis pelos trechos abaixo. O sinal de menos marca o exterior. As paredes dobram para dentro antes de cada redução de largura.

```text
fundo     cada anel
#######   ##...##
-#####-   -#...#-
-#####-   -##.##-
--###--   --###--
```

A área passa a 69. Verifique a continuidade pelas faces na transição. Para 154 unidades de massa e trim nulo, o calado médio passa a 2,23. A proa agora sustenta menos peso. Reposicione a carga para alinhar o centro de gravidade longitudinal com o novo centro de empuxo. Meça a força de reboque com a mesma carga total e velocidade. A entrada mais gradual pode compensar o aumento de calado. Um bico decorativo acima da água não deve ganhar velocidade.

### Planta C · dois flutuadores

Construa duas caixas externas de 11 × 3 × 4 como na planta A, cada uma com porão 9 × 1 × 3. Separe por três blocos vazios. Ligue pelos topos com travessas acima da água. Corte no meio abaixo das travessas, três camadas de `#.#---#.#` sobre `###---###`. O vão alaga livremente. Área útil 66, e não os 99 da caixa envolvente. A massa 154 dá calado 2,33, se a estrutura permitir esse peso total. Afastar os flutuadores aumenta o braço de recuperação inicial. Perfurar um deles pode criar forte assimetria. Compare um e dois porões avariados com a mesma quantidade total de água.

### Planta D · cargueiro de obsidiana

Use a planta A como padrão de construção e amplie para 21 × 11. Sobre o fundo de 231, faça cinco anéis de 60. São 531 blocos de casca, 855 vazios e 1.386 de volume externo. Reserve alojamento vedado na popa para o eixo, com a hélice fora e abaixo da linha d’água. Não abra uma passagem de ar por onde o fluido possa entrar.

| Experimento fictício | Cálculo | Resultado esperado |
|---|---|---|
| Caixa A de obsidiana maciça por bloco de parede, massa 2,4 por bloco | 173 × 2,4 = 415,2 | Mesmo oca, excede 308 na água |
| Caixa D do mesmo material, com 60 de equipamentos e carga | 531 × 2,4 + 60 = 1.334,4 | Na água, calado 5,78. Restam só 0,22 de borda |
| D com placas mais leves, massa ilustrativa de 1,8 por bloco e os mesmos 60 | 1.015,8 / 231 | Na água, calado 4,40. Restam 1,60 |
| D pesada na lava fictícia de densidade 1,6, com hélice válida entre os equipamentos | 1.334,4 / (231 × 1,6) | Calado 3,61. Conferir se as pás continuam imersas |
| D preenchida inteiramente de obsidiana | 1.386 × 2,4 > 1.386 × 1,6 | Afunda até na lava |

Os valores representam hipóteses separadas de massa e densidade. A placa ocupa uma célula vedada com estrutura oca própria. A viabilidade real depende da massa reconhecida pelo Sable. Recalcular depois de trocar uma peça pelo eixo, instalar reforços e medir a tripulação. Se a massa real inviabilizar D, dimensionar a placa e repetir os ensaios antes de publicar uma receita.

## O que observar na viagem

| Sintoma | Primeira alteração a comparar |
|---|---|
| Balança muito e demora a voltar | Descer peso, aumentar a largura na linha d’água ou separar flutuadores |
| Volta com tranco | Rever a concentração de peso muito baixo e a largura. Conferir o amortecimento no ensaio |
| Navega reto, mas a proa enterra | Tirar peso da frente, aumentar volume à vante e levantar a borda baixa |
| Pega água mesmo com paredes inteiras | Procurar o ponto mais baixo de entrada, aliviar a carga e subir a borda nesse trecho |
| Água corre de um lado ao outro | Dividir longitudinalmente o porão, verificar entradas e esgotar os dois lados |
| Um único furo inunda todo o comprimento | Acrescentar anteparas transversais contínuas com acesso por cima |
| É estável, mas perde velocidade | Afinar a entrada submersa, reduzir área molhada desnecessária e conferir se a hélice pega ar |
| A hélice gira sem avanço | Verificar imersão real, rotação, espaço das pás, potência disponível e indicação de falha térmica |

O futuro manual deve mostrar o antes e o depois de cada alteração com a mesma carga, régua de calado e setas para os centros de massa e empuxo. Estes desenhos são para Minecraft.
