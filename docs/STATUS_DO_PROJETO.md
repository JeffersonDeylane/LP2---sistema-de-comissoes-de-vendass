# Status atual e diagnóstico técnico

**Verificado em 30/11/2026:** `mvn package` com Java 21.0.13.1/Maven 3.10.0,
235 testes aprovados, zero falhas, erros ou ignorados; JAR gerado. A auditoria
registra as evidências correntes e separa os resultados históricos.

Os fluxos implementados e seus limites estão resumidos abaixo. Os resultados de testes e as evidências por entrega estão na [auditoria](AUDITORIA_FINAL.md).

| Fluxo | Evidência atual | Limite |
|---|---|---|
| Login e perfis | `ServicoAutenticacao`, `ServicoAutorizacao`, `ServicoUsuarios` | Swing oferece login, escolha de base, primeiro acesso em base vazia e gestão administrativa validada. |
| Interface comercial | `TelaCadastros`, `TelaVendas`, `TelaRevisao`, `TelaContratos`, `TelaMudancas`, `TelaRelatorios`, `TelaImportacao`, `TelaProcessamento`, `TelaPagamentos` | Operações comerciais disponíveis sem terminal, com abertura por Iniciar.vbs; fluxos e permissões exercitados nos testes Swing. Valores comerciais não confirmados continuam sem comissão. |
| Venda comercial | `ServicoVendas`, `Venda#confirmar`, opções 6–11 | Contrato continua opcional. A consulta por contrato detalha itens e produtos repetidos. |
| Estado, cascata e histórico | `ServicoCancelamento`, `RegistroHistorico`, opções 15–16 e 20 | Carga inicial explícita separada das transições. Origem de cadastros importados disponível na opção 15. |
| Revisão de contratos | `ServicoImportacao`, `TratadorAnalitico`, opções 20–23 | Contratos e analíticos RDT/VNA com conciliação local. Cliente, atividade, estados explícitos e comissão seguem revisão por campo. P2-02 confirma que nenhuma exceção comercial pode liberar conflitos de empresa ou vínculos ambíguos. |
| Comissão | `CalculadoraComissao`, `ApuradorComissoes`, `ComissaoImportada`, `TabelaComissoes`, opções 15 e 20–26 | Tabela por vigência e precedência da aprovada sobre a calculada implementadas. Revisão pendente impede fechamento; valores comerciais ausentes seguem pendentes. |
| Apuração | `ServicoComissoes`, `ApuracaoFechada` e `RepositorioVendasExcel`, opções 27–28 | ADM fecha fotografia imutável; competência por instalação/cadastro; item ou operação não é fechado duas vezes. Fotografia não é pagamento. |
| Pagamentos | `ServicoPagamentos`, `PagamentoComissao`, `TelaPagamentos` | Registro integral com escopo do perfil; principal e item instalados. Duplicidade bloqueada, cancelamento preserva pagamento e estorno integral exige ADM e motivo. |
| Mudança de Tecnologia | `ServicoMudancaTecnologia`, opções 17–19 | Relatório separado e cancelamento sem elegibilidade. |
| Persistência | `RepositorioVendasExcel`, `RepositorioUsuariosExcel`, `PlanilhasIO#salvarComBackup` | Um processo escritor de cada vez. |

[Esquema de dados](planejamento/ESTRUTURA_DADOS.md) · [Checklist](planejamento/CHECKLIST.md) · [UML atual](diagramas/DIAGRAMAS_COMPLETOS.md) · [Decisões comerciais pendentes](DECISOES_COMERCIAIS_PENDENTES.md) · [Auditoria vigente](AUDITORIA_FINAL.md#auditoria-vigente--30112026)

## Validações e histórico

A [auditoria](AUDITORIA_FINAL.md) concentra a execução atual e mantém identificados
como históricos os resultados das entregas anteriores, incluindo usuários,
cadastro comercial, interface e reabertura da base.
