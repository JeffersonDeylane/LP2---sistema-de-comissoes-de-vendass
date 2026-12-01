# UML consolidado

## Domínio e multiplicidades

```mermaid
classDiagram
    Usuario <|-- Administrador
    Usuario <|-- Apoio
    Usuario <|-- Vendedor
    Cliente "1" <-- "0..*" Contrato : titular
    Cliente "1" <-- "0..*" Venda : cliente
    Usuario "1" <-- "0..*" Venda : responsável comercial
    Contrato "0..1" <-- "0..*" Venda : vínculo por ID
    Venda "1" *-- "1..*" ItemVenda
    Produto "1" <-- "0..*" ItemVenda : produtoId
    Venda --> EstadoVenda
    StatusVenda <-- RegistroHistorico : anterior e novo
    Contrato "1" <-- "0..*" RegistroHistorico
    ItemVenda "1" <-- "0..*" RegistroHistorico : itemId
    ItemVenda "1" <-- "0..*" RegistroHistorico : origemId
    Usuario "1" <-- "0..*" RegistroHistorico : responsável
    GrupoCancelamento ..> RegistroHistorico : UUID comum
    Contrato "1" <-- "0..1" RegistroCadastroImportado
    Usuario "1" <-- "0..*" RegistroCadastroImportado : responsável
    Contrato "1" <-- "0..*" SolicitacaoAlteracao
    Usuario "1" <-- "0..*" SolicitacaoAlteracao : solicitante
    SolicitacaoAlteracao "1" *-- "0..1" DecisaoAlteracao
    Usuario "1" <-- "0..*" DecisaoAlteracao : revisor
    LoteImportacao "0..1" o-- "0..*" SolicitacaoAlteracao : novas divergências
    OperacaoComercial <|-- MudancaTecnologia
    Vendedor "1" <-- "0..*" MudancaTecnologia
    MudancaTecnologia --> StatusVenda
    Usuario "1" <-- "0..*" PagamentoComissao : responsável por ID
    Vendedor "1" <-- "0..*" PagamentoComissao : beneficiário por ID
    PagamentoComissao --> PagamentoComissao : estorna por ID opcional
```

As associações de persistência usam IDs. O grupo de cancelamento é reconstruído pelos eventos com o mesmo UUID. O lote é retornado pela importação e seus pedidos são gravados individualmente.

## Serviços e integração

```mermaid
classDiagram
    Main ..> ServicoAutenticacao
    Main ..> ServicoUsuarios
    Main ..> ServicoVendas
    Main ..> ServicoImportacao
    Main ..> ServicoCancelamento
    Main ..> ServicoMudancaTecnologia
    Main ..> ProcessadorPlanilhas
    TelaLogin --> ServicoAutenticacao
    TelaLogin ..> TelaPrincipal
    TelaPrincipal --> Usuario
    TelaPrincipal --> TelaPagamentos
    PainelOperacao <|-- TelaPagamentos
    TelaPagamentos --> ServicoPagamentos
    ServicoPagamentos --> RepositorioVendasExcel
    ServicoPagamentos --> ServicoAutorizacao
    ServicoPagamentos ..> PagamentoComissao
    TelaPrincipal --> TelaUsuarios
    TelaPrincipal o-- PainelOperacao : áreas comerciais
    PainelOperacao <|-- TelaCadastros
    PainelOperacao <|-- TelaVendas
    PainelOperacao <|-- TelaRevisao
    PainelOperacao <|-- TelaContratos
    PainelOperacao <|-- TelaMudancas
    PainelOperacao <|-- TelaRelatorios
    PainelOperacao <|-- TelaImportacao
    PainelOperacao <|-- TelaProcessamento
    PainelOperacao --> RepositorioUsuariosExcel
    PainelOperacao --> RepositorioVendasExcel
    PainelOperacao ..> ServicoAutorizacao
    TelaCadastros --> ServicoVendas
    TelaVendas --> ServicoVendas
    TelaRevisao --> ServicoImportacao
    TelaContratos --> ServicoCancelamento
    TelaContratos --> ServicoImportacao
    TelaMudancas --> ServicoMudancaTecnologia
    TelaRelatorios ..> ServicoVendas
    TelaRelatorios ..> ServicoMudancaTecnologia
    TelaImportacao ..> ServicoImportacao
    TelaProcessamento ..> ProcessadorPlanilhas
    ServicoAutenticacao --> RepositorioUsuariosExcel
    ServicoUsuarios --> RepositorioUsuariosExcel
    ServicoVendas --> RepositorioVendasExcel
    ServicoImportacao --> RepositorioVendasExcel
    ServicoCancelamento --> RepositorioVendasExcel
    ServicoMudancaTecnologia --> RepositorioVendasExcel
    ServicoAutorizacao --> RepositorioUsuariosExcel
    ServicoAutenticacao --> ServicoAutorizacao
    ServicoUsuarios --> ServicoAutorizacao
    ServicoVendas --> ServicoAutorizacao
    ServicoImportacao --> ServicoAutorizacao
    ServicoCancelamento --> ServicoAutorizacao
    ServicoMudancaTecnologia --> ServicoAutorizacao
    RepositorioVendasExcel ..> PlanilhasIO
    RepositorioUsuariosExcel ..> PlanilhasIO
    ServicoVendas --> ExportadorVenda
    ExportadorVenda ..> PlanilhasIO
    ProcessadorPlanilhas ..> PlanilhasIO
    ProcessadorPlanilhas ..> ConsolidadorVendas
    ProcessadorPlanilhas ..> ComplementadorClaro
    ProcessadorPlanilhas ..> CruzadorContratos
    ProcessadorPlanilhas ..> GeradorRelatorios
    ProcessadorPlanilhas ..> TratadorAnalitico
    TratadorAnalitico --> RegraProduto
    RegraProduto <|.. RegraDcc
    RegraProduto <|.. RegraPresencaProduto
```

## Políticas

```mermaid
classDiagram
    class PoliticaComissao{
        <<interface>>
        calcular(item, itens)
    }
    class PoliticaElegibilidade{
        <<interface>>
        podePagar(estado)
    }
    ApuradorComissoes --> CalculadoraComissao
    ApuradorComissoes --> PoliticaElegibilidade
    CalculadoraComissao --> PoliticaComissao
    PoliticaComissao <|.. ComissaoPorPlano
    PoliticaComissao <|.. ComissaoPorCombo
    PoliticaComissao <|.. ComissaoPorQuantidade
    PoliticaComissao <|.. ComissaoPorOperacao
    PoliticaElegibilidade <|.. ElegibilidadeVenda
    PoliticaElegibilidade <|.. ElegibilidadeMudanca
    ServicoCancelamento ..> ApuradorComissoes
    Main ..> ApuradorComissoes : relatório de tecnologia
```

## Estados

```mermaid
stateDiagram-v2
    state "Venda" as Venda {
        [*] --> RASCUNHO
        RASCUNHO --> CONFIRMADA
    }
    state "Item de venda vinculada a contrato" as Item {
        [*] --> CADASTRADA
        CADASTRADA --> AGENDADA
        AGENDADA --> INSTALADA
        CADASTRADA --> CANCELADA
        AGENDADA --> CANCELADA
        INSTALADA --> CANCELADA
        CANCELADA --> CADASTRADA
    }
    state "Mudança de Tecnologia" as Mudanca {
        [*] --> Registrada
        Registrada --> Cancelada
    }
```

Os diagramas de sequência e das abas estão no [índice](README.md). A auditoria identifica estruturas de planejamento que permanecem fora dos fluxos ativos. [Auditoria final](../AUDITORIA_FINAL.md)
