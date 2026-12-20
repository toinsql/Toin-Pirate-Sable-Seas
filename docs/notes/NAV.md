# Navegação experimental do Sable Seas

![Convés de teste com verga, vela, timão, guincho e galinha do vento](NAV-deck.png)

![Editor de corte da bancada de velaria](NAV-loft.png)

## Montar uma embarcação

1. Monte um convés com o Aeronautics. Coloque o timão olhando para a proa. Deixe o leme na popa, dentro da água. Adicione a quilha na linha central, também submersa.
2. Olhando para a proa, instale a verga no mastro ou um bloco à frente dele. Para uma vela de 5 × 4, use uma coluna de cinco blocos incluindo a base, coloque o centro da verga à frente do topo e prolongue dois blocos para cada lado. Deixe quatro fileiras livres sob a verga. Com a ferramenta na verga vazia, confira as medidas. Vale o braço mais curto, então 1 + 1 + 3 só comporta uma vela de largura 3. A verificação considera o recorte na posição neutra.
3. Abra a bancada com a mão vazia. Escolha o tecido, as dimensões de 2 a 12 e o corte. Para um contorno livre, desenhe as duas bordas. Em **Estampa**, escolha a face e pinte com o botão esquerdo. O direito apaga. Para copiar uma bandeira, segure-a na mão secundária. Também é possível arrastar um PNG ou JPEG local de até 512 × 512 e 1 MiB. Cada face recebe uma versão RGB de 32 × 32. Confira a abertura na aba **3D** e salve.
4. Use a quantidade indicada de lã na bancada. Coloque a vela no centro da verga. A tesoura recupera a vela, o corante tinge o fundo e a vela na bancada copia o molde. A medição de espaço se aplica às novas instalações em vergas. Aros, estais, retrancas e velas antigas continuam compatíveis.
5. Com linha no inventário, clique com a ferramenta no guincho, em até seis moitões na ordem de passagem e na verga com vela. Cada circuito consome uma linha. Selecione outra vez o guincho para reiniciar o traçado. Use a tesoura para soltar uma ligação pronta.
6. Depois da montagem no Sable, selecione novamente o guincho ou cunho com a ferramenta. O seletor guarda uma posição absoluta e os cabos guardam posições relativas ao navio.

## Exemplo com dois mastros

![Casco de teste com quatro velas](NAV-fleet.png)

O convés de teste tem 21 blocos de comprimento e até 9 de boca. A origem fica no centro do convés, com a proa em Z negativo. Y zero é o bloco da base. As medidas são uma sugestão para o jogo. O traçado distingue os cabos fixos de sustentação dos cabos de manobra, seguindo o [guia de mastros e cordame do USS Constitution Museum](https://ussconstitutionmuseum.org/wp-content/uploads/2015/12/Lavery-Masts-Sails-Rigging.pdf).

| Mastro | Z | Coluna com base e cintas | Y das cintas | Pano inferior | Pano superior |
| --- | --- | --- | --- | --- | --- |
| Grande | +3 | 13 | 7 e 12 | 9 × 6 | 7 × 4 |
| Traquete | −5 | 10 | 5 e 9 | 7 × 4 | 5 × 3 |

Use uma verga da largura de cada pano um bloco à frente da respectiva cinta. A galinha vai acima do topo. Para cada mastro, conte as distâncias abaixo a partir da base.

- **Adriças**. Posicione dois guinchos um bloco a ré e dois para os lados, um por vela. Passe cada cabo por um moitão ao lado da cinta correspondente e termine no centro da verga.
- **Braços**. A três blocos da linha central, instale um par de cunhos dois blocos a ré para o pano inferior e outro par três a ré para o superior. Vincule à verga correspondente. O lado de chegada do cabo define a ponta.
- **Escotas**. Faça outra ligação de cunho à verga e clique no cunho com linha para transferir a ponta ao canto inferior do pano. No exemplo, os cunhos ficam três blocos para os lados, um à frente para o pano inferior e um a ré para o superior. Passe as escotas superiores por moitões logo além das pontas da verga inferior. Regule a tensão em cada bordo.
- **Brandais e estais**. Ligue cunhos às cintas, com pelo menos dois blocos de desnível. Os brandais precisam de dois blocos de afastamento lateral e os estais de três no sentido longitudinal para contar como apoio. Na cena, os brandais ficam três para cada lado e os estais superiores descem quatro blocos a ré no traquete e seis no grande.

![Rizando a vela do traquete](NAV-reef.png)
![Pano recolhido com amarras](NAV-furled.png)
![Pintura por face](NAV-paint.png)
![Prévia do molde](NAV-preview.png)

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

Use a escada de corda como bloco escalável junto ao mastro. O servidor acompanha o comprimento liberado, a carga e a ruptura após sobrecarga persistente. Perder um moitão interrompe a manobra. O cliente calcula a queda dos cabos, o contato aproximado com blocos sólidos e o movimento dos cantos da vela. A simulação do tecido roda no cliente. O servidor determina a área exposta, o efeito da sombra de outras velas, a força de avanço, o torque e o desgaste. Em rajadas persistentes, reduza a área para proteger o pano.

Na configuração do servidor, `navigation.sailImages` permite bloquear novos envios de estampas pela bancada. A imagem é visível para jogadores que recebem o estado da vela. Não use imagens privadas. Não há carregamento remoto de imagens.

## Limites da versão experimental

- A simulação é local ao navio. Não há amarração entre embarcações, colisão contínua entre cabos e pano ou garantia de folga ao girar uma verga. Verifique o trajeto também com as velas viradas. Os blocos físicos da verga permanecem na posição de montagem.
- A interseção de projéteis usa o plano do recorte. A textura mostra o último impacto e o desgaste reduz a área global. Faltam variantes de madeira, revisão de som e validação de Ponder em jogo.
- A reconstrução abrange perdas simples por explosão, pagas com o inventário do operador. Não há restauração de máquinas, itens de baús ou inventário de entidades de bloco. Os projéteis usam o fluxo de dano e alagamento do M8. O M19, o alerta por integridade e o balanceamento de naufrágio continuam pendentes.
- Os efeitos do leme, da âncora, da carga, do giro do navio e da água em condições extremas precisam de travessias controladas. Faltam testes com tripulação, SDV e medição de tempos de quadro com frotas.

## QA reproduzível

Com JDK 21, execute separadamente `./gradlew -I tools/verify-navigation.gradle runNavigationTest` e `./gradlew -I tools/verify-navigation.gradle runNavigationGallery`. A galeria cria um mundo no diretório de build e captura o convés e a bancada. Execute `./gradlew test build` sem o script de teste para obter o artefato normal.
