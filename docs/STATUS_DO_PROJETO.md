# Status atual e diagnóstico técnico

Os fluxos implementados e seus limites estão resumidos abaixo. Os resultados de testes e as evidências por entrega estão na [auditoria](AUDITORIA_FINAL.md).

| Fluxo | Evidência atual | Limite |
|---|---|---|
| Login e perfis | `ServicoAutenticacao`, `ServicoAutorizacao`, `ServicoUsuarios` | Swing oferece login, escolha de base, primeiro acesso em base vazia e gestão administrativa validada. |
| Interface comercial | `TelaCadastros`, `TelaVendas`, `TelaRevisao`, `TelaContratos`, `TelaMudancas`, `TelaRelatorios`, `TelaImportacao`, `TelaProcessamento` | Operações atuais disponíveis sem terminal, com abertura por Iniciar.vbs. Regras comerciais pendentes continuam nos serviços. |
| Venda comercial | `ServicoVendas`, `Venda#confirmar`, opções 6–11 | Contrato continua opcional. A consulta por contrato detalha itens e produtos repetidos. |
| Estado, cascata e histórico | `ServicoCancelamento`, `RegistroHistorico`, opções 15–16 e 20 | Carga inicial explícita separada das transições. Origem de cadastros importados disponível na opção 15. |
| Revisão de contratos | `ServicoImportacao`, `TratadorAnalitico`, opções 20–23 | Contratos e analíticos RDT/VNA com conciliação local. Cliente, atividade, estados explícitos e comissão seguem revisão por campo. P2-02 confirma que nenhuma exceção comercial pode liberar conflitos de empresa ou vínculos ambíguos. |
| Comissão | `CalculadoraComissao`, `ApuradorComissoes`, `ComissaoImportada`, opções 15 e 20–23 | Comissão aprovada separada do cálculo e da elegibilidade. Tabelas e precedência comercial pendentes. |
| Apuração | `ApuracaoFechada` e `RepositorioVendasExcel` | Persistência imutável de fotografias. Fechamento operacional depende de decisão. |
| Pagamentos | `ServicoPagamentos`, `PagamentoComissao`, `TelaPagamentos` | Registro integral por comissão, com escopo do perfil. Somente ADM estorna; cancelamento preserva o pagamento e as fotografias anteriores. |
| Mudança de Tecnologia | `ServicoMudancaTecnologia`, opções 17–19 | Relatório separado e cancelamento sem elegibilidade. |
| Persistência | `RepositorioVendasExcel`, `RepositorioUsuariosExcel`, `PlanilhasIO#salvarComBackup` | Um processo escritor de cada vez. |

[Esquema de dados](planejamento/ESTRUTURA_DADOS.md) · [Checklist](planejamento/CHECKLIST.md) · [UML atual](diagramas/DIAGRAMAS_COMPLETOS.md) · [Decisões comerciais pendentes](DECISOES_COMERCIAIS_PENDENTES.md)

## Validações e histórico

A [auditoria](AUDITORIA_FINAL.md) concentra os resultados das entregas anteriores,
incluindo usuários, cadastro comercial, interface e reabertura da base. Cada
resultado corresponde à execução indicada, sem representar uma nova validação.
