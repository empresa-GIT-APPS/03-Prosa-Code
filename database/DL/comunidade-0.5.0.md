# Recorte do modelo lógico — 0.5.0

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

| Tabela | Chave primária | Vínculos principais |
|---|---|---|
| `ProsaGrupo` | `id` | `chave` binária exclusiva para identificar a obra. |
| `ProsaLivro` | `id_livro` | `id_livro` referencia `Livro`; `grupo` referencia `ProsaGrupo`. |
| `ProsaMensagem` | `id` | `grupo` referencia `ProsaGrupo`; remetente é comprador ou vendedor. |
| `ProsaFoto` | `mensagem` | Referência a `ProsaMensagem`. |
| `ProsaSalaSocial` | `id` | `par` é exclusivo para conversas privadas e nulo nos clãs. |
| `ProsaMembroSocial` | `sala`, `pessoa` | `sala` referencia `ProsaSalaSocial`. |
| `ProsaRecadoSocial` | `id` | `sala`, `pessoa` referenciam uma associação em `ProsaMembroSocial`. |

O DDL dessas tabelas fica nas classes Java de inicialização. Este documento não é um script de migração.
