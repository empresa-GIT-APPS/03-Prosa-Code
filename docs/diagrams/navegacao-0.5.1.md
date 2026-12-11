# Mapa de navegação — 0.5.1

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

```mermaid
flowchart TD
    Site[Site de apresentação no navegador] -->|Botão Prosa Code| App[Aplicação desktop]
    App --> Checagem{Banco disponível e completo?}
    Checagem -->|Sim| Menu[Menu animado]
    Checagem -->|Não| Pergunta{Autoriza preparar o banco?}
    Pergunta -->|Cancelar| Fim[Encerrar sem preparar o banco]
    Pergunta -->|Autorizar| Verificar[Verificar MySQL local]
    Verificar -->|Indisponível| Fim
    Verificar -->|Disponível| Continuar{Continuar a preparação?}
    Continuar -->|Cancelar| Fim
    Continuar -->|Continuar e concluir| Menu
    Menu --> Login[Login ou cadastro]
    Login --> Comprador[Vitrine, filtros, curtidos e carrinho]
    Login --> Vendedor[Painel de ofertas e estoque]
    Comprador --> Comunidade[Prosa Discorde]
    Vendedor --> Comunidade
```

O site externo é opcional. O carrinho da vitrine simula o fechamento e não registra venda nesse fluxo. A autenticação administrativa do MySQL, se necessária, ocorre no terminal.
