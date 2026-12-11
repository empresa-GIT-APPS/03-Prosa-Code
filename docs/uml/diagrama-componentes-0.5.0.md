# Componentes do aplicativo — 0.5.0

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

```mermaid
flowchart LR
    HTML[HTML, CSS e JS locais] --> View[JavaFX WebView]
    View --> CompradorWeb
    View --> VendedorWeb
    View --> Session[TelaLivraria: menu e acesso]
    CompradorWeb --> Social[Comunidade e ProsaDiscorde]
    VendedorWeb --> Social
    Session --> Consent[BancoPrimeiroAcesso]
    Consent --> BD[(MySQL)]
    CompradorWeb --> DB[DatabaseHelper e PerfilLoja]
    VendedorWeb --> DB
    DB --> BD
    Social --> BD
```

A `PaginaWeb` hospeda as páginas locais do menu, login e comprador. O vendedor mantém seu próprio `WebView`. A ponte expõe chamadas de aplicação, e os dados persistentes são acessados por Java, via JDBC.
