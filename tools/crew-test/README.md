# Ensaio de dois clientes

Use JDK 21 e PowerShell na raiz do projeto. Escolha uma pasta vazia para o teste. O servidor local ouve em 127.0.0.1 na porta 25584 com autenticação externa desabilitada. A preparação escreve opções, mods e propriedades de teste. Não aponte para um servidor existente.

```powershell
$root = 'F:/SableSeas-Crew'
./gradlew.bat -I tools/verify-crew.gradle "-PcrewRoot=$root" runCrewBridge runCrewPilot runCrewObserver --offline --no-daemon
```

A preparação gera os arquivos de inicialização. O operador deve ter aceitado a [EULA](https://www.minecraft.net/pt-br/eula) em `Bridge/eula.txt` da pasta escolhida. O lançador confere o arquivo sem modificá-lo.

```powershell
./tools/run-crew.ps1 -CrewRoot $root -TrialId rota1
```

Cada execução exige um identificador novo. Aguarde a saída dos três processos. Para interromper o ensaio crie `stop.txt` na pasta de teste. Retire esse marcador antes de outro ensaio. Os logs usam o identificador da rota e as fotos de cada cliente ficam em `screenshots`.

```powershell
python tools/crew-test/compare.py $root rota1 "$root/rota1.csv"
./gradlew.bat test build --offline --no-daemon
```

## Atraso, remontagem e avarias

Para incluir 90 ms por sentido nos dois protocolos, acrescente `-PcrewLag` ao Gradle da preparação. Em outro terminal execute `python tools/crew-test/lag.py 90` antes do lançador. A ponte local TCP e UDP usa 25585 e encaminha para 25584. Aguarde os dois registros TCP e dois UDP. A ponte sai após dez minutos. Faça a comparação apenas quando o servidor terminar.

O teste desmonta com `SubLevelAssemblyHelper.moveBlocks` sem giro e remonta antes de pilotar. A ferramenta é selecionada antes da desmontagem. Depois da navegação, instala a roda do Simulated, comanda seu ângulo pelo servidor, dispara uma flecha e reproduz a perda de tábuas pela rotina de dano e remoção. O ensaio antecipa só o relógio do combate para testar a reconstrução em sobrevivência. A segunda brecha usa o fluxo do porão sem comando de enchimento.

O servidor publica no arquivo de relógio apenas a origem local do convés e o tick de partida. O piloto automatizado usa cliques no timão pelo cliente e o pacote normal da ferramenta. O servidor equipa a ferramenta vinculada ao guincho de vante e altera o vento pelo comando do mod. O observador é um segundo processo em modo espectador. As leituras são feitas nos clientes a cada cinco ticks. Compare as linhas com o mesmo tempo de jogo. Não interprete diferenças de estado como latência de rede medida em milissegundos.

O comparador verifica os marcos de manobra, o vínculo do piloto ao navio, a presença de quatro malhas e 26 cabos, as oito escotas, o limite do pano e a ausência de erros de movimento antecipado. O JAR normal deve ser gerado sem o script de inicialização do Gradle.

## Duelo com perda de datagramas

Use Java 21 e uma raiz de QA dedicada com a EULA aceita pelo responsável. A preparação copia Create Big Cannons 5.11.7 e Ritchie's Projectile Lib 2.1.2 da pasta indicada para as três instâncias. Esses arquivos permanecem nas pastas de teste. Use um identificador novo por rodada.

```powershell
$root = 'F:/SableSeas-QA-7dc21b4'
./gradlew.bat -I tools/verify-crew.gradle -PcrewLag "-PcrewRoot=$root" "-PcrewDuel=C:/Projetos/Mod/Create-High-Seas-Toin/run/mods" runCrewBridge runCrewPilot runCrewObserver --offline --no-daemon
# Em outro terminal, na raiz do projeto
python tools/crew-test/lag.py 70 10
# No terminal original
./tools/run-crew.ps1 -CrewRoot $root -TrialId duel3
# Após o encerramento dos três processos
python tools/crew-test/duel.py $root duel3 docs/notes/NAV-duel.csv
```

A ponte atrasa TCP e UDP em 70 ms por sentido. Descarta cada décimo datagrama UDP por cliente e sentido e registra contadores a cada 50 datagramas. O piloto usa o manipulador do Simulated para segurar e girar a roda. O observador acompanha em espectador. O segundo navio segue a vela com leme neutro. A automação coloca cinco cartuchos perfurantes na fila de cada culatra e ativa montagem e disparo por redstone. O CBC calcula a trajetória e a penetração. Só o relógio de combate do primeiro navio é adiantado para a segunda tentativa de reparo.
