# Manobras e velas

Guia rápido da 0.11.0. Tudo se faz com a mão vazia, clicando no bloco. **Shift** solta.

## Altura na água

O erro era do mod: até a 0.3.3 ele contava o mastro e as vergas na altura do navio. Agora vale o peso de cada bloco. O teu casco de 10 × 7 × 4 fica com 2,4 blocos na água e 1,6 pra fora.

- Casco mais pesado que madeira ganha uma ajuda pra não ficar fundo demais.
- Navio com mastro alto demais ganha um lastro escondido pra não virar.
- As duas ajudas somem quando o porão enche de água, então furar o casco ainda afunda.
- No config do servidor: `hullAssist` (0,6) e `balanceAssist` (1,0). Com 0 fica tudo realista. Os navios prontos não mudaram.

## Postos com câmera

Clicou, o personagem anda até o posto e a câmera vira pro que ele mexe. O painel mostra o vento, a vela e uma marca verde no melhor ângulo.

| Bloco | O que fazer |
| --- | --- |
| Cunho ligado à verga | **A D** giram todas as vergas do mastro, **S** dá ré, **W** volta avante |
| Guincho | **W** recolhe, **S** abre, **Espaço** dá ré |
| Mastro com vela de lado, ou o estai | **W S** recolhem e abrem, **A D** mexem no ângulo, **Espaço** dá ré, clique esquerdo devolve pro automático |
| Timão de convés | **A D** no leme, **S** manda o navio inteiro dar ré, **W** avante |
| Remo longo | **W** avante, **S** ré, **A D** giram o navio parado |
| Cunho ligado ao canto do pano | **W** puxa a ponta da vela, **S** solta |
| Cunho ligado à cinta do mastro | **W** aperta o cabo que segura o mastro |
| Bancada de velaria | Anda até ela e abre o molde |
| Cabrestante da âncora | Já tinha a caminhada em volta. Agora mostra as teclas |
| Galinha do vento | Olha pro vento e mostra a força dele |
| Beque | **W** recolhe e **S** abre as velas da proa, **A D** mexem no ângulo, **Espaço** dá ré |
| Bomba, cesto da gávea e cabeço | Estão em [Mais blocos úteis](#mais-blocos-úteis) |

## Ré só com vela

Os navios de verdade viravam as vergas pro vento bater na frente do pano. Chamava pano por davante, e é o que o mod faz agora.

Aperte **S** no timão. Em 3 segundos as velas viram, o navio freia e começa a andar pra trás, mais devagar que pra frente. **W** desfaz. Funciona com vento de qualquer lado, que é a parte de jogo. Com vento de proa a ré é mais forte, que é a parte de verdade.

O leme inverte quando o navio anda pra trás, igual carro.

O leme também ficou mais certo: antes, com o timão parado perto do meio, o Create desmontava a pá e ela esquecia o ângulo. Agora ela fica onde o timão manda.

No timão do Aeronautics o **S** não faz isso. Com ele, dê ré pelo cunho, pelo guincho ou pelo mastro.

## Velas novas

Corte na bancada, em **De lado**. As sete primeiras vão num **aro de mastro**, na altura do alto da vela: clique pelo lado da popa. As outras duas vão num **estai** na proa, com um mastro atrás. A retranca segue o vento sozinha.

| Vela | Boa pra |
| --- | --- |
| Carangueja | Força, com vento de lado |
| Bermuda | Navegar quase contra o vento |
| Latina | Vento fraco |
| Pendão | Simples, boa em qualquer rumo |
| Junco | Tem talas de bambu, é a mais difícil de rasgar |
| Espicha | Bote, recolhe rente ao mastro |
| Garra de caranguejo | A mais rápida com vento de lado |
| Bujarrona | Na proa, ajuda a subir no vento |
| Vela de estai | Entre dois mastros |

A décima é o **cutelo**, que fica em **Redondas**. Clique com ele numa verga que já tem vela. Ele abre sozinho dos dois lados quando o vento vem de trás, e guarda sozinho quando muda.

Se um bloco atrapalha a vela, ele aparece marcado em vermelho.

## Remos longos

Pra sair do porto sem vento. Ponha na borda, virados pra fora, até uns 4 blocos acima da água. Um jogador rema e todos os remos do navio acompanham. Cansa: gasta um pouco de comida.

Receita: 2 troncos, 1 tábua, 1 lingote de ferro e 1 linha dão 2 remos.

## Blocos da ponta do navio

A ponta da frente é a **proa**. As peças dela são estas, de baixo pra cima:

| Bloco | O que é | Pra que serve |
| --- | --- | --- |
| Talha-mar | A quina que corta a água | Até 4, um em cima do outro, tiram 30% do arrasto. O navio anda mais |
| Esporão | O bico de ferro na linha da água | Bata em outro navio com ele: abre rombo no casco de lá e o teu não quebra |
| Escovém | O furo com aro no costado | O cabo da âncora passa por dentro e o mar não entra |
| Figura de proa | A escultura embaixo do gurupés | São quatro, troque com a ferramenta de aparelho. Só uma vale por navio |
| Beque | A plataforma de ripas | Dá pra andar nela. Um clique comanda todas as velas da proa |
| Gurupés | O pau que avança sobre a água | A bujarrona vai na ponta dele, onde puxa e gira melhor |

As quatro figuras:

- **Carranca:** afasta três de cada cinco monstros do mar.
- **Sereia:** sorte na pesca, e o canto das sereias não pega a tripulação.
- **Leão:** a tripulação aguenta mais pancada em combate.
- **Serpente:** quem cai no mar perto do navio respira debaixo d'água.

## Mais blocos úteis

| Bloco | Pra que serve |
| --- | --- |
| Bomba de porão | Clique e segure **W** ou **S**: tira 2,4 blocos de água por segundo. Com um eixo do Create embaixo ou atrás, bombeia sozinha, até 4 vezes mais rápido |
| Embornal | Vai na borda, na altura do convés. Seca o convés em volta e não deixa o mar entrar |
| Defensa | Pendure no costado. A até 2 blocos dela, a batida faz um terço do estrago |
| Sino de bordo | Toca sozinho com água no porão ou monstro por perto, e solta redstone. Um clique cala por um minuto |
| Cesto da gávea | No topo do mastro. Mostra navios, monstros e jogadores no horizonte, com nome e distância. **W** abre a luneta |
| Bitácula | A bússola do navio. A até 5 blocos do timão de convés, um clique faz o timão segurar o rumo sozinho |
| Cabeço de amarração | Um no cais e um no navio, com uma guia. **W** puxa o navio, **S** dá cabo. Funciona de navio pra navio |
| Turco | Leva um bote pendurado pra fora. Clique e desça com ele até a água, clique de novo e ele sobe contigo |
| Lanterna de bordo | Acende sozinha de noite. Vidro âmbar, vermelho, verde ou branco |

## Aba do Sable Seas

Na aba do Aeronautics, embaixo de Simulated, Aeronautics e Offroad, tem agora a faixa do **Sable Seas**. São 56 itens, só de navio, na ordem de montar: casco e proa, mastros, velas e leme, convés, âncora e cais, casco de lava e conserto.

A aba antiga do mod continua, com as peças de monstro e o resto.

## Tutoriais

Os tutoriais do Ponder foram refeitos, os antigos também. São 21 aulas, em português e inglês, e cada fala foi conferida com o que o bloco faz hoje. Segure **W** em cima do item, ou abra a categoria **Navios** no índice do Ponder.

## Dentro do jogo

Segure **Shift** no item pra ver o passo a passo escrito.
