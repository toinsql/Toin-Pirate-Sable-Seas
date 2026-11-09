# Tamanhos de âncora: estado e verificação

## Implementado

- Pequena: modelo próprio de quatro braços, contido em um bloco; categoria Sable `heavy` (massa 2); limite exclusivo de 600 blocos.
- Média: modelo existente; categoria `super_heavy` (massa 4); limite exclusivo de 2.500 blocos.
- Grande: modelo próprio, renderizado em escala 2,2× na largura e altura e 2,8× na profundidade; colisão própria; limite exclusivo de 6.000 blocos.
- A contagem percorre os chunks do sublevel do capstan e exclui ar e blocos de líquido. Blocos alagados continuam contando. Ela é atualizada a cada 20 ticks.
- Quando o navio excede o limite, a fixação da cabeça ao chão é liberada. A corda e a cabeça continuam sujeitas à física do Sable; o comportamento real ainda precisa ser verificado no jogo.
- Impacto: pequena e grande usam os sons de água e terra correspondentes; média mantém seus sons. O shake grande em terra dura 60 ticks; o médio é leve. Na água, a intensidade diminui com a distância.
- Modelos pequenos e grandes foram inspecionados no Blockbench. O código-fonte dos modelos está em `tools/generate-anchor-variant-models.cjs` e usa cubos de pelo menos um pixel na grade 16×16.
- Receitas: pequena usa seis barras de ferro no desenho ` I ` / `III` / `I I`; grande usa a cabeça média cercada de oito blocos de ferro.

## Verificação realizada

- `compileJava --no-daemon`: passou após integrar os sons.
- Testes JUnit de `AnchorSizeTest` e `AnchorImpactMathTest`: passaram, incluindo limites exclusivos e duração do shake.
- `AnchorSectionBlockCounterTest`: passou com seção real do Minecraft contendo 599 pedras, água e uma escada alagada; água não aumentou a contagem e a escada aumentou.
- Ainda não foi executado teste da física integrada, colisão em movimento ou shake no jogo com estas alterações.

## Para conferir no jogo

Iniciar um cliente atualizado no diretório do projeto com Java 21:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot'
./gradlew runClient
```

1. Conectar e soltar as três cabeças, manualmente e pelo clique no capstan, com espaço livre e com os guias de cabo usados no navio.
2. Conferir se a cabeça grande aparece, tem colisão compatível com seu tamanho, cai e pode ser recolhida.
3. Comparar navios abaixo e no limite de cada tamanho: 599/600, 2.499/2.500 e 5.999/6.000 blocos. Acima do limite, confirmar se o navio consegue arrastar a cabeça.
4. Testar o impacto da média e da grande em terra e água; conferir os sons, o shake de 3 segundos da grande em terra e sua redução com a distância na água.
5. Salvar e reabrir o mundo com a âncora no fundo e verificar que ela continua funcionando.
