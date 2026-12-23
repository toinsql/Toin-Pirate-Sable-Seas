# Compatibilidade dos shaders do Sable Seas

22/12/2026 · branch `codex/m8-flooding` · versão 0.3.2

## Retomada

Leia AGENTS.md, CONTEXT.md, PROGRESSO_DOS_CHATS.md e o estado abaixo. Veja `git status -sb` e `git diff` antes de editar. A investigação começou no [chat de navegação](thread://01a2944b-522b-71b2-8823-9ef5c1401227?hostId=local). A [retomada dos testes](thread://01a29fa3-67fa-7843-8c67-799a3f603810?hostId=local) entregou a 0.3.0.

**Exigência do jogador** — espere todo Minecraft fechar antes de qualquer teste, inclusive Gradle. Não feche o jogo de outra pessoa ou de outro chat. Execute um pacote por vez, sempre no preset mais leve. Se outro cliente aparecer durante uma rodada, encerre apenas a sua instância de QA identificada pelo diretório e descarte essa execução. Não altere a instalação do jogador, run/config, run/mods, run/shaderpacks ou o ZIP original.

## Reflexos e estabilidade da água na 0.3.2

Em 22/12/2026 a fila terminou com 90/90 amostras ativas e protegidas, WIND VERIFIED e FILL true nos cinco pacotes mínimos. Os IDs e perfis abaixo correspondem à tabela histórica de versões dos pacotes. Descartadas pho52, pho53 e rei51 por sobreposição. pho51 validou uma primeira posição da câmera. A galeria local `F:/SableSeas-QA-7dc21b4/reflexos-032.html` permite avançar entre as imagens originais `<ID>/gallery/screenshots/glint*.png`. Na mesma pasta, confira sea225 para a esteira e sea305 para a vista rasante.

A espuma posterior à iluminação agora usa composição de tela (screen) por canal, com cobertura pré-multiplicada e alfa de destino preservado. Um canal já saturado permanece saturado. O jogo sem shader conserva a mistura alfa comum. No Photon 1.4, o oceano do mod usa eixos horizontais fixos para a textura de ondulações. Isso impede a troca de água parada por correnteza de uma face para outra e a inversão da normal em cristas. O mar e o alagamento evitam a segunda animação e a conversão de coordenadas relativas em absolutas e de volta. A água comum continua seguindo o programa do pacote.

Entre os ticks 248 e 258 a câmera fica parada. O registro GLINT compara uma janela de 384 × 192 pixels antes e depois do passe de espuma em AFTER_LEVEL. Considera claro o pixel com soma RGB normalizada acima de 2,4, alterado se a variação absoluta exceder 0,01 e escurecido se a queda superar 0,015. Cada rodada com shader produziu 11 leituras. A quantidade de PNGs pode ser menor conforme os ticks do cliente. Os totais contam amostras acumuladas, inclusive pixels repetidos em quadros diferentes.

| Pacote | Rodada | Amostras claras alteradas | Escurecidas | Verificação |
| --- | --- | ---: | ---: | --- |
| Photon low | pho54 | 24.766 | 0 | Ondulações contínuas na sequência fixa e na vista rasante. |
| Reimagined POTATO | rei52 | 99.886 | 0 | Reflexo visível através da esteira. |
| Unbound POTATO | unb51 | 84.525 | 0 | Reflexo visível através da esteira. |
| E-LITE no_effects | elt51 | — | — | REFLECTION_SLIDER=0. Nenhum pixel atingiu o limiar de brilho na área. |
| SDV POTATO | sdv51 | — | — | Espuma integrada ao material, sem alterações no passe tardio. Inspeção visual. |
| Sem shader | sea51 | — | — | Controle visual da esteira e das cristas. |

A avaliação do tremor é visual e limitada à travessia individual no perfil mínimo. O teste não mede a frequência de cintilação em outros cenários. Build com 482 JUnit sem exclusões, incluindo localMarinePacks. Nome e TOML confirmam 0.3.2, CRC íntegro, sem galeria, SeaTrial ou ZIPs. SHA-256 `90f1a59679394bf7ac0687ea1b7a894c25effd1e4c1dc290799d76ef5abf2626`.

## Regressões da versão 0.3.1

O teste de navegação agora usa luz baixa para expor reflexos. Em `sea65.png` e `cable.png`, procure o guincho, o cabo real do Simulated, o conector e o arenito através da superfície. Confirme `SUBMERGED ROPE true`. Em `sea225.png` procure degraus na água clara entre as duas faixas da esteira. Em `sea305.png` procure triângulos nas ondas contra o horizonte. Em `sea465.png` procure manchas quadradas na vela. Compare o convés seco e alagado nas mesmas tomadas da 0.3.0.

O alagamento mantém a transformação do casco intacta e descarta vértices pendentes de um passe interrompido. Com Iris usa a textura de água parada do oceano também durante a entrada. No SDV, o passe de alagamento exclui o realce da textura e conserva a transparência nas bordas. A espuma reduz o brilho especular conforme a cobertura, e a vela usa normais interpoladas. Nos demais pacotes, a espuma sai após a composição do mundo. A malha do oceano aceita os dois lados das cristas. Sem shader, o lote sólido dos cabos é enviado antes da água e a máscara de água aerada independe da espuma branca.

Para repetir uma cena nesta máquina, prepare as variáveis da seção de ambiente e execute `& "$q/qa31.ps1" $id $slug` com ID inédito. O script usa `guard31.gradle` e `onlyOne.ps1`. Use o slug do pacote para a travessia com Iris, `plain` para a travessia sem shader, `static` para o piloto e os ícones e `unit` para o servidor de GameTests. Descarte qualquer rodada com arquivo `build/<ID>.discard`, log incompleto ou Iris desativado durante um teste de shader.

### Resultado da 0.3.1

Fila concluída em 22/12. As versões e IDs de água são os da tabela histórica. A galeria comparativa local fica em `F:/SableSeas-QA-7dc21b4/galeria-031/index.html`. Cada rodada aceita tem 20 PNGs em `F:/SableSeas-QA-7dc21b4/<ID>/gallery/screenshots`. Consulte `build/<ID>.log`.

| Pacote | Perfil | Rodada | Observação |
| --- | --- | --- | --- |
| SDV | POTATO | sdv43 | Tábuas visíveis no alagamento. Reflexo solar intenso no mar, espuma difusa e iluminação mais suave no pano. |
| Reimagined | POTATO | rei41 | Água rasa discreta. Compare 585 e 665. |
| Photon | low | pho42 | Sem triângulos visíveis na tomada rente às ondas. |
| E-LITE | no_effects | elt42 | Espuma concentrada nas cristas e na esteira. Sem o aviso de textura de elt41. |
| Unbound | POTATO | unb42 | Cabo submerso visível e duas faixas na popa. |
| Sem shader | — | sea42 | Cabo e arenito sob a espuma. A água clara acompanha a esteira sem o corte retangular da referência. |

Os cinco pacotes somaram 90/90 amostras ativas e protegidas, com WIND VERIFIED e FILL true. O SDV registrou 15 alterações com uniforms e sampler ativos. Nenhum fallback aceito. pho41 e sdv42 tiveram sobreposição e unb41 foi interrompida. A captura antecipada do cabo em sea41 precedeu o carregamento do terreno. Em sea42 e elt42 afastamos o cabo e adiamos cable.png até o tick 85. A sonda de vento em 405 é exclusiva dos shaders. Com o jogo base a cena mostra apenas o vento ambiente.

O teste estático rig41 confirmou os limites de 85° e 65°, os ícones e a pose do piloto. nav42 passou nos 11 GameTests. A build normal passou nos 482 JUnit sem exclusões. Para incluir os dois testes antigos, defina `$env:SABLESEAS_SDV_138 = (Resolve-Path "build/visibility-smoke/shaderpacks/superDuperVanilla (1).zip").Path` quando essa cópia do SDV 1.3.8 estiver disponível. Versão 0.3.1 confirmada no nome e no TOML. CRC íntegro, sem galeria, SeaTrial ou ZIPs. SHA-256 `9f6c86698354bd3ca5c1ce01446a53f0010078b28698ba00f32bb0066523fb17`.

A mancha deslocada junto ao barco de blocos de comando não foi reproduzida no brigue. Confirmar no mundo original. A luminosidade do alagamento varia por pacote e a espuma pode ocultar parcialmente os cabos. Restam a troca de shader na mesma sessão, o multiplayer e os perfis superiores.

## Histórico da fila 0.3.0

Fila concluída em 22/12. A anterior parou após pho30. As cinco travessias abaixo têm 18 registros PACK ativos cada, 19 capturas por pasta, FILL true, WIND VERIFIED e salvamento completo. Os perfis foram confirmados no Iris sem opções extras. Os logs ficam em `build/<ID>.log` e os originais em `F:/SableSeas-QA-7dc21b4/<ID>/gallery/screenshots`. Para comparar, abra sea225, sea405, sea585, sea665 e sea745 em cada pasta.

| Pacote e versão oficial no Modrinth | Perfil mínimo | ID de água | Rodada final |
| --- | --- | ---: | --- |
| [Super Duper Vanilla 1.3.9.h2](https://modrinth.com/shader/super-duper-vanilla/version/m7R51bAE) | POTATO | 11102 | sdv37 |
| [Complementary Reimagined r5.10.1](https://modrinth.com/shader/complementary-reimagined/version/fokAwHpM) | POTATO | 32000 | rei33 |
| [Photon v1.4](https://modrinth.com/shader/photon-shader/version/BnGklH5y) | low | 10001 | pho34 |
| [E-LITE 5.1.5](https://modrinth.com/shader/lite-shaders/version/gfNItgXw) | no_effects | 10008 | elt32 |
| [Complementary Unbound r5.10.1](https://modrinth.com/shader/complementary-unbound/version/6R8q1g3h) | POTATO | 32000 | unb33 |

Os cinco ZIPs foram baixados pela API oficial e conferidos por SHA-512. A pasta `F:\SableSeas-QA-7dc21b4\packs20` contém os ZIPs renomeados pelo slug e os JSONs com metadados do Modrinth. O script local profile.py gera a configuração a partir do primeiro perfil de shaders.properties, conferido manualmente como o mínimo para estas cinco versões. Não assuma a mesma ordem em versões futuras. O perfil no log do Iris é a confirmação final.

### Diagnóstico

- Descartados sdv30 (sobreposição e fallback por redefinição de depthtex1), sdv31, sdv34 e unb32 (sobreposição). O helper sdv_marine.glsl já declara depthtex1. A pasta elt30 foi só preparada. pho30 saiu antes de registrar PACK. Um BUILD SUCCESSFUL sozinho não valida a rodada.
- rei30 e sdv32 não validaram o vento. O Iris pode adiar endBatch(tipo) e restaurar o framebuffer principal antes da leitura. sdv33 e rei32 confirmaram a medição isolada anterior à correção do céu.
- O vento ambiente e das velas agora usa vértices brancos com transparência, após a composição do mundo em AFTER_LEVEL, antes da limpeza de profundidade da mão. A comparação lê o mesmo anexo antes e depois do lote isolado. As pontas translúcidas deixam aparecer a cor do fundo. A opção de partículas mínimas e a câmera submersa continuam ocultando as rajadas naturais.
- Em sdv32 e sdv33 o convés alagado ficou branco. O 1.3.9.h2 substituiu edgeBrightness por uma expressão direta. A adaptação impede a espuma de margem só no alagamento. sdv35 já mostra as tábuas sob a água. A esteira também precisa considerar a máscara de ar mesmo sem espuma de crista.

- Em pho32 havia células de esteira sem espuma visível na imagem aérea. Em pho33 o lote recortado foi desenhado depois da composição e em pho34 recebeu atenuação entre 40% e 80% do alcance horizontal. A água rasa no convés tem pouco contraste nesse perfil. No E-LITE há forte contraste entre as faces da vela.
- Em sdv36 o shader já aceitava a esteira sem crista, mas a malha ainda cortava a máscara nos quadrados sem espuma branca. sdv37 separa as duas condições também nos vértices.

## Ambiente e execução

Windows, PowerShell, Java 21, Minecraft 1.21.1, NeoForge 21.1.244, Iris 1.8.14-beta.1, Sodium 0.8.13. Execute na raiz do projeto. Os scripts locais no F pertencem a esta máquina. Confira a presença de onlyOne.gradle, onlyOne.ps1, wake.gradle e packs20/profile.py. O monitor local qaResume.ps1 recebe ID e slug, chama profile.py e interrompe o cliente da pasta identificada se houver sobreposição. O exemplo manual abaixo exige monitorar os processos também durante a rodada. O onlyOne.gradle usa build isolado e chama a espera outra vez imediatamente antes do Java do cliente. O .ps1 é conservador e também espera VMs Java que não reconhece. Se demorar, inspecione os processos sem encerrar nada.

```powershell
$q = 'F:/SableSeas-QA-7dc21b4'
$env:JAVA_HOME = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot'
$env:Path = "$env:JAVA_HOME/bin;" + $env:Path
$env:TEMP = $q
$env:TMP = $q
$env:SABLESEAS_PACKS = "$q/packs20"
Get-Process java* -ErrorAction SilentlyContinue | Select-Object Id,MainWindowTitle
Get-ChildItem "$q/packs20" -Name
```

Use um ID novo por execução. Para trocar de pacote, substitua o slug e o ID pelas linhas da tabela. O slug é o segmento após /shader/ na URL. Guarde o mesmo terminal para manter as variáveis.

```powershell
$slug = 'super-duper-vanilla'
$id = 'sdv40'
if ((Test-Path "$q/$id") -or (Test-Path "build/$id.log")) { throw 'Escolha outro ID' }
python "$q/packs20/profile.py" $slug "$q/$id"
if ($LASTEXITCODE) { throw 'Falha na preparação do perfil' }
& "$q/onlyOne.ps1"
./gradlew.bat -I "$q/onlyOne.gradle" -I tools/verify-navigation.gradle "-PnavigationTestRoot=$q/$id" -PmarineShader -PtrailView -PdeckView -PseaTrial runNavigationGallery -x downloadAssets --offline --console=plain --no-daemon > "build/$id.log" 2>&1
rg 'Profile:|Using shaderpack|/ERROR|ShaderCompile|PACK t=|TRAIL t=|DECK |FRAME |WIND |FILL |BUILD ' "build/$id.log"
Get-ChildItem "$q/$id/gallery/screenshots" -Name
```

Para identificar o diretório de um processo específico sem exibir tokens de login, use `jcmd NUMERO_DO_PID VM.system_properties | Select-String 'user.dir=|sableseas.gallery='`. A galeria encerra o cliente automaticamente. Não reaproveite a mesma pasta, porque os prints seriam numerados e os logs antigos poderiam mascarar a falha atual.

## O que conferir

- O Iris precisa carregar o ZIP esperado no menor perfil. Confira ausência de falhas GLSL, fallback, exceções de render e erros OpenGL. Confira `PACK active=true` em cada amostra e o ID de água da tabela. FPS são instantâneos, sem compromisso de desempenho. A galeria usa distância de cinco chunks.
- Em `tools/navigation-test/NavigationGallery.java`, o brigue de SeaTrial navega com vento alterado nos ticks 125 e 330. Há uma captura a cada 40 ticks, de sea65.png a sea745.png. Abra as imagens originais. Verifique o mar até o horizonte, ondas, espuma lateral, rastro e clareamento da água, pano visto pelas duas faces, iluminação das cordas e contraste das velas. Use os contadores TRAIL, FRAME e DECK como apoio.
- Em sea405.png, confira as duas rajadas brancas, acima do mastro contra o céu e na frente da vela. A sonda central sobre a vela compara cor e profundidade de 128 × 64 amostras entre os ticks 395 e 415. Exija `WIND VERIFIED`. Se aparecer WIND FAILED, verifique a câmera e os anexos do framebuffer antes de concluir que é um defeito do pack.
- Compare sea585.png, antes do alagamento, com sea665.png após FILL no tick 620. Verifique se o casco seco exclui o mar, se o alagamento usa o mesmo material da água externa e se não há quads brancos ou azuis opacos. Em sea745.png confira a visão submersa. A câmera não é um segundo jogador.
- Super Duper Vanilla usa adaptador específico. Verifique `sdv=true`, patched=15, uniforms=true e sampler=true no TRAIL. Os outros packs usam o caminho genérico. Neles sdv=false é esperado. O adaptador PackSurface limita a segunda deformação de vértices do Photon e Complementary aos lotes de mar e alagamento. E-LITE usa normais na água, sem o mesmo deslocamento. IrisCompat deve invalidar o ID de água ao trocar de pipeline.
- Para investigar, veja IrisMarineSourceMixin, IrisMarinePipelineMixin, OceanShaderPass, SdvMarineShader, OceanRenderer, FloodRenderer, OceanFoamRenderType, RigRenderer, CanvasTexture e WindTrails. A inspeção da galeria estática da bancada exige retirar os três parâmetros de navegação e manter -PmarineShader e a pasta isolada.

## Resultado da entrega 0.3.0

As cinco rodadas somaram 90 amostras com água e máscara corretas, quatro malhas e 26 cabos. A consulta OpenGL mediu 3.655 amostras por desenho das duas rajadas em 854 × 480. A região central mudou de cor sem alterar a profundidade. Nenhuma rodada aceita registrou fallback, erro GLSL ou erro OpenGL. O SDV manteve patched=15, uniforms=true e sampler=true. O Iris emitiu avisos de compatibilidade no E-LITE, sem desligar o pacote.

A build normal com SABLESEAS_PACKS passou nos 481 JUnit, incluindo localMarinePacks, sem testes ignorados. O arquivo build/libs/Toin-Pirate-Sable-Seas-0.3.0.jar tem a versão correta no neoforge.mods.toml, CRC íntegro, sem NavigationGallery, SeaTrial ou ZIPs. SHA-256 `8b6819a1a5c4c11253462236c35caaed621ea567a4dc6f83eb0107f65bc55d8c`.

O ensaio cobre a galeria móvel com um cliente por vez. Não mediu p95, troca de pacote no mesmo mundo, outros perfis, a bancada estática nem multiplayer. As imagens mostram pequenas bordas angulares na espuma em alguns ângulos. Não houve queda para vanilla nos resultados da tabela.

## Como repetir a build

Com o Minecraft fechado, faça a compilação e os testes com os ZIPs presentes. A variável SABLESEAS_PACKS ativa o teste opcional localMarinePacks. O JAR final deve ser o da build normal, sem o código da galeria.

```powershell
& "$q/onlyOne.ps1"
./gradlew.bat -I "$q/wake.gradle" test build --project-cache-dir "$q/rig-unit-cache" --offline --console=plain --no-daemon > build/pack-unit.log 2>&1
Get-Content build/pack-unit.log -Tail 14
Get-ChildItem "$q/wake-build/libs"
```

Confira testes, metadados e integridade antes de copiar o JAR da versão atual para build/libs. Não inclua ZIPs de terceiros no commit. Atualize este quadro, PROGRESS.md e PROGRESSO_DOS_CHATS.md com evidências, resultados, versão e pendências. Preserve alterações dos outros chats.
