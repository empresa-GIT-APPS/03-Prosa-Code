# Fluxo do vendedor — 0.4.0

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

```mermaid
flowchart LR
    A[Login como vendedor] --> B[Painel no WebView]
    B --> C[Cadastro ou edição de livro]
    B --> D[Filtrar ofertas]
    B --> E[Consultar compradores]
    C --> F[Ponte VendedorWeb]
    E --> F
    F --> G[(MySQL local)]
    B --> H[Prosa Discorde]
    H --> I[Grupo da obra ou conversa privada]
```

O HTML controla o formulário, os cards, os filtros e a animação da luminária. O Java valida os campos, mantém a identidade da loja e limita as alterações ao estoque do vendedor autenticado. O grupo da obra usa a identidade de título e autor, não o nome da loja.
