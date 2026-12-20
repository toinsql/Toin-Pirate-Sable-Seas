# Navegação experimental do Sable Seas

![Convés de teste com verga, vela, timão, guincho e galinha do vento](NAV-deck.png)

![Editor de corte da bancada de velaria](NAV-loft.png)

## Montar uma embarcação

1. Monte um convés com o Aeronautics. Coloque o timão olhando para a proa. Deixe o leme na popa, dentro da água. Adicione a quilha na linha central, também submersa.
2. Erga um mastro com pelo menos cinco blocos. No topo, coloque a verga olhando na direção da proa. Reserve uma área livre de 5 × 4 abaixo dela. A galinha do vento pode ficar acima da verga.
3. Na bancada de velaria, use a mão vazia para abrir o editor. Escolha um molde ou arraste o mouse na prévia para desenhar um contorno simétrico. Arraste um arquivo PNG ou JPEG local de até 512 × 512 e 1 MiB para importar a estampa. O jogo guarda uma versão RGB de 32 × 32. Salve o molde.
4. Use lã na bancada para cortar. Clique com a vela na verga, no aro ou no estai. A tesoura recupera o item. Um corante muda a cor de fundo. Use uma vela na bancada para copiar o molde.
5. Instale o guincho no convés. Com linha no inventário, clique com a ferramenta de aparelhamento no guincho e depois na verga. Para controlar o ângulo pelo convés, faça o mesmo com o cunho.
6. Após montar o navio no Sable, selecione novamente o guincho com a ferramenta. O vínculo da ferramenta usa a posição do bloco. O cabo usa a distância relativa ao suporte.

## Comandos

| Ação | Resultado |
| --- | --- |
| Mão vazia na verga ou no guincho | Alterna 100%, 67%, 33%, recolhida |
| Graveto na verga ou guincho, ou mão no cunho | Gira a vela em passos de 15° |
| Tesoura no guincho ou cunho | Corta o vínculo |
| Ferramenta no ar, a bordo | Alterna a abertura do guincho selecionado |
| Scroll com a ferramenta a bordo | Abre ou recolhe em passos menores |
| Shift e scroll | Ajusta o ângulo em passos de 5° |
| Sinal de redstone no guincho | A mudança do sinal de 0 a 15 seleciona a abertura de 0 a 100% |
| Eixo do Create alinhado na traseira do guincho ou timão | O sentido e a velocidade do eixo controlam o mecanismo |
| Clique nos lados ou centro do timão | Vira ou centraliza o leme |
| Clique na galinha | Mostra a velocidade do vento |
| Remendo de vela no aparelho | Recupera um nível de dano |
| Kit de reparo naval no aparelho | Após cinco minutos sem impactos, repõe até 15 blocos de tábuas, troncos ou ferro com itens do inventário |
| Extensor no aparelho | Acrescenta cinco minutos de reconstrução, até seis vezes |

Para vedar perfurações use as tábuas de remendo do M8. Retire a água acumulada com o balde de madeira.

Use a escada de corda como bloco escalável junto ao mastro. O cabo entre o guincho e a verga tem curvatura visual dependente da pressão. A simulação do tecido roda no cliente. O servidor determina a área exposta, o efeito da sombra de outras velas, a força de avanço, o torque e o desgaste. Em rajadas persistentes, reduza a área para proteger o pano.

Na configuração do servidor, `navigation.sailImages` permite bloquear novos envios de estampas pela bancada. A imagem é visível para jogadores que recebem o estado da vela. Não use imagens privadas. Não há carregamento remoto de imagens.

## Limites da versão experimental

- O editor tem quatro moldes e contorno livre simétrico, fundo tingível e uma estampa compartilhada entre as faces. Faltam pintura por pincel, bandeiras, URL, recortes assimétricos e prévia tridimensional no editor.
- As peças usam modelos próprios com texturas do jogo. Faltam variantes de madeira, ferragens completas, acabamento de áudio e a revisão final de arte. A direção do leme afeta as forças, mas a lâmina ainda usa modelo estático.
- O cabo usa um vínculo direto com a verga. Não há roldanas intermediárias, ruptura por tração nem colisão física de cordas. A escada é escalável separadamente. A ferramenta seleciona um guincho por vez.
- O dano no pano usa a interseção com o plano do recorte. O desgaste reduz a área de forma global. Os furos visuais ainda não seguem o ponto de impacto. Explosões no mastro incapacitam as vergas alinhadas acima dele.
- A reconstrução abrange perdas simples por explosão, pagas com o inventário do operador. Não há restauração de máquinas, itens de baús ou inventário de entidades de bloco. Os projéteis usam o fluxo de dano e alagamento do M8. O M19, o alerta por integridade e o balanceamento de naufrágio continuam pendentes.
- Os efeitos do leme, da âncora, da carga, do giro do navio e da água em condições extremas precisam de travessias controladas. Faltam testes com tripulação, SDV e medição de tempos de quadro com frotas.

## QA reproduzível

Com JDK 21, execute separadamente `./gradlew -I tools/verify-navigation.gradle runNavigationTest` e `./gradlew -I tools/verify-navigation.gradle runNavigationGallery`. A galeria cria um mundo no diretório de build e captura o convés e a bancada. Execute `./gradlew test build` sem o script de teste para obter o artefato normal.
