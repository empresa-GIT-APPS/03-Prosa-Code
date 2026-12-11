# Recorte do DER — grupos, clãs e mensagens

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

```mermaid
erDiagram
    Livro ||--o| ProsaLivro : vincula
    ProsaGrupo ||--o{ ProsaLivro : agrupa
    ProsaGrupo ||--o{ ProsaMensagem : recebe
    ProsaMensagem ||--o| ProsaFoto : anexa
    ProsaSalaSocial ||--o{ ProsaMembroSocial : inclui
    ProsaMembroSocial ||--o{ ProsaRecadoSocial : escreve
```

Este recorte complementa os diagramas do protótipo, sem substituí-los. Ofertas da mesma obra podem apontar para um único grupo. Salas sociais são usadas para conversas privadas e clãs. A presença de anexo não é obrigatória.
