# Calmaria

Mod de NeoForge 1.21.1 que deixa o [Sable](https://github.com/ryanhcode/sable) leve num servidor cheio de navios. Funciona só com o Sable e, com o Toin Pirate Sable Seas instalado, segue as ondas dele.

- Navio parado sai do motor de física e continua balançando com a onda. Acorda quando alguém chega, bate, puxa ou quebra um bloco.
- A água que segura o casco é calculada fora do motor, com o mesmo resultado.
- Bicho e tripulante no convés batem nos blocos por uma conta mais curta, com o mesmo resultado.
- Salvamento automático aos poucos, alcance de rede por jogador e um passo de física em vez de dois quando o servidor aperta.
- No cliente, só o pedaço de casco que aparece é desenhado.

Cada parte se desliga em `calmaria-server.toml` e `calmaria-client.toml`.

## Compilar e ensaiar

O Sable, o Create e as classes do Sable Seas são só pra compilar e nunca entram no jar. A pasta do Sable Seas vai em `-Psable_seas`.

    ./gradlew build -Psable_seas=../Toin-Pirate-Sable-Seas

Os ensaios rodam no GitHub Actions. O texto do commit diz quais: a lista está em `ensaio/ci.sh`.

## Licença

MIT. Nenhum código do Sable está aqui. O Sable é PolyForm Shield 1.0.0.
