# UML simplificado — painel do vendedor 0.4.0

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

```mermaid
classDiagram
    TelaLivraria --> VendedorWeb : abre painel autenticado
    VendedorWeb *-- Ponte : expõe operações à página local
    Ponte --> DatabaseHelper : ofertas e estoque
    Ponte --> ProsaDiscorde : grupo por obra
    Ponte --> Comunidade : conversa privada
```

O desenho representa dependências relevantes para a entrega, não todos os métodos e classes Java. As ações de estoque reconhecem o vendedor da sessão; o HTML não fornece credenciais para a consulta.
