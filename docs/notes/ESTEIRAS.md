# Esteiras próprias do Sable Seas

![Espuma junto ao casco, duas faixas brancas e água aerada na curva](ESTEIRAS-manobra.png)

## O que acontece na água

O brigue desloca água na proa, a espuma acompanha o costado e a popa deixa duas faixas que se afastam uma da outra. A região entre as faixas fica mais clara e recupera a cor do bioma gradualmente. A textura de espuma do oceano produz as bolhas e as falhas nas bordas. A captura acima mostra o percurso da embarcação durante a curva.

![Vista da proa após a manobra](ESTEIRAS-proa.png)

- O efeito é visual, local a cada cliente e restrito às colunas com superfície de ondas no mundo principal. A altura de Gerstner, as forças no casco e o alagamento permanecem iguais.
- O contorno usa a borda externa da máscara de casco já calculada. Jangadas sem interior seco usam a largura dos limites locais para a esteira. Barcos vanilla e jogadores recebem rastros menores. Espectadores e passageiros não geram um segundo rastro.
- A cada tick, o histórico preserva a orientação de saída de cada amostra no mundo. Uma correção do relógio de rede não apaga os pontos anteriores. Uma mudança de nível limpa o campo. Saltos de posição não criam uma linha entre a origem e o destino.
- O campo local de 256 × 256 usa dois vetores de valores de ponto flutuante, totalizando 512 KiB. Há até 32 fontes e 128 amostras por fonte. Os pontos expiram em até 700 ticks. A atualização da região clara espaça as amostras de acordo com o raio, pois ela é mais larga que as cristas.
- A água recebe a tonalidade e a espuma pela própria malha do oceano. O desenho aproveita a luz, o recorte do casco e a textura existentes. Não há novos pacotes de rede ou partículas por bloco. O JAR do Wakes e a ponte de integração foram retirados.

## Verificação em 21/12/2026

A travessia automatizada em mar aberto usou um brigue de 557 blocos com quatro velas e 26 cabos. O teste incluiu curvas, contraleme, variação de vento e recolhimento de uma vela. A gravação sem pack em 854 × 480 cobre 35,3 segundos de jogo. O navio avançou 55,26 blocos até o tick 720. As imagens desta página são capturas do jogo.

![Esteiras em Super Duper Vanilla com reflexo direto do sol](ESTEIRAS-sdv.png)

Com Iris 1.8.14-beta.1, Sodium 0.8.13 e Super Duper Vanilla 1.3.8, a entrada no mundo recriou a pipeline da mesma dimensão. A versão anterior perdia o registro das quatro fontes de shader e recorria à espuma básica. Após separar o ciclo das fontes e o das ligações de GPU, as 18 amostras registraram `sdv=true`. A distância de renderização foi de nove chunks. O brilho direto do sol e a névoa do pack reduzem o contraste das bolhas. [Registro das duas travessias](ESTEIRAS.txt)

No teste isolado da rasterização em Java 21, cada fonte simulada avançou 0,1 bloco por tick com meia boca de 4,5 blocos. Foram 400 ticks de aquecimento e 600 de medição por cenário.

| Fontes | Média por tick | Mediana | P95 |
| ---: | ---: | ---: | ---: |
| 1 | 0,052 ms | 0,050 ms | 0,067 ms |
| 8 | 0,333 ms | 0,327 ms | 0,445 ms |
| 32 | 1,218 ms | 1,254 ms | 1,778 ms |

O [ensaio de CPU](../../tools/performance/TrailBench.java) mede a geração do campo e exclui a descoberta das entidades, a máscara do casco, o desenho e a GPU. A medição de FPS com uma frota completa segue pendente.

## Reproduzir

Com Java 21, use uma raiz de QA separada para cada modo. O ensaio cria um mundo novo. Execute apenas quando não houver outra instância de teste do Minecraft.

```powershell
./gradlew.bat -I tools/verify-navigation.gradle -PnavigationTestRoot=F:/SableSeas-QA-7dc21b4/wakeqa -PseaTrial -PtrailView runNavigationGallery --offline --no-daemon
```

Acrescente `-PseaMovie` para capturar a sequência. As imagens ficam em `gallery/screenshots`. Para Super Duper Vanilla, use outra raiz com Iris e Sodium em `gallery/mods`, o ZIP do pack em `gallery/shaderpacks` e o pack habilitado em `gallery/config/iris.properties`. Confira `sdv=true` nas linhas `TRAIL`. O campo `cells` conta os pontos com densidade de espuma acima de 0,05. O campo `wash` conta os pontos de água aerada com pouca espuma branca.
