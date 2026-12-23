# Caderno de física naval · de onde vêm as decisões

23/12/2026 · [Plano](CASCO_PLANO.md) · [Exercícios e plantas](CASCO_OFICINA.md)

As relações físicas abaixo orientam uma simulação de jogo. As escolhas de amostragem, densidades de exemplo, blocos, limites de custo e regras térmicas são propostas de design. Nenhuma medida da física interna do Sable foi inferida de uma tabela naval.

## 1. O que sustenta o casco

Em fluido em repouso, a pressão relativa cresce com a profundidade h segundo p = ρgh. Integrada sobre o corpo, produz empuxo vertical igual ao peso do fluido deslocado. Um casco aberto em cima pode impedir a entrada de água abaixo da borda. A pressão atua na obra viva, a parte submersa. O ar no porão permite deslocar grande volume com pouca massa estrutural. [Duke, volume deslocado e equilíbrio](https://webhome.phy.duke.edu/~schol/phy151/faqs/faq11/node5.html) e [MIT, flutuação e estabilidade](https://web.mit.edu/13.012/www/handouts/2003/Reading3.pdf).

- V é o volume imerso que exclui fluido no modelo escolhido. B é seu centro geométrico em fluido homogêneo. G é a média das posições das massas ponderada por elas.
- Em água calma, o equilíbrio livre requer ρV = massa total e momentos resultantes nulos. Uma posição que equilibra apenas a força vertical pode estar inclinando.
- Para pequenas cargas centradas, a mudança de calado é aproximadamente Δm/(ρ A), sendo A a área cortada pelo plano da água. Quando a largura muda com a altura, recalcular A. Uma superestrutura aumenta peso e pode elevar G mesmo quando está seca.
- Medir a distância vertical da água à borda e, separadamente, à abertura mais baixa que realmente leva ao interior. Uma caixa fechada pode continuar submersa sem entrada. Uma amurada alta com abertura baixa não conserva toda essa reserva.
- Para um casco retangular aberto de comprimento L, boca b, altura H e espessura unitária, massa da casca = densidade do material × [LbH − (L−2)(b−2)(H−1)]. A capacidade cresce com o volume, enquanto a quantidade de parede depende da superfície. Esse é o motivo para ampliar uma caixa pesada ou usar painéis ocos.

## 2. Por que um barco volta e outro vira

Ao inclinar, o lado baixo mergulha e B se desloca. O braço horizontal entre as linhas de ação do peso e do empuxo determina o momento de recuperação em equilíbrio vertical. Para ângulos pequenos em torno de uma condição simétrica, BM = I/V, GM = KB + BM − KG e GZ ≈ GM sen(φ). K é a referência na base. I é o segundo momento **de área** da linha d’água em torno do eixo de inclinação que passa pelo seu centro. Não confundir com a inércia de massa do corpo. [MIT, Reading 3, pp. 6–9](https://web.mit.edu/13.012/www/handouts/2003/Reading3.pdf).

Para um retângulo, I transversal = Lb³/12. Num catamarã, somar para cada flutuador I próprio + área × distância ao eixo comum ao quadrado. O vão não desloca água. GM positivo indica recuperação inicial. Um valor muito alto pode dar balanço rápido e desconfortável. Para grandes ângulos, recalcular B, abertura imersa e momento. Mostrar no instrumento uma curva obtida por inclinações sucessivas com calado reequilibrado, registrando a primeira entrada de água. Um ponto a 10° não prevê o resultado a 70°.

**Ensaio de inclinação.** Em água calma, mover uma massa conhecida m pela distância transversal d. Para pequena inclinação estável, estimar GM ≈ m d / (massa total × tan φ). Comparar com a previsão geométrica. Repetir espelhado. Divergências podem revelar torque artificial, passageiro contado duas vezes ou referencial errado.

## 3. Avaria e superfície livre

Um líquido parcialmente contido se desloca para o bordo baixo. Uma antepara longitudinal reduz a largura livre. Em tanque retangular ideal, dividir a largura ao meio reduz a soma dos momentos de área livres para 2 × (1/2)³ = 1/4 do original, para duas metades iguais, isoladas e parcialmente cheias. A correção linear de GM seria −ρ interna × I livre / massa total. Usar essa conta como teste independente quando o M8 já move o líquido. Aplicá-la também à força duplicaria o efeito. A antepara transversal tem outra função importante, limitar a extensão longitudinal da avaria. [Transport Canada, TP 15356, estabilidade e superfície livre](https://tc.canada.ca/sites/default/files/2024-06/TP15356E.pdf#page=36).

Para uma abertura, usar como referência a tendência Q ≈ Cd A √(2g |Δh|), com sentido dado pela diferença de carga hidráulica entre os lados. Com ambas as superfícies acima do furo, considerar a diferença de níveis. Se o lado interno estiver seco no furo, usar a profundidade externa. Pressões iguais interrompem o fluxo. Limitar por espaço e volume disponíveis. Comparar com BreachMath.inflow, que já usa raiz e limita a coluna. Não substituir as taxas M8 sem medir. Nesta proposta o ar é ventilado, sem bolsões comprimidos.

## 4. Mar em movimento e navios grandes

A resposta combina inércia, massa adicional do fluido acelerado, amortecimento, restauração e excitação. A referência linear é (M + A)q″ + Bq′ + Cq = F(t). Os símbolos aqui são matrizes de movimento, independentes do nome do centro de empuxo. Deslocamento vertical e arfagem podem se acoplar. [MIT, heave e pitch](https://ocw.mit.edu/courses/2-22-design-principles-for-ocean-vehicles-13-42-spring-2005/093741346a9210522086f8bb435c3121_r11_heavepitch.pdf) e [exercício de resposta em frequência](https://ocw.mit.edu/courses/2-22-design-principles-for-ocean-vehicles-13-42-spring-2005/d63eaa9718dfc2cf1a6eaea13e15e489_hw8_soln.pdf).

**Experimento mental.** Numa caixa retangular nivelada, com onda senoidal pequena de amplitude a no sentido do comprimento e sem descobrir o fundo ou transbordar, a variação de volume é a integral da elevação sobre a área. Para uma crista central, a elevação média dividida por a vale sen(πL/λ)/(πL/λ). Para λ = 4L dá 0,900. Para λ = 2L dá 0,637. Para λ = L dá zero. Desloque a onda um quarto de ciclo nesse último caso e o volume adicional total continua zero, mas proa e popa recebem forças opostas em relação ao equilíbrio. Surge momento de arfagem. É um teste de integração espacial, **não** a amplitude prevista do movimento do navio.

Onda curta pode produzir spray e esforço local ainda que o convés quase não suba. Onda longa e lenta deve erguer também o cargueiro. A frequência de encontro depende da direção e da velocidade. Para fase k·x + ωt usada no projeto, observar |ω + k·v|. Variar rumo mantendo o mesmo mar. A [IMO, MSC.1/Circ.1228, seções 3–4](https://wwwcdn.imo.org/localresources/en/OurWork/Safety/Documents/Stability/MSC.1-CIRC.1228.pdf) descreve perda de estabilidade e balanço em ondas. Seus limiares operacionais não viram regras de Minecraft.

Aproximação inicial de pressão quase estática na superfície incidente. Testar amortecimento contra a velocidade relativa, sem pressão de sucção no ar. Avaliar massa adicional só após medir a resposta e a inércia nativa. Ignorar flexão estrutural, difração completa, radiação e CFD. A própria integral já excita o casco. Somar outra força de onda equivalente criaria energia.

## 5. Forma, velocidade e potência

A resistência tem contribuições viscosas e de geração de ondas. O número de Froude Fn = |U|/√(gL) relaciona velocidade à escala do comprimento na água. A área molhada importa mesmo para uma proa fina. [US Naval Academy, capítulo 7, resistência e potência](https://www.usna.edu/NAOE/_files/documents/Courses/EN400/0207_Chapter_7_Jun20.pdf#page=11). Para o jogo, aproximar a magnitude longitudinal por ½ρU² [Cf S + Cp Af + Cw(Fn) S]. S é pele molhada externa, Af é projeção frontal submersa descontando vazios, e os coeficientes serão ajustados em ensaios. Fazer Cp responder à progressão das seções de entrada e saída. Usar comprimento contínuo representativo, evitando que um único bloco isolado alongue artificialmente o casco. Não impor uma barreira fixa de velocidade.

Medir avanço, deriva e rotação em eixos próprios. Resistência se opõe à velocidade **relativa ao fluido**. Em água parada e sem fonte de potência, a potência total de arrasto deve ser não positiva. Em corrente uniforme, um corpo à deriva tende a acompanhar a corrente. A velocidade de cruzeiro surge quando tração e resistência se equilibram. Comparar também potência de reboque P = R U.

Para hélices, J = U axial/(nD), T = ρ n² D⁴ KT(J) e torque de eixo Q = ρ n² D⁵ KQ(J) em operação avante. n em rotações por segundo e D em unidades de comprimento. [MIT, Marine Propellers, §12.2](https://ocw.mit.edu/courses/2-154-maneuvering-and-control-of-surface-and-underwater-vehicles-13-49-fall-2004/2609f8b1bdebe4566891080afe007f51_1349_notes.pdf#page=59). Usar como tendência. O jogo precisa tratar eixo parado antes da divisão, marcha a ré, ventilação das pás e potência finita. Coeficientes de hélice em água não são medições em lava.

## 6. Construção e limite da fantasia

A quilha organiza o eixo da embarcação, cavernas dão forma transversal e o tabuado fecha o conjunto. O [anexo II da FAO, OIT e IMO sobre construção em madeira](https://www.fao.org/4/i3108e/i3108e.pdf#page=95) orienta a linguagem visual e a ordem do tutorial. A resistência de uma estrutura real depende também de juntas e esforços. O corpo rígido do jogo abstrai essas deformações.

A viscosidade da lava varia com composição e temperatura, como descreve o [USGS sobre resfriamento e mobilidade](https://pubs.usgs.gov/of/1997/0724/report.pdf#page=14). Densidade governa empuxo estático e viscosidade afeta movimento. A navegabilidade por obsidiana, a resistência térmica, o vento zero no Nether e as constantes de lava são ficção deliberada. Não extrapolar a segurança de materiais reais.
