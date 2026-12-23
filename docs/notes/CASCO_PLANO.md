# Casco realista · proposta para aprovação

> Aprovado em 23/12/2026 e implementado na 0.5.0. O comportamento entregue e os limites estão em [CASCO.md](CASCO.md).

23/12/2026 · Sable Seas 0.4.0 · `codex/m8-flooding` · **Somente planejamento. Nenhuma etapa física ativada.**

[Mapa do código e outros pedidos](CASCO_LEITURA.md) · [Estudo naval com fontes](CASCO_FISICA.md) · [Oficina com quatro plantas](CASCO_OFICINA.md) · [Roteiro M19 anterior](../../ROADMAP_PROMPTS_M19_PLUS.md)

## A experiência que quero propor

Você lança uma balsa vazia e marca a linha d’água. Ao carregar minério, ela assenta. O mesmo minério no alto torna a volta de uma curva perigosa. Você divide o porão, leva a carga para baixo e compara a mesma travessia. Mais tarde, troca o fundo largo por uma entrada fina. Agora precisa de menos tração em uma faixa de velocidades, mas recebe água pela proa mais cedo. O instrumento mostra a mudança e explica onde mexer.

**O critério central é quanto fluido aquela construção consegue afastar antes de embarcá-lo.** Uma canoa, dois pontões ou uma caixa podem funcionar. Um navio grande continua sujeito à altura local da água. Pode atravessar pequenas ondulações com pouca oscilação, subir numa onda longa e perder estabilidade quando uma crista deixa as extremidades sem apoio.

### O que continua valendo e o que depende de aprovação

| Decisão | Proposta |
|---|---|
| Base M19 já registrada | Reconhecimento automático, construção livre na água, um comportamento padrão, carga distribuída, possibilidade de tombar, M7/M8, manual e inspeção. Sem lastro dedicado ou molde obrigatório. |
| Novos blocos | Peças úteis por geometria, massa e resistência. Madeira vanilla e outros materiais continuam válidos na água. Obsidiana comum também pode flutuar se o volume bastar. |
| Lava | Exigir superfície externa de obsidiana em contato com a lava e hélice de obsidiana válida instalada. Verificar o conjunto antes do lançamento. A hélice parada permite ficar fundeado. Só gira com potência. |
| Falha na lava | Proponho perda progressiva da proteção com aviso e chance de correção. Não destruir blocos automaticamente. Essa regra de jogo precisa de aprovação. |
| Vento | Nether sem vento por padrão. Permitir outras dimensões, biomas e volumes definidos pelo servidor e por outros mods. Preservar marolas e correntes independentes. |
| Ordem | Medir primeiro, testar em paralelo sem aplicar forças, ativar água, validar e só então liberar lava. Os pedidos de animação, guincho e avarias ficam guardados em separado. |

## 1 · Como o casco será reconhecido

**Uma descrição local por navio.** Identificar dimensão, corpo, geração de montagem e revisão de blocos. Usar a estrutura já montada no Sable. Separar pose móvel da geometria para não reconstruir o navio a cada giro. Uma edição, mudança de forma, desmontagem, divisão ou fusão invalida o trecho afetado e a conectividade que depender dele. Não juntar dois navios próximos.

1. Extrair formas físicas, ocupação parcial e faces expostas. Unir caixas sobrepostas antes de medir. Reservar detalhe extra para cunhas, escadas e painéis. Reusar a semântica de passagem de M7/M8 para vedação. Distinguir a fração sólida de uma peça de sua capacidade de fechar uma face.
2. Identificar material, espaços protegidos e exterior comunicante em regiões disjuntas. Aproveitar a análise por camadas de HullInteriorMap e verificar a ligação com o exterior até a soleira mais baixa. Um porão aberto em cima retém água até a borda. Uma ponte entre pontões não transforma o vão em porão. Não usar a caixa envolvente como deslocamento.
3. Guardar em cada compartimento células livres, capacidade, aberturas, ligações e altura de extravasamento. Em inclinação, transformar a posição das entradas para o mundo e testar a passagem real da água. Não tratar o eixo vertical local como gravidade depois de tombar. Sem simular bolhas de ar aprisionadas.
4. Ao perder um bloco, retirar o material perdido e abrir um caminho para o M8. Preservar o espaço ainda acompanhado pelo alagamento durante a entrada. Na união ou divisão, transferir água pelas células comuns, redistribuir excessos por saídas reais e registrar o que voltou ao exterior. Retirar juntos volume virtual e líquido correspondente ao converter uma região inundada em exterior. Nunca apagar água ao remendar.
5. Separar interior seco visual, volume deslocável e superfície de arrasto. Uma parede entre dois porões conta como material uma vez. Não vira pele molhada externa. Abaixo de um convés virado, espaços abertos devem trocar fluido com o exterior.

**Custo.** Compactar trechos homogêneos em colunas ou grupos com volume e primeiro momento. Aceitar grupo inteiro só quando limites conservadores garantirem a mesma condição de contato. Refinar superfície, bordas, aberturas e regiões com variação de onda. Distribuir revisões caras entre ticks com orçamento por dimensão e justiça entre navios. Publicar apenas revisões completas. Não forçar chunks. Dado ausente significa cálculo pendente. Validar em M19.0 a política de manter brevemente a última descrição coerente e devolver o corpo ao caminho anterior se necessário, sem aplicar dois modelos no mesmo passo.

## 2 · Peso e flutuação em cada passo físico

**Primeiro medir o Sable.** Em cópia do mundo, comparar corpo no ar, em água plana e na onda, com e sem contribuição do Sable Seas. Registrar massa, centro, inércia, aceleração livre, Δt físico, número de subpassos, forças nativas, impulsos por ponto e ordem dos eventos. Usar também uma carga excêntrica conhecida. Confirmar se o motor já sustenta volumes, aplica arrasto e transmite peso de jogador ou tanque. A presença de uma classe no JAR não responde essas perguntas. Se não for possível isolar o suporte por corpo e fluido, manter apenas diagnóstico até resolver a integração.

| Contribuição | Regra de contabilidade |
|---|---|
| Blocos, máquinas e peças ocas | Partir do MassTracker e da massa efetiva observada. Calibrar a densidade comum da água contra jangada, ferro maciço e caixa oca. A placa precisa ter massa nativa coerente. |
| Itens e tanques | Medir incrementos ao carregar e esvaziar. Somar só o que falta, em quantidade e posição, com limites para inventários aninhados. Indicar cobertura incompleta. |
| Jogadores, criaturas e corpos externos | Vínculo real de apoio ou montaria, sem duplicar reação de contato. Saltar, desembarcar ou soltar âncora precisa retirar o vínculo. |
| Líquido embarcado | Adotar massa adicionada M19. Cada volume acompanhado pesa uma vez no seu centro. Não descontar também volume por percentual de enchimento. |
| Cargas móveis | Preferir integração nativa de massa, centro e inércia quando suportada. Se só for possível aplicar peso externo, registrar a diferença de resposta inercial e medir antes de aceitar. |

**Ordem proposta**, sujeita ao contrato real dos eventos.

1. Capturar pose, velocidades, revisões, carga e relógio do servidor. Consultar fluido físico na vizinhança. Uma altura Gerstner sobre terra, caverna seca ou ar não cria água. Água calma de lago e rio usa o nível local. Ondas usam a mesma fase incidente do oceano. Amostrar uma vez por instante coerente.
2. Atualizar a entrada e circulação do M8 no intervalo efetivo. Se houver vários subpassos, não gastar a vazão de um tick em cada um. Recalcular centro da água pela gravidade do mundo. Reconciliar peso de alagamento atual com o novo cálculo.
3. Para cada parcela imersa de volume v no ponto p, aplicar conceitualmente F = (0, ρ g v, 0) e momento (p − centro nativo) × F. Somar por fluido, sem sobreposição. Aplicar forças externas faltantes no respectivo ponto. Converter força em impulso por Δt uma única vez. O motor integra posição e rotação.
4. Substituir, no corpo elegível, suporte proporcional à massa, reserva por percentual, descida assistida e alinhamento artificial que competirem com a física. Preservar os demais caminhos. A troca ocorre só em M19.5 após comparação. Contato perdido implica sustentação local zero.
5. Somar resistência relativa, impacto de reentrada limitado, propulsão, leme e tensão dos cabos. Sem puxar o casco para baixo de uma crista nem impor teto de inclinação. Separar estatísticas de cada parcela para detectar duplicidade.

**No cais**, resolver o calado por busca delimitada em água plana, com ajuste de inclinação lateral e longitudinal até equilibrar momentos. Se a borda submergir antes do equilíbrio, indicar entrada de fluido. Se o volume máximo não bastar, indicar sobrecarga. Para casco selado totalmente submerso com equilíbrio neutro, não inventar uma linha d’água única. **Em viagem**, calcular força na pose atual. O resultado do cais nunca reposiciona o navio.

## 3 · Como o mar e a forma mudam a viagem

- Integrar a altura em proa, popa e ambos os bordos, refinando por comprimento de onda e curvatura. Comparar a malha rápida com uma integração densa. Ondas pequenas demais para o orçamento precisam de média espacial estável, evitando que uma fileira de amostras coincida sempre com as cristas.
- Separar subida vertical, arfagem e balanço. Medir amplitude e atraso em relação à onda durante vários ciclos. Medir a altura relativa da água nas bordas, além do movimento do centro. Um navio pouco móvel ainda pode embarcar muita água.
- Para cada região, usar velocidade linear mais rotação no ponto menos corrente e movimento orbital disponíveis. Distinguir avanço, deriva e giro. Preservar a contribuição lateral da quilha e do leme sem repetir o mesmo arrasto. Uma vela alta continua sem introduzir o torque artificial de arfagem já retirado do NAV.
- Medir área molhada, projeções, comprimento de linha d’água e variação de área entre seções. Aplicar a [aproximação de resistência](CASCO_FISICA.md) progressivamente. Comparar casco cheio, entrada gradual, balsa e catamarã com massa e potência iguais. A popa também importa na ré. Não premiar uma ponta sem contato com água.
- Ensaiar primeiro em reboque sem vela. Depois conferir Navigation e SailingMath. Se a assistência compensar toda a perda, convertê-la em orçamento de tração dependente de pano e vento. Preservar inicialmente o limite de aceleração, medir a diferença nas rotas NAV e evitar que o ganho de um formato venha de um bônus arbitrário.

## 4 · Peças propostas

Nomes de trabalho. A fabricação abaixo descreve a progressão, sujeita a uma checagem posterior de recursos e receitas do modpack.

| Peça | Construção e utilidade | Limite |
|---|---|---|
| Forro naval | Tábuas, resina ou vedante disponível e ferragens formam painel lateral orientável. Conservar espaço interno em barcos pequenos | Só a face contínua veda. Modelar encaixe e colisão antes de atribuir volume |
| Canto de bojo | Peça escalonada orientável entre fundo e costado, em madeira e versão de obsidiana | Reduz área frontal em certas montagens, mas também volume. Representar os degraus na física |
| Antepara naval | Painel contínuo com moldura e marcação de lado. Divide porões e limita água livre | Ocupa espaço e pesa. Paredes comuns contínuas também funcionam |
| Placa oca de obsidiana | Duas faces de obsidiana processada com nervuras e câmara fechada. Versão térmica de célula inteira | Massa menor que um cubo maciço, maior que madeira. A câmara interna já integra o volume da peça. Não somar outra célula de ar |
| Passa-eixo de obsidiana | Mancal vedado atravessa a popa e recebe rotação por dentro | Uma abertura comum no lugar do mancal permite entrada. Validar conexão, sentido e proteção térmica |
| Hélice de obsidiana | Cubo mecânico, eixo e pás facetadas de obsidiana. Instalação externa e reversível | Precisa de espaço, fluido e potência. Tração limitada pela rede mecânica |

Preservar a quilha e a pá existentes. Para cada peça nova prever item, formas rotacionadas, textura vanilla, receita, saque, tradução pt_br/en_us, Ponder, massa, dano e testes em montagem/desmontagem. O manual compara material comum e peça especial lado a lado.

## 5 · Lava e hélice

**Fluido real em qualquer dimensão habilitada.** Separar a escolha do fluido da antiga condição de Overworld. No Nether consultar superfície local, profundidade e obstruções. Não transportar a onda do oceano, espuma, névoa, áudio ou balde de água para a lava. Um lago subterrâneo e uma cascata não podem criar um plano infinito. Exigir volume conectado sob a embarcação. Em contato misto, recortar cada célula por fluido e aplicar a regra térmica só à parcela de lava. Não alterar reações vanilla.

**Parecer antes da partida.** Projetar o calado na lava, mostrar em vermelho o primeiro ponto incompatível e verificar todas as faces externas da parte imersa até a margem de projeto, inclusive costuras, quinas, popa e passagens. Permitir obsidiana comum, peças térmicas e equivalentes explicitamente cadastrados como obsidiana pelo modpack. Pintura ou aparência Copycat não comprova material. Convés seco e máquinas internas podem ser de outro material. Uma tira de obsidiana sob um casco de madeira não basta.

**Em operação.** Exigir uma hélice de obsidiana funcional instalada no mesmo corpo e conectada ao conjunto, mesmo com eixo parado. Desligar a força motriz não remove empuxo. Ao perder a hélice ou expor material incompatível durante a viagem, avisar, cortar tração inválida e reduzir gradualmente a parcela de suporte térmico ao longo de uma janela de resgate a calibrar. Recuperar gradualmente após reparo. Um barco que já entra incompatível não ganha essa janela. Persistir a falha para impedir reinício por recarga. Furo em obsidiana válida admite lava no compartimento pelo M8 adaptado, sem descontar novamente o mesmo volume. Distinguir falha de equipamento de inundação.

**Propulsão.** Estudar o comportamento das hélices pequenas do Aeronautics e criar a versão naval com eixo Create, sentido reversível, custo de esforço e raio físico. Amostrar a fração do disco na lava. Sem rotação, em ar ou com pás bloqueadas, tração zero. Menos imersão reduz tração suavemente. Aplicar no cubo, de modo que dois eixos assimétricos possam manobrar. Respeitar potência e evitar duplicar fluxo de ar da hélice original. Conferir a autoridade do leme na lava e em baixa velocidade. A densidade de jogo pode dar mais suporte que a água e a resistência deve exigir mais potência. Testar partida, ré, curva, parada e retorno à margem sem vento.

**Interior.** Estender o armazenamento com identidade do fluido, migração de saves antigos como água, visual, calor, contato e dano compatíveis. Nunca encher balde de madeira com lava. Propor remendo térmico de obsidiana e retirada por equipamento compatível. Na primeira versão, impedir mistura na mesma célula e informar bloqueio, sem converter líquidos ou apagar volume. Ensaiar fogo vanilla, imunidades, passageiros, troca de dimensão, descarregamento e servidor dedicado. Sem um caminho de recuperação legível, não liberar a viagem.

## 6 · Vento configurável e integração

Uma consulta comum recebe dimensão, coordenadas mundiais do ponto, bioma e instante. Retorna vetor efetivo e motivo de calmaria. A transformação do sublevel deve ocorrer antes da consulta. Usar posição da vela para força e do ouvinte para áudio. Navio comprido pode cruzar uma fronteira aos poucos.

| Regra proposta | Exemplo de resultado |
|---|---|
| Padrão dimensional sem vento | minecraft:the_nether retorna zero mesmo em tempestade |
| Bioma por identificador ou tag e dimensão opcional | Um conjunto de cavernas permanece calmo sem zerar o oceano vizinho |
| Volume por dimensão e limites x/y/z | Dentro de um porto fechado as velas param. Acima do teto o vento volta |
| Integração de servidor | Outro mod registra um provedor identificado que pode bloquear ou atenuar o vento e invalidar uma região ao mudar uma máquina |

Configuração persistente de servidor e regras recarregáveis por dados. Proposta de precedência simples. Qualquer bloqueio ganha. Entre atenuações usar o menor fator limitado a 0–1. Sem regra, usar RegionalSea e rajadas atuais. Desativar a regra padrão do Nether deve ser opção explícita. Validar identificadores, limites e números finitos. Em erro manter a última configuração íntegra. Indexar volumes por dimensão e região. Não carregar chunks nem consultar o provedor por vértice.

Sincronizar revisão e regras estáticas ao entrar, trocar dimensão e recarregar. Para decisões externas dinâmicas, replicar resultado local necessário ao observador e às velas acompanhadas. Servidor valida a força. Aplicar a Navigation.wind, RigMotion, RigRenderer, RigEntity, SeaWindSound, WindTrails, indicadores e assistência. Verificar divisões por zero. Em calmaria, movimento próprio ainda pode criar vento aparente e arrasto no pano, jamais aceleração gratuita. A ondulação vinda de fora pode entrar no porto. Não zerar globalmente OceanConfig para silenciar uma vela.

## 7 · Como o jogador aprende

Integrar o diagnóstico à ferramenta do timão e ao instrumento M19 para uso no cais. Primeira tela com calado à frente e atrás, borda mais baixa, carga adicional até a margem escolhida, tendência de inclinação e uma ação concreta. Segunda tela com corte do navio, linha d’água, centros G/B, mapa de entradas, arrasto por direção, vento e habilitação térmica. Exibir estimativa, leitura pendente e cobertura de carga desconhecida claramente. Não divulgar inventários.

> **Popa baixa**
>
> A água está a 0,4 bloco da abertura traseira. Mova a carga para a frente ou feche a abertura.
>
> **Teste no cais** · Compare as marcas de calado antes e depois.

O manual fabricável usa a [oficina](CASCO_OFICINA.md), com vistas por camada, espelhamento, contagem de peças e erros deliberados para corrigir. Só publicar exemplos reproduzidos com massas medidas.

## 8 · Sequência de execução e critérios de passagem

Esta proposta complementa o roteiro anterior. Os códigos V e L abaixo são etapas candidatas. Nenhum deles é uma entrega atual.

| Etapa futura | Evidência exigida para avançar |
|---|---|
| M19.0 · contrato e linha de base | Isolar contribuições nativas, escala, tempo e ponto de aplicação. Registrar rota da 0.4.0 em mundo copiado. Bloquear ativação se houver força sem dono |
| M19.1–2 · geometria e carga | Plantas A–D, formas parciais, vãos, abertura, edição sem mudar limites externos, carga e passageiros espelhados. Protótipos das peças com massas verificadas |
| M19.3–4 · cálculo e M8 | Executar sem força nova, comparar volumes, momentos e vazões. Preservar água ao reparar, salvar, virar e separar compartimentos |
| M19.5–6 · água e resistência | Um único caminho de força. Ensaiar onda, reboque, vela e leme. Confirmar recuperação e tombamento sem correção forçada |
| M19.7–9 · inspeção, manual e regressões | Reproduzir projetos, comparar estimativa com viagem, validar costa, rio, lago, shaders, tripulação e custo |
| V · vento | Zero no Nether, bioma e porto. Testar provedor externo, troca de regra, reconexão e fronteira com duas velas. Pode ser desenvolvido após definir a consulta ambiental |
| L1 · fluido e peças térmicas | Validar contato por fluido, casco de obsidiana, equipamento e falhas em diagnóstico. Repetir testes de água |
| L2 · movimento e emergência | Circuito no Nether sem vento, propulsão e alagamento funcionais, recuperação, servidor dedicado e migração. Atualizar manual e inspeção |

### Matriz mínima de aprovação técnica

- **Estática.** Cubo de volume 8 a meia imersão em ρ = g = 1 gera força 4 para qualquer massa fixa na mesma pose. Massa 16 afunda. Caixa A equilibrada em 2. Vão da C excluído. Planta D pesada afunda quando preenchida. Exigir exatidão numérica nos prismas alinhados e propor erro de até 2% do volume total contra referência densa nas peças inclinadas. Medir também erro de momento.
- **Estabilidade.** Mover carga espelhada inverte o sinal do momento. O exemplo de mastro troca o sinal de GM. Verificar ângulos de 0°, 5°, 15°, 30°, 60°, 90° e 180°, entrada pela borda e saída de água. Corpo virado não recebe impulso arbitrário de retorno.
- **Ondas.** Mesmo casco e depois três tamanhos com λ/L de 0,25, 1, 2 e 4, mar de frente, través e popa, parado e em marcha. Comparar com a integral do caderno. Registrar amplitude, atraso, torque, água embarcada e picos. Elevar lentamente um plano de água em um bloco deve elevar aproximadamente um bloco qualquer casco flutuante livre após acomodação.
- **Avaria.** Mesma brecha em profundidades diferentes, porão dividido e aberto, balde, reparo e reabertura. Conferir balanço de volume por tick e massa final. Enchimento de 65% não deve produzir salto no novo modelo.
- **Navegação.** Resistência dissipa energia em água parada. Cronometrar reboque, desaceleração, raio de curva, deriva, cruzeiro com área de pano igual e retorno em corrente. Isolar mudanças de assistência e de casco.
- **Lava.** Comparar madeira, revestimento incompleto, obsidiana sem hélice, hélice desligada, hélice fora do fluido, casco íntegro, avaria e sobrecarga. Verificar que o suporte nativo não contorne a condição térmica.
- **Operação.** Cópia de mundo 0.4.0, edição em massa, descarregamento, remontagem, cliente integrado e dedicado com piloto e observador. Medir 0, 1, 4 e 8 navios em rotas idênticas com aquecimento e três repetições. Registrar MSPT e tempo de quadro mediano/p95/p99, TPS, memória, alocações, rede, amostras e tempo de reconstrução. Proposta inicial de orçamento incremental para quatro navios de referência de até 2 ms no p95 do tick de servidor contra a mesma cena base, mantendo 20 TPS. Revisar com hardware e medições de M19.0. Preservar cenários OPT2 e comparar com e sem shader.

**Ponto de decisão.** A recomendação é aprovar primeiro o contrato e as provas em água. A exigência térmica, a janela de resgate, as peças e as regras de vento podem ser revistas separadamente. Não houve alteração de versão, execução de física ou geração de JAR nesta fase.
