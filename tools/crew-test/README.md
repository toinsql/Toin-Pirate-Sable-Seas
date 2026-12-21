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

O servidor publica no arquivo de relógio apenas a origem local do convés e o tick de partida. O piloto automatizado usa cliques no timão pelo cliente e o pacote normal da ferramenta. O servidor equipa a ferramenta vinculada ao guincho de vante e altera o vento pelo comando do mod. O observador é um segundo processo em modo espectador. As leituras são feitas nos clientes a cada cinco ticks. Compare as linhas com o mesmo tempo de jogo. Não interprete diferenças de estado como latência de rede medida em milissegundos.

O comparador verifica os marcos de manobra, o vínculo do piloto ao navio, a presença de quatro malhas e 26 cabos, as oito escotas, o limite do pano e a ausência de erros de movimento antecipado. O JAR normal deve ser gerado sem o script de inicialização do Gradle.
