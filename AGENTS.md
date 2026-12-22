# Sable Seas

Leia [CONTEXT.md](CONTEXT.md) para as convenções do mod e [PROGRESSO_DOS_CHATS.md](PROGRESSO_DOS_CHATS.md) para o estado compartilhado entre chats.

Ao concluir trabalho que altere uma funcionalidade, decisão, resultado de teste, publicação ou pendência do Sable Seas, atualize o índice no mesmo conjunto de alterações. Isso também vale para descobertas relevantes em tarefas sem mudança de código.

Atualize a entrada do chat ou acrescente seu título e link se for novo. Registre o que mudou, qual verificação ocorreu e o que falta. Ajuste a data e as seções de estado ou pendências afetadas. Preserve as contribuições dos demais chats e indique a branch quando o resultado existir em outra linha de trabalho. O histórico técnico detalhado continua em [PROGRESS.md](PROGRESS.md).

## Versão do mod

A cada atualização do Sable Seas, aumente `mod_version` em `gradle.properties` uma vez antes de gerar o JAR final. Enquanto o mod estiver em desenvolvimento, mantenha o primeiro número em zero. Aumente o terceiro número para correções e ajustes (por exemplo, `0.1.0` → `0.1.1`). Para novas funcionalidades ou mudanças maiores, aumente o segundo e zere o terceiro (por exemplo, `0.1.1` → `0.2.0`). Confira a última versão entregue e as alterações de outros chats para evitar repetir um número. Verifique a versão no nome do JAR e em `META-INF/neoforge.mods.toml` e registre a entrega no índice.
