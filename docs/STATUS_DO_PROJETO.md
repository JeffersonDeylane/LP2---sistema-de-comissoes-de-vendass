# Status atual e diagnóstico técnico

Auditoria de 29/11/2026. Compilação e empacotamento com Java 21, 163 testes aprovados e menu verificado em base temporária. [Matriz de evidências](AUDITORIA_FINAL.md)

| Fluxo | Evidência atual | Limite |
|---|---|---|
| Login e perfis | `ServicoAutenticacao`, `ServicoAutorizacao`, `ServicoUsuarios` | Swing oferece login, gestão administrativa validada e demonstração GUI-05. |
| Venda comercial | `ServicoVendas`, `Venda#confirmar`, opções 6–11 | Contrato continua opcional. A consulta por contrato detalha itens e produtos repetidos. |
| Estado, cascata e histórico | `ServicoCancelamento`, `RegistroHistorico`, opções 15–16 e 20 | Carga inicial explícita separada das transições. Origem de cadastros importados disponível na opção 15. |
| Revisão de contratos | `ServicoImportacao`, `TratadorAnalitico`, opções 20–23 | Contratos e analíticos RDT/VNA com conciliação local. Cliente, atividade, estados explícitos e comissão seguem revisão por campo. P2-02 confirma que nenhuma exceção comercial pode liberar conflitos de empresa ou vínculos ambíguos. |
| Comissão | `CalculadoraComissao`, `ApuradorComissoes`, `ComissaoImportada`, opções 15 e 20–23 | Comissão aprovada separada do cálculo e da elegibilidade. Tabelas e precedência comercial pendentes. |
| Apuração | `ApuracaoFechada` e `RepositorioVendasExcel` | Persistência imutável de fotografias. Fechamento operacional e pagamento dependem de decisão. |
| Mudança de Tecnologia | `ServicoMudancaTecnologia`, opções 17–19 | Relatório separado e cancelamento sem elegibilidade. |
| Persistência | `RepositorioVendasExcel`, `RepositorioUsuariosExcel`, `PlanilhasIO#salvarComBackup` | Um processo escritor de cada vez. |

[Esquema de dados](planejamento/ESTRUTURA_DADOS.md) · [Checklist](planejamento/CHECKLIST.md) · [UML atual](diagramas/DIAGRAMAS_COMPLETOS.md) · [Decisões comerciais pendentes](DECISOES_COMERCIAIS_PENDENTES.md)

## Registro histórico da integração c3fc544 — 28/11/2026

O registro da P3-01 informa execução Maven com Java 21.0.10: **119 testes,
0 falhas, 0 erros e 0 ignorados**, além de verificação do menu em diretório
isolado com conta e planilha fictícias. Esse resultado pertence à integração
c3fc544 e não foi reexecutado na revisão documental de 29/11/2026.

## Cadastro inicial de vendas — 22/11/2026

Implementados `Cliente`, `Produto`, `Contrato`, `ItemVenda`, `Venda` e o fluxo
`ServicoVendas`. Vendedor autenticado/ativo cadastra clientes e vendas próprias;
administrador cadastra produtos e consulta vendas gerais. Contrato é opcional e
validado contra o cliente. A venda aceita vários itens, permanece em rascunho
até confirmação explícita, calcula total com `BigDecimal` e preserva fotografia
de produto, unidade, quantidade e preço. Os dados ficam em abas comerciais no
mesmo Excel de usuários, com backup e substituição atômica.

O menu oferece cadastro de cliente/produto/contrato, registro em rascunho,
confirmação e consulta de vendas. Foram executados **92 testes, sem falhas ou
erros; 2 ignorados por plataforma**, em cópia isolada do projeto para não
sobrescrever artefatos `target/` já modificados no worktree.

A entrega documenta o cadastro inicial. A seção de regras acima acompanha as lacunas do modelo de telecomunicações.

## Atualização de usuários — 14/11/2026

A P0-01 implementou Vendedor, Apoio e Administrador e suas capacidades
polimórficas. A P0-03 acrescentou `RepositorioUsuariosExcel`, carga inicial pelo
`Main`, atualização por ID, validação estrita da aba `USUARIOS`, backup da versão
anterior e substituição exclusivamente atômica, reutilizando Apache POI.

A suíte da raiz executou **54 testes sem falhas, erros ou ignorados**: 14 de
usuários, 35 de persistência/inicialização e 5 de processamento. Os testes de
falha preservaram os bytes da base anterior, incluindo bloqueio e somente leitura
no Windows. Não houve uso de planilhas reais. Veja o
[relatório da P0-03](planejamento/P0-03_PERSISTENCIA_USUARIOS.md).
