# Navegação experimental do Sable Seas

## Sons do mar e da navegação na 0.4.0

A abertura e o recolhimento têm sons diferentes, sincronizados ao movimento do pano. Ao abrir por completo, a lona estala. Ao guardar ou interromper a manobra, o cabo é preso. O tamanho da vela altera o tom. O guincho e as vergas puxam os cabos, e um impacto que danifica o pano produz um rasgo. Para regular esses sons, use o volume de blocos do Minecraft.

Há também sinais sonoros ao cortar, pintar, instalar e reparar a vela, prender cabos, assumir e soltar o timão e quando a água entra por uma avaria. Sons iguais das vergas próximas no mesmo instante são agrupados para manter o conjunto audível em navios com várias velas.

O mar aberto usa uma gravação estéreo montada com três camadas de água. Ao chegar à costa, a arrebentação vem do encontro entre terra e água. Ao mergulhar, o som de superfície dá lugar a uma faixa abafada. Sob um teto, o mar exterior fica mais baixo. A intensidade acompanha altura de onda, vento e tempo do bioma.

A proa de barcos e navios que tocam a água emite um som contínuo que cresce com a velocidade. O casco produz impactos curtos com a variação da altura da água, e navios do Sable também têm quatro variações de rangido. A mixagem privilegia uma embarcação próxima para limitar o volume em portos. Não há pacotes de rede ou busca de chunks adicionais para o áudio.

Ajuste os controles **Ambiente**, **Blocos** e **Clima** do Minecraft para o mar, os navios e o vento, respectivamente. Os multiplicadores em `config/sableseas-client.toml` aceitam valores de 0 (silêncio) a 2. O padrão é 1.

```toml
[audio]
seaVolume = 1.0
surfVolume = 1.0
vesselVolume = 1.0
```

### Gravações e reprodução do teste

A faixa da costa adapta [Oceanwavescrushing.ogg de Luftrum](https://commons.wikimedia.org/wiki/File:Oceanwavescrushing.ogg) sob [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). As demais gravações de água usam trechos de [Waves.ogg de Dsw4](https://commons.wikimedia.org/wiki/File:Waves.ogg), em domínio público. Os [créditos](../../src/main/resources/assets/sableseas/sounds/credits.txt) também acompanham o JAR. Para regenerar os sons, salve os dois originais com esses nomes em `build/` e rode `python tools/marine-audio.py` com NumPy e FFmpeg instalados.

Com o cliente e os demais testes fechados, rode a galeria isolada com `-I tools/verify-navigation.gradle -PtrailView -PdeckView -PseaTrial -PaudioTrial runNavigationGallery`. A câmera passa por uma margem de arenito criada no oceano, observa o brigue e mergulha. O log registra os volumes ativos a cada dez ticks e verifica a criação das doze fontes de áudio no OpenAL. A sequência também recolhe uma vela, abre novamente e aplica um impacto para verificar o rasgo.

## Mar e vento na versão 0.3.4

O mar padrão usa distância 2, variação 3, altura 2 e nitidez 2. A espuma tem opacidade 1 e começa a quebrar nas cristas a partir do multiplicador 0,5. Para configurações novas do cliente, as cristas ambientes usam quantidade 3, separação 3 e concentração 0,1. Valores já salvos pelo jogador continuam valendo.

### Configuração do mundo

Em `config/sableseas-server.toml` da instância, coloque a opção na raiz, antes de `[flooding]`. Reinicie o servidor ou reabra o mundo.

```toml
marineProfiles = "minecraft:ocean=sailing|10|90;minecraft:ocean@thunder=rough|22|130;minecraft:beach=gentle"
```

Cada entrada seleciona um bioma e, opcionalmente, um clima (`clear`, `rain` ou `thunder`). O clima correspondente tem prioridade sobre o perfil do bioma. Os campos após o nome do perfil são opcionais e indicam a velocidade de referência em m/s (1 a 50) e a direção em graus de onde sopra o vento (0 leste, 90 sul). Com 90°, o vento empurra para o norte. Perfis disponíveis incluem `sailing` (novo padrão), `calm`, `gentle`, `normal`, `rough`, `stormy` e `hurricane`. A tempestade ainda intensifica as rajadas sobre o valor do perfil. Reduza o pano em caso de sobrecarga.

### Ajustes temporários

Com permissão de operador, use os comandos no bioma desejado. O servidor envia as mudanças aos clientes, inclusive a quem entrar depois. A malha consulta o bioma na altura do mar em células de 4 × 4 blocos, nos chunks carregados do mundo principal. Nas bordas, o bioma mostrado pelo jogo pode mudar alguns blocos antes da amostra do oceano.

| Comando | Resultado |
| --- | --- |
| `/sableseas status` | Mostra o bioma e os parâmetros ativos |
| `/sableseas wave height 1.25` | Altera a altura de base nesse bioma |
| `/sableseas wave windspeed 17` | Define a velocidade de referência |
| `/sableseas wave wind S` | Faz o vento soprar do sul |
| `/sableseas preset gentle` | Aplica o perfil de base ao bioma |
| `/sableseas event thunder rough` | Seleciona mar agitado durante tempestades nesse bioma |
| `/sableseas event thunder reset` | Remove a regra de tempestade da sessão |
| `/sableseas reset` | Remove a regra de base da sessão e usa o padrão global |

As regras do arquivo voltam quando o mundo é reaberto. Controles de qualidade gráfica e de textura da espuma permanecem separados. Use a mesma versão do mod no cliente e no servidor, pois o pacote de sincronização agora inclui o bioma e o clima.

### A bordo

Segure W sobre o item no inventário para consultar o Ponder do Create. O timão de convés emite um clique ao passar por uma volta completa em qualquer sentido e toca o sino quando volta ao centro. O som do vento vem de barlavento, na categoria de clima, e diminui sob cobertura.

### Capturas da 0.3.4

No ensaio com o SuperDuperVanilla em POTATO, o brigue de 559 blocos percorreu 91,05 blocos em 720 ticks com quatro velas e 26 cabos. A captura do [reflexo no pôr do sol](NAV-034-sun.png) usa uma câmera acima da linha das cristas. Para reproduzir os painéis, acrescente `-PpanelView` à galeria de navegação com `-PmarineShader -PtrailView -PdeckView -PseaTrial`. O roteiro monta 13 painéis Copycat de cada lado com a face sólida externa. A espessura observada no jogo foi 3/16 de bloco.

| Etapa | O que conferir |
| --- | --- |
| [Convés seco](NAV-034-dry.png) | A onda exterior fica do lado de fora do painel. |
| [Poça sobre as tábuas](NAV-034-film.png) | No tick 594 o ensaio injeta 0,55 na simulação de superfície. A madeira continua visível. |
| [Casco alagado](NAV-034-flood.png) | No tick 620 entra água interna. Confira a faixa entre os cunhos e o costado. |
| [Timão na mão](NAV-034-wheel.png) | A roda aparece de frente no inventário, com o punho claro no topo. |
| [Ponder da âncora](NAV-034-ponder.png) | O cabrestante fica sobre o convés, com espaço para a passagem do cabo. |

[Acompanhar o duelo entre dois brigues](NAV-duel.html) · [Dados por tick](NAV-duel.csv) · [Reproduzir o ensaio](../../tools/crew-test/README.md)

## Combate com o Create Big Cannons

Para usar os canhões desta prova, instale o Create Big Cannons 5.11.7 e o Ritchie's Projectile Lib 2.1.2 para NeoForge 1.21.1 no servidor e nos clientes. São opcionais. Reserve uma abertura no costado para o cano do autocanhão. Monte a arma num suporte fixo, carregue munição perfurante e separe os sinais de montagem e de disparo. Na prova, os sinais entram pelo norte e pelo sul do suporte voltado para norte.

O CBC decide se permite dano ao terreno e calcula a penetração. Quando a consulta autoriza dano num bloco do navio, o Sable Seas registra o combate e guarda o estado de materiais simples antes da possível destruição. Um impacto pode iniciar combate mesmo se o bloco resistir. O kit só reconstrói em espaços livres. Leve tábuas do mesmo tipo do costado. Após cinco minutos sem novos golpes, use o kit em uma peça do aparelho do próprio navio. Máquinas e inventários não são reconstruídos.

![Convés de teste com verga, vela, timão, guincho e galinha do vento](NAV-deck.png)

![Editor com quatro cantos na bancada de velaria](NAV-corners.png)

[Ver a prévia do recorte em 3D](NAV-corners-preview.png)

## Montar uma embarcação

1. Monte o timão do Aeronautics (`simulated:steering_wheel`) no piso. Leve a rotação da base até a popa por eixos e engrenagens do Create. Aponte um rolamento mecânico (`create:mechanical_bearing`) para baixo e escolha **Apenas colocar perto do ângulo inicial** no seletor lateral. Com a opção padrão, a pá volta à grade quando o eixo para. Segure W sobre o leme para ver o Ponder da montagem. Instale a primeira pá na face móvel, alinhada com a proa. Cole as demais pás entre si com Super Cola. Deixe espaço livre para a rotação. Com eixos diretos, ajuste o timão original para 140° se quiser 35° de leme. O rolamento com pás recebe um quarto do giro quando a fonte é o timão original do Aeronautics. No timão de convés, a redução fica na própria saída. Se o comando ficar invertido, inverta o sentido da transmissão. Mantenha as pás e a quilha submersas. A primeira vela continua definindo a proa.
2. Olhando para a proa, instale a verga no mastro ou um bloco à frente dele. Para uma vela de 5 × 4, use uma coluna de cinco blocos incluindo a base, coloque o centro da verga à frente do topo e prolongue dois blocos para cada lado. Deixe quatro fileiras livres sob a verga. Com a ferramenta na verga vazia, confira as medidas. Vale o braço mais curto, então 1 + 1 + 3 só comporta uma vela de largura 3. A verificação considera o recorte na posição neutra.
3. Abra a bancada com a mão vazia. Em **Molde**, arraste os cantos com o botão direito para escolher largura e altura entre 2 e 12 blocos. Em **Quatro cantos**, use o esquerdo para ajustar o recorte. Há também borda livre e simétrica. Em **Pintar**, escolha a face e use **Escolher foto** ou arraste um PNG ou JPEG de até 16 MiB e 8192 pixels de lado. O cliente reduz cada face para 128 × 128 RGB. Só os pixels reduzidos vão ao servidor. A roda aproxima o desenho e o botão central move a vista. O esquerdo pinta e o direito apaga. Para copiar uma bandeira, segure-a na mão secundária. Confira o resultado em **3D** e clique em **Salvar molde**.
4. Use a quantidade indicada de lã na bancada. Coloque a vela em qualquer trecho da verga, clicando na face voltada para a proa. A face clicada é a frente do pano. Em cima, embaixo ou nas pontas da verga, vale o lado em que você está, no referencial do navio. A tesoura recupera a vela, o corante tinge o fundo e a vela na bancada copia o molde. A medição de espaço se aplica às novas instalações em vergas. Aros, estais, retrancas e velas antigas continuam compatíveis.
5. Com linha no inventário, clique com a ferramenta no guincho, em até seis moitões na ordem de passagem e no pano ou na verga. A fixação é a mesma em qualquer ponto do pano ou dos braços da verga. Cada circuito consome uma linha. Selecione outra vez o guincho para reiniciar o traçado. Use a tesoura para soltar uma ligação pronta.
6. A ferramenta identifica o guincho ou cunho pela posição e pelo identificador salvo na peça. Seleções antigas sem identificador precisam de um novo clique antes de mudar de posição. Os cabos e moitões guardam deslocamentos relativos ao navio.

### Pintura da vela em 0.2.0

- Escolha **Frente** ou **Verso**. Um verso vazio acompanha a estampa da frente até receber uma edição própria.
- Selecione **Pincel** e um diâmetro de 1, 3, 5, 9 ou 15 pixels. O botão esquerdo aplica tinta e o direito restaura a cor do tecido.
- Com **Balde**, clique na área desejada. O preenchimento percorre pixels da mesma cor ligados pelos lados. Contatos apenas pelas diagonais ficam de fora. O botão direito apaga a região.
- Arraste na faixa de matiz e no quadrado de saturação e brilho. Para usar uma cor exata, clique no campo abaixo do seletor e digite seis dígitos ou cole um código como `#095681`. Esc cancela a entrada. Use Alt + clique sobre a imagem para pegar uma cor do pano. Os 16 corantes continuam disponíveis à direita.
- Confira a face em **3D** e clique em **Salvar molde**. As duas faces são enviadas em quatro partes ordenadas e aplicadas juntas. A versão de rede mudou. Atualize o servidor e os clientes. Estampas antigas de 32 e 64 pixels são ampliadas sem misturar as cores ao editar.

### Timão de convés e assistência de montagem

Combine o timão do Aeronautics, uma chapa de latão do Create e uma bússola. Coloque o timão de convés no piso com a saída por baixo. Deixe o espaço na frente da roda livre para o piloto. Clique para se aproximar, gire com **A** e **D**, olhe em volta com o mouse e use **Shift** para sair. A ponta clara marca o raio superior. Ao soltar as teclas perto do neutro (até 14° na roda), o eixo encaixa em zero. Cada braço é uma peça reta com a textura da skin e a manga configurada. Cada mão acompanha a roda até trocar de pega. A outra continua apoiada. Desde a 0.3.1, a câmera acompanha a posição interpolada do timão a bordo. É possível olhar 85° para cada lado, 60° para cima e 65° para baixo. A roda gira a 180° por segundo a 20 ticks/s e leva três segundos do centro ao batente. O cliente mostra o início do giro ao pressionar a tecla e o servidor controla o eixo.

A partir da versão 0.1.1, uma volta e meia para cada lado (540°) corresponde a 45° na **saída do timão**. No centro a saída é zero. Do batente esquerdo ao direito são três voltas e 90° no eixo. Use transmissão direta se quiser os mesmos 45° na pá. Engrenagens externas alteram a relação.

Para operar cabos, ligue a saída pelo eixo a um guincho de corda (`simulated:rope_winch`) e prenda o cabo ao conector (`simulated:rope_connector`). A roda fornece rotação pelo eixo inferior. Sem eixo, o guincho e o rolamento deixam de receber movimento. O sinal analógico frontal indica a presença do piloto e as saídas laterais indicam o sentido do giro.

Com uma peça igual na mão, aponte para uma extremidade da verga, mastro, pá, escada de corda, retranca ou quilha para prolongar o conjunto com o assistente do Create. Na pá do leme, mire na borda lateral para ampliar a largura ou na borda de cima ou de baixo para ampliar a altura. Shift permite colocar manualmente.

## Sentido de avanço

A primeira vela instalada que ainda estiver a bordo define a proa. As demais devem ficar voltadas para o mesmo lado. Se o navio já estiver montado, uma orientação incompatível é recusada antes de consumir a vela. Se as velas forem montadas em terra com orientações diferentes, as divergentes são recolhidas quando o navio entra na água. Em caso de empate no tick de instalação, vale a ordem de posição dos suportes. Para mudar a proa, retire os panos com tesoura e reinstale pelo lado desejado.

O vento segue a propagação média das cristas do mar. As rajadas alteram a intensidade. Dentro de 30° do alinhamento ideal, mantém-se o bônus máximo de direção. Rastros claros acompanham o vento e contornam as bordas do pano. A opção de partículas mínimas os desliga. O vento a favor enche o pano. O vento contrário mantém uma pequena curva visual e continua aplicando carga e desgaste, mas as amarras impedem o tecido de passar para trás do plano de repouso. Mesmo nessa condição o avanço assistido mantém a direção da proa. A inércia, as ondas e as colisões ainda podem mover o casco.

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
| Mão vazia na verga ou no guincho | Recolhe um terço. Com Shift, abre um terço |
| Mão no cunho em modo braço | Gira 15°. Shift inverte o sentido |
| Tesoura no guincho ou cunho | Corta o vínculo |
| Ferramenta no ar, a bordo | Alterna a abertura do guincho selecionado |
| Scroll com a ferramenta a bordo | Abre ou recolhe em passos menores |
| Shift e scroll | Ajusta só a abertura pelo guincho. A ferramenta não gira a verga |
| Sinal de redstone no guincho | A mudança do sinal de 0 a 15 seleciona a abertura de 0 a 100% |
| Eixo do Create alinhado na traseira do guincho ou timão | O sentido e a velocidade do eixo controlam o mecanismo |
| Clique nos lados ou centro do timão antigo | Move apenas a roda decorativa e informa a velocidade |
| Ferramenta de aparelhamento no timão | Envia ao chat o estado de combate, alagamento do M8, aberturas, avarias do aparelho e a maior carga entre os cabos ativos |
| Clique na galinha | Mostra a velocidade do vento |
| Remendo de vela no aparelho | Recupera um nível de dano |
| Kit de reparo naval no aparelho | Após cinco minutos sem impactos, repõe até 15 blocos de tábuas, troncos ou ferro com itens do inventário |
| Extensor no aparelho | Acrescenta cinco minutos de reconstrução, até seis vezes |

No exemplo navegável, em Z +11, o timão está em Y 0, o eixo em Y −1 e o rolamento em Y −2. O leme tem três blocos em Z +11, de Y −5 a −3. A quilha ocupa Y −5 a cada três blocos de Z −6 até +6. Ajuste a profundidade ao calado depois da montagem. Uma lâmina que sai da água perde força mesmo quando o timão está virado.

A verga percorre no máximo 2° por tick. Um moitão alinhado na continuação de uma ponta acompanha a rotação. Para deixá-lo fixo, use a cinta ao lado do mastro. O último trecho entre o moitão e o canto da vela determina para onde a escota puxa o tecido. A carga de 100% na consulta do timão indica sobrecarga. Se ela persistir, reduza a abertura ou alivie a escota. A contagem de avarias considera peças do aparelho danificadas e ainda presentes. O percentual de água se refere ao volume interior medido pelo M8.

Para vedar perfurações use as tábuas de remendo do M8. Retire a água acumulada com o balde de madeira. A água pode subir pela coluna diretamente sobre um rombo submerso até atingir a superfície externa ou encontrar um teto fechado. Uma abertura com várias faces em contato com o mar reduz a reserva de flutuação à medida que o porão enche. Vede primeiro e depois retire a água.

A curva experimental começa a perder reserva com 65% de ocupação se houver até quatro faces expostas a mais de meio bloco de pressão de água. A partir da quinta, esse início pode cair até 40% quando as faces adicionais chegam a 15% da capacidade do porão, com mínimo de oito faces adicionais. A contagem não inclui a face superior. O peso da água e a reserva restante determinam se o navio afunda. Vedar a brecha restaura a curva normal.

Use a escada de corda como bloco escalável junto ao mastro. O servidor acompanha o comprimento liberado, a carga e a ruptura após sobrecarga persistente. Perder um moitão interrompe a manobra. O cliente calcula a queda dos cabos, o contato aproximado com blocos sólidos e o movimento dos cantos da vela. A simulação do tecido roda no cliente. O servidor determina a área exposta, o efeito da sombra de outras velas, a força de avanço, o torque e o desgaste. Em rajadas persistentes, reduza a área para proteger o pano.

Na configuração do servidor, `navigation.sailImages` permite bloquear novos envios de estampas pela bancada. A imagem é visível para jogadores que recebem o estado da vela. Não use imagens privadas. Não há carregamento remoto de imagens.

## Regulagem do aparelho e do calado

Segure **Shift** sobre cada item de navegação no inventário para consultar sua montagem e seus controles. Use a ferramenta no timão do Aeronautics ou no timão antigo para consultar o porão, as avarias e a carga dos cabos.

Ao pendurar a vela, os dois cantos superiores se prendem à verga. Dos inferiores saem cabos de recolhimento até a altura da cinta do mastro. A adriça do guincho continua central. As escotas reguláveis seguem até os cunhos do convés. Os quatro cabos automáticos acompanham a malha sem consumir linha e sem adicionar guinchos independentes. A disposição se inspira na descrição dos [cabos de recolhimento e escotas do USS Constitution Museum](https://ussconstitutionmuseum.org/wp-content/uploads/2015/12/Lavery-Masts-Sails-Rigging.pdf#page=7).

A força soma as áreas abertas e expostas. Depois de atingir o teto de arrancada, área extra ajuda a manter o impulso durante a marcha. A aceleração máxima das velas continua em 5,6 m/s². A velocidade-alvo voltou à curva original. Com vento favorável suficiente, o limite de propulsão vai de 7,02 m/s nos cascos mais pesados a 10,53 m/s nos mais leves. Acima desse limite as velas param de acelerar o navio. Vento, área útil, danos, massa e arrasto mudam o resultado efetivo. A aproximação temporária do High Seas usa volume externo dividido por 1200, ponderado pela raiz da massa por área entre 0,7 e 1,25. Acrescenta 0,55 bloco e limita o calado a 70% da altura, com mínimo de 0,6. Camadas inferiores compostas só de leme, ar ou líquido ficam fora do fundo de sustentação. A altura ainda inclui mastros e a área horizontal vem dos limites do navio. O modelo de deslocamento pelo volume real do casco fica para a próxima etapa.

A força vélica atua no plano horizontal que passa pelo centro de massa. A posição de cada verga ainda produz torque de guinada. A altura de instalação não produz torque de arfagem. As ondas, o leme, a quilha, o arrasto e o peso da água continuam livres para inclinar a embarcação. A parcela exposta ao vento diminui durante a submersão, estimada pela altura da verga acima da linha d’água e pela altura de pano aberto.

Na bacia de teste, a inclinação total máxima passou de 12,91° para 5,56° nas duas execuções de 480 ticks antes e depois da mudança. A maior inclinação longitudinal para baixo na segunda execução foi de 5,05°. Esse ângulo observado inclui todas as forças. O teste unitário isola o torque direto das velas com cinco alturas de verga.

## Limites da versão experimental

- A simulação é local ao navio. Não há amarração entre embarcações, colisão contínua entre cabos e pano ou garantia de folga ao girar uma verga. Verifique o trajeto também com as velas viradas. Os blocos físicos da verga e dos moitões permanecem na posição de montagem.
- A interseção de projéteis usa o plano do recorte. A textura mostra o último impacto e o desgaste reduz a área global. Faltam variantes de madeira, revisão de som e validação de Ponder em jogo.
- A reconstrução abrange perdas simples por explosão ou impacto autorizado do CBC, pagas com o inventário do operador. Não há restauração de máquinas, itens de baús ou inventário de entidades de bloco. Os projéteis usam o fluxo de dano e alagamento do M8. O M19, o alerta por integridade e o balanceamento de naufrágio continuam pendentes.
- Os efeitos do leme, da âncora, da carga, do giro do navio e da água em condições extremas precisam de travessias controladas. Faltam testes com tripulação humana em rede externa, SDV e medição de tempos de quadro com frotas.

## Ensaio de manobra em mar aberto

![Pano cheio com vento a favor](NAV-forward.png)

![Vento contrário com o pano no limite](NAV-headwind.png)

![Brigue com a vela de vante rizada em viagem](NAV-turn.png)

![Virada com o pano aberto e as vergas a −30°](NAV-tack.png)

No oceano o casco avançou 26,20 blocos em 520 ticks. A variação de rumo foi de +7,23° no tick 240 a −3,82° no fim. Os 26 cabos chegaram ligados. Nos 232 quadros medidos, as oito escotas mantiveram separação zero dos cantos na precisão registrada. Nenhum vértice das quatro velas cruzou o plano de repouso. O Sable registrou um pacote de movimento para um subnível ainda desconhecido pelo cliente durante a montagem. O teste seguiu com as quatro malhas e os 26 cabos visíveis nas amostras.

A [telemetria](NAV-sea.txt) compara o GameTest em bacia controlada com uma travessia em oceano natural no cliente. A embarcação tem 557 blocos. O Sable calcula o movimento sem teleporte do casco. A câmera acompanha em modo espectador. A automação altera o estado do timão, das vergas e dos cunhos no servidor, por isso não verifica a experiência de um jogador operando a ferramenta.

| Tick | Comando |
| --- | --- |
| 1 | Vento a favor e timão montado de costas para a proa |
| 80 | Leme a +35° |
| 100 | Quatro vergas para +25° |
| 120 | Caçar as escotas de um bordo e folgar as outras |
| 126 | Inverter o vento para a proa |
| 140 | Rizar a vela inferior do traquete para 25% |
| 240 | Leme a −40° |
| 270 | Quatro vergas para −30° |
| 300 | Inverter as escotas |
| 330 | Abrir o pano inferior do traquete |
| 331 | Restaurar o vento a favor |
| 430 | Centralizar leme e vergas |

Em TRIAL, `net` é a distância horizontal entre a posição inicial e a atual, `yaw` é a variação do rumo em graus, `tiltMax` é a maior inclinação em relação à vertical, `cloth` é a abertura em sessenta avos e `peak` é o pico acumulado de carga em unidades da simulação. O limiar de ruptura de um cabo intacto é 1,55. Em FRAME, `gap` é a maior separação entre as pontas das escotas e os vértices dos cantos do pano, `sag` é a maior queda em relação ao segmento reto do último trecho e `belly` é o deslocamento do centro do pano de vante em relação ao plano de repouso. O campo `min` mede o menor deslocamento normal entre todos os vértices. Um valor negativo indicaria inversão. Todas as distâncias estão em blocos.

## Piloto e observador em servidor dedicado local em 21/12/2026

No [ensaio com dois clientes automatizados](../../tools/crew-test/README.md), o piloto a bordo operou o timão e a ferramenta da verga de vante. O espectador acompanhou o brigue. Com mudanças de vento, leme a ±30°, verga de +25° a −30° e redução da vela a 25% seguida de reabertura, o deslocamento líquido foi de 27,21 blocos em 520 ticks. O rumo terminou em −1,75° e a inclinação máxima foi de 5,13°.

As [106 leituras pareadas](NAV-crew.csv) coincidiram em leme, verga e abertura em 101 amostras e nos cinco marcos estáveis. Durante os comandos houve diferenças nos ticks 75, 125, 150, 155 e 165, de até 1° na verga e cinco pontos percentuais na abertura. O leme coincidiu sempre. Cada cliente simula o pano e as cordas localmente. A diferença na curvatura central foi de até 0,132 bloco e na flecha dos cabos de até 0,030 bloco. Os percentis 95 foram 0,044 e 0,012 bloco. As oito escotas coincidiram com os cantos na precisão registrada. Nenhuma vela inverteu. Veja as [capturas lado a lado](NAV-crew.html).

O [registro da montagem](NAV-crew-check.txt) mostra que o movimento UDP chegou antes da criação do subnível nos dois clientes. A pose inicial do Sable já incluía o tick 1093. A correção descartou a duplicata sem erro. A entrega de uma pose pendente mais nova ainda precisa ser reproduzida. O teste local não mede latência de internet nem desempenho de frotas.

## Remontagem, manobras e avarias com latência em 21/12/2026

Na [galeria da prova de mar](NAV-maneuvers.html), compare dois clientes automatizados em servidor local, com 90 ms adicionados por sentido em TCP e UDP. O teste desmontou os 557 blocos no mundo com a API do Sable e remontou sem giro. A parcela voltou à mesma posição. Os quatro panos, os 26 cabos vinculados e a seleção anterior do guincho sobreviveram. Os testes de rotação usaram dados salvos.

No [registro final](NAV-lag.txt), o deslocamento líquido foi de 39,98 blocos em 520 ticks. A inclinação total máxima foi de 4,06° e o máximo da proa para baixo foi de 3,99°. Sem inversão do pano ou separação registrada nas oito escotas e nos oito cabos de recolhimento. Nas [104 amostras coincidentes no tempo](NAV-lag.csv) houve 98 estados idênticos. No tick 430 o piloto já via o timão centralizado e o observador ainda via −30°. As diferenças máximas foram de 2° na verga, 2/60 na abertura, 0,166 bloco na curvatura e 0,074 bloco na queda dos cabos. Os cinco marcos estáveis coincidiram.

As manobras usaram o timão anterior. O ensaio seguinte instalou o timão do Aeronautics e comandou seu ângulo no servidor. Ambos os clientes registraram o leme em 20°. Uma flecha real atingiu a vela. A perda da tábua foi simulada pela rotina de dano de explosão e remoção no servidor. O kit foi bloqueado em combate. Após adiantar o relógio de combate, o reparo em sobrevivência consumiu uma tábua e um remendo. Uma segunda brecha de 7 × 11 blocos inundou o casco sem enchimento artificial. O centro do navio desceu 20,85 blocos. Esta primeira prova não incluiu canhões ou perda de pacotes. O duelo seguinte cobre ambos.

## Ensaio com duas velas abertas em 21/12/2026

O brigue de 557 blocos partiu com as duas velas do mastro principal abertas e as duas de vante recolhidas. A massa lida foi 318,5 e a área efetiva foi 82 m². A contribuição inicial calculada atingiu o teto de 5,6 m/s². Entre os ticks 40 e 80, o avanço médio no eixo de partida foi 2,61 m/s. Essa leitura de dois segundos não mede a velocidade máxima. Depois foram abertas as outras duas velas e começaram as manobras. Ao fim de 480 ticks, o deslocamento foi 56,99 blocos, com 26 cabos vinculados.

## Histórico do ensaio com velocidade e aceleração dobradas em 21/12/2026

O brigue com quatro velas terminou a 66,99 blocos da partida em 480 ticks, com os 26 cabos ligados. A tabela abaixo registra a prova anterior ao aumento. A distância em linha reta inclui o efeito da mudança de rumo durante as manobras.

## Governo mecânico em 21/12/2026

As medições de multiplayer desta página foram feitas com a transmissão anterior. Na nova prova de servidor, o brigue de 557 blocos recebeu o conjunto de governo na popa. O timão antigo foi colocado em 45° sem mover a pá. Depois o eixo do timão do Aeronautics acionou o rolamento com três pás coladas. Os ângulos são relativos à proa inicial.

| Tick | Pá no rolamento | Proa | Distância da partida |
| --- | ---: | ---: | ---: |
| 80 | 0° | −0,16° | 5,18 m |
| 240 | −35° | −22,89° | 16,84 m |
| 320 | +40° | −14,24° | 22,95 m |
| 480 | 0° | +5,91° | 34,90 m |

Com a pá a −35° e +40° o rolamento permanecia montado a 0 RPM. O retorno a zero recolocou as pás na grade. Nenhum dos 26 cabos perdeu seu vínculo.

Em mar aberto com Iris e Super Duper Vanilla 1.3.8, as 18 amostras mantiveram a máscara do convés. As imagens mostram a [vela pela proa](NAV-bearing-425.png), o [convés seco e o verso da vela](NAV-bearing-585.png) e o [alagamento controlado](NAV-bearing-665.png). A injeção no tick 620 testa a aparência da água interna independentemente do vazamento por uma abertura. O M8 usa a mesma cor interpolada do mar. O SDV calcula a absorção e o reflexo da água nos dois lados do costado. A camada rasa deixa as tábuas visíveis. O piso do convés não gera espuma de margem.

## Ensaio com o timão de convés em 22/12/2026

Com `-PdeckWheel`, o servidor de GameTest usou o timão de convés no brigue. O deslocamento líquido no tick 480 foi de 71,33 blocos na versão 0.1.1, com inclinação máxima de 7,58°, leme no centro e nenhum cabo perdido. O roteiro envia ângulos à roda. Outro teste usa um piloto simulado em uma plataforma para conferir a aproximação, o controle nos dois sentidos e a independência da visão. O rolamento com pá recebeu 45° na transmissão direta. Remover o eixo interrompeu o acionamento tanto no ensaio com o rolamento quanto no ensaio com guincho, cabo e conector.

### Capturas da versão 0.2.0

O cliente NeoForge sem shaders gravou uma [foto na frente](NAV-020-paint.png) e [pintura no verso](NAV-020-tools.png). O servidor integrado confirmou duas faces de 49.152 bytes, o fundo escolhido por hexadecimal e o traço do pincel no centro. Veja também a [prévia 3D](NAV-020-preview.png).

No [teste do vento](NAV-020-wind685.png), o roteiro desenhou uma faixa controlada na frente da vela. A leitura de 128 × 64 pixels antes e depois registrou mudança de cor e profundidade idêntica. O bloco isolado à direita é a bancada temporária do teste, removida nas execuções seguintes. O giro foi conferido em [primeira](NAV-020-grip460.png) e [terceira pessoa](NAV-020-side.png).

### Capturas da versão 0.1.1

Galeria local em 854 × 480, em duas rodadas com um cliente por vez. O roteiro de teste está em [NavigationGallery.java](../../tools/navigation-test/NavigationGallery.java).

- [Molde de 6 × 5 m](NAV-011-loft.png), [foto aplicada](NAV-011-paint.png) e [prévia iluminada](NAV-011-preview.png). O teste usou a entrada de arrastar e soltar um PNG. A janela nativa de arquivos não foi exercitada.
- [Posição inicial](NAV-011-wheel451.png), [giro](NAV-011-grip460.png), [troca de pega](NAV-011-wheel468.png) e [terceira pessoa](NAV-011-pilot.png). As capturas precedem a troca de “Leme” por “Saída” no aviso e a interpolação das trocas de pega entre quadros distantes.
- [Extensão da verga](NAV-011-arrow545.png) e [extensão da pá](NAV-011-arrow590.png).
- Vento junto à vela em [dois](NAV-011-wind665.png) [instantes](NAV-011-wind705.png) separados por 40 ticks.

## QA reproduzível

Use `-PseaTrial -PtrailView -PdeckView` juntos na galeria para repetir o ensaio de oclusão. A câmera passa da popa à proa, volta ao convés e o servidor injeta água no M8 no tick 620. A galeria verifica se o cliente tem a máscara do convés. Para testar o SDV, configure Iris e o pack no diretório da galeria.

Com JDK 21, execute separadamente `./gradlew -I tools/verify-navigation.gradle runNavigationTest` e `./gradlew -I tools/verify-navigation.gradle runNavigationGallery`. A galeria cria um mundo no diretório de build e captura o convés e a bancada. Acrescente `-PseaTrial` à execução da galeria para montar o casco como subnível Sable no oceano. Com `-PseaMovie`, a galeria também salva uma sequência a cada dois ticks. Os comandos são programados e o observador acompanha o navio em modo espectador. As linhas TRIAL registram o movimento no servidor e FRAME mede o encaixe das escotas nos vértices renderizados. Execute `./gradlew test build` sem o script de teste para obter o artefato normal.

## Duelo com perda UDP em 21/12/2026

A [prova interativa](NAV-duel.html) compara servidor, piloto e observador. Foram dois clientes automatizados e servidor dedicado local. O piloto acionou o manipulador do timão do Simulated no cliente. O segundo brigue navegou com o leme neutro. Cada um partiu de uma construção de 557 blocos e recebeu costado e autocanhão. A ponte aplicou 70 ms por sentido em TCP e UDP e descartou cada décimo datagrama UDP. Os últimos contadores completos registraram 155 descartes em 1.550 datagramas para cada cliente. Não houve injeção de perda em TCP.

- O leme do primeiro brigue foi a +30°, −30° e 0°. O piloto recolheu e reabriu a vela de vante. O servidor manteve 26 cabos em cada navio. Os clientes mediram quatro malhas, oito escotas e oito retornos no brigue pilotado, com folga entre pontos de conexão menor que 0,001 bloco e sem inversão do pano.
- Em 115 de 124 amostras comuns os clientes coincidiram no leme, ângulo e abertura. Nas transições houve diferenças de até 9° de leme e 4/60 de abertura. O ângulo da verga permaneceu neutro. Nos seis intervalos de controle houve concordância com o servidor. O movimento local do tecido e dos cabos variou entre os clientes. A diferença máxima de curvatura do pano foi de 0,175 bloco e a de flecha do cabo foi de 0,014.
- Cada arma disparou cinco cartuchos perfurantes. Os dois costados perderam uma tábua. A tentativa de conserto em combate deixou 16 tábuas no inventário. Após adiantar o relógio de combate de A, a rotina do kit em sobrevivência deixou 15 e fechou apenas a brecha de A. O outro brigue continuou em combate. Nenhum dos dois naufragou neste duelo.
- O teste não mediu perda em rajadas, artilharia pesada ou dois pilotos humanos. Consulte os [registros](NAV-duel.txt) e as [amostras](NAV-duel.csv).
