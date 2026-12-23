# Costa do oceano quente em 0.3.3

Em 23/12/2026, o MQDK executou `qa.py run F:/Minecraft/SableSeas-MQDK-Coast-033 runClient --out F:/Minecraft/SableSeas-MQDK-Coast-033/mqdk01 --timeout 700`. O cliente anterior fechou sozinho antes do ensaio. A verificação de instância foi repetida imediatamente antes do lançamento. O JAR em mods tem o mesmo SHA-256 da entrega. O cliente terminou com código zero.

Minecraft 1.21.1, NeoForge 21.1.244, HIGH, 10 chunks, sem pacote de shaders, 854 × 480. Mundo novo de seed 771, oceano quente junto ao deserto, referência X −3184 e Z 13864. Câmera em modo espectador a Y 69, olhando para sul com inclinação de 10°. Foram 25 posições em passos de 8 blocos, com pausa para carregar o terreno, de 24 até 120 blocos da referência e de volta. A distância é até a referência fixa, não até cada ponto da praia.

[Ida a 80 blocos](07-080.png) · [Extremo a 120](12-120.png) · [Volta a 80](17-080.png)

Não observei o retângulo azul da imagem original. Nas 12 distâncias repetidas, as contagens de ida e volta coincidiram. Em 4 das 4.870 leituras de água, a grade interpolada retornou azul padrão onde a consulta pontual de bioma dava outra cor. Os quatro quadros de 80 e 88 blocos foram inspecionados visualmente. Uma leitura pontual da grade não equivale à cor final de uma face. A primeira captura mostra terreno lateral ainda carregando. A região monitorada à frente não teve chunks ausentes nas medições. O teste não valida o mundo original nem o comportamento durante a falta de chunks.

Como conferência auxiliar em todos os PNGs, a maior sequência horizontal com B − G > 38, G − R > 12 e R < 100 foi de 37 pixels entre as linhas 202 e 315, contra 250 na referência entre as linhas 200 e 229. Essa seleção também pode incluir coral ou sombra. Não é critério universal de cor.

Laboratório local em `F:/Minecraft/SableSeas-MQDK-Coast-033`. O cenário está em `cenarios.json`, a coleta em `src/main/java/qa/Coast.java`, o relatório em `mqdk01/report.json` e as imagens em `run/screenshots`.

No log, `default` conta azul padrão na grade, `real` conta azul padrão no bioma e `wrong` conta a primeira condição sem a segunda.

```text
COAST target -3184 13864 rgb=43d5ee seed=771
COAST 00-024 missing=0 n=25 default=0 real=2 wrong=0
COAST 01-032 missing=0 n=42 default=1 real=4 wrong=0
COAST 02-040 missing=0 n=63 default=2 real=6 wrong=0
COAST 03-048 missing=0 n=88 default=3 real=9 wrong=0
COAST 04-056 missing=0 n=116 default=5 real=12 wrong=0
COAST 05-064 missing=0 n=148 default=7 real=15 wrong=0
COAST 06-072 missing=0 n=185 default=10 real=19 wrong=0
COAST 07-080 missing=0 n=226 default=15 real=23 wrong=1
COAST 08-088 missing=0 n=268 default=19 real=26 wrong=1
COAST 09-096 missing=0 n=310 default=21 real=31 wrong=0
COAST 10-104 missing=0 n=352 default=23 real=34 wrong=0
COAST 11-112 missing=0 n=394 default=23 real=34 wrong=0
COAST 12-120 missing=0 n=436 default=23 real=34 wrong=0
COAST 13-112 missing=0 n=394 default=23 real=34 wrong=0
COAST 14-104 missing=0 n=352 default=23 real=34 wrong=0
COAST 15-096 missing=0 n=310 default=21 real=31 wrong=0
COAST 16-088 missing=0 n=268 default=19 real=26 wrong=1
COAST 17-080 missing=0 n=226 default=15 real=23 wrong=1
COAST 18-072 missing=0 n=185 default=10 real=19 wrong=0
COAST 19-064 missing=0 n=148 default=7 real=15 wrong=0
COAST 20-056 missing=0 n=116 default=5 real=12 wrong=0
COAST 21-048 missing=0 n=88 default=3 real=9 wrong=0
COAST 22-040 missing=0 n=63 default=2 real=6 wrong=0
COAST 23-032 missing=0 n=42 default=1 real=4 wrong=0
COAST 24-024 missing=0 n=25 default=0 real=2 wrong=0
```

## Comparação das capturas

| Distância | Afastamento | Retorno |
| --- | --- | --- |
| 24 blocos | ![Ida](00-024.png) | ![Volta](24-024.png) |
| 32 blocos | ![Ida](01-032.png) | ![Volta](23-032.png) |
| 40 blocos | ![Ida](02-040.png) | ![Volta](22-040.png) |
| 48 blocos | ![Ida](03-048.png) | ![Volta](21-048.png) |
| 56 blocos | ![Ida](04-056.png) | ![Volta](20-056.png) |
| 64 blocos | ![Ida](05-064.png) | ![Volta](19-064.png) |
| 72 blocos | ![Ida](06-072.png) | ![Volta](18-072.png) |
| 80 blocos | ![Ida](07-080.png) | ![Volta](17-080.png) |
| 88 blocos | ![Ida](08-088.png) | ![Volta](16-088.png) |
| 96 blocos | ![Ida](09-096.png) | ![Volta](15-096.png) |
| 104 blocos | ![Ida](10-104.png) | ![Volta](14-104.png) |
| 112 blocos | ![Ida](11-112.png) | ![Volta](13-112.png) |

### Inversão aos 120 blocos

![Ponto mais distante](12-120.png)
