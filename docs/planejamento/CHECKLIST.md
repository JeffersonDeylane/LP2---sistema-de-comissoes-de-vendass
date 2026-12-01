# Sistema de vendas · Checklist da equipe

**Jefferson · Marcone · Faby**
**Atualizado em 30/11/2026** · Auditoria técnica da Unidade 03

Marcação `[x]` concluído, `[~]` parcial e `[ ]` pendente. Ao concluir uma tarefa, registre o commit, teste ou demonstração correspondente.

- [Regras de negócio de telecomunicações (RN01–RN11)](../regras/REGRAS_DE_NEGOCIO.md)
- [Índice dos diagramas](../diagramas/README.md)
- [UML consolidado](../diagramas/DIAGRAMAS_COMPLETOS.md)
- [Requisitos da Unidade 03](../requisitos/REQUISITOS_ATIVIDADE_UNIDADE_03.md)

- [Matriz da auditoria final](../AUDITORIA_FINAL.md)

## P0 — Usuários, acesso e base atual

| ID | Estado | Entrega e critério de conclusão | Referência |
|---|:---:|---|---|
| P0-01 | [x] Jefferson | Perfis `Vendedor`, `Apoio` e `Administrador` derivados de `Usuario`, com capacidades polimórficas. [Testes](../../src/test/java/UsuarioTest.java) | RN02 · 01, 09 |
| P0-02 | [x] Jefferson e Marcone | Login, logout e cadastro de usuários pelo terminal com `ServicoAutenticacao`. A autenticação bloqueia contas inativas e o cadastro exige administrador ativo. | RN02 · 09 |
| P0-03 | [x] Marcone e Jefferson | Persistir usuários com IDs, perfis e hash de senha na aba `USUARIOS` de `BASE_GERAL.xlsx`. Carga inicial, preservação de outras abas, backup e troca atômica disponíveis. [Esquema e gravação](ESTRUTURA_DADOS.md#usuarios--implementado-na-p0-03) · [Testes](../../src/test/java/RepositorioUsuariosExcelTest.java) | 06–09 |
| P0-04 | [x] faby | Registrar clientes, produtos, contratos e vendas pelo terminal. O fluxo atual aceita contrato opcional, grava múltiplos itens, exige itens para confirmar e guarda preços e totais da venda. A consulta do vendedor retorna apenas suas vendas. | 01, 03, 06, 07 |
| P0-05 | [x] jefferson | Processar RDT/VNA em Excel/CSV, cruzar com a base Claro quando disponível e gerar analíticos e o consolidado `dados/exportacao/vendas.xlsx`. | 05, 06 |
| P0-06 | [x] | Serviços revalidam conta e escopo. Pedidos de terceiros, último ADM e relatórios da equipe protegidos. Opção 3 exige Apoio/ADM. | RN02 |
| P0-07 | [x] Marcone e Fael | Cadastro, listagem, edição de nome e login, alteração de situação e exclusão confirmada de usuários sem vínculos pelo terminal, com autorização administrativa e persistência em Excel. A própria conta e o último administrador ativo são protegidos contra exclusão. [Testes](../../src/test/java/ServicoUsuariosTest.java) · [Roteiro](../apresentacao/ROTEIRO.md) | RN02 · 09 |

## P1 — Contratos, itens, estados e persistência

| ID | Estado | Entrega e critério de conclusão | Depende de |
|---|:---:|---|---|
| P1-01 | [~] | Chave global confirmada no cadastro, na consulta e na importação. O mesmo número identifica um único contrato, independentemente da empresa. Zeros à esquerda preservados. Homônimos legados e vínculos externos ambíguos seguem para revisão. Itens independentes conservam ID e quantidade próprios. Falta confirmar o mapeamento de itens externos. **RN01, RN03** | [Evidências atuais](../AUDITORIA_FINAL.md#auditoria-vigente--30112026) |
| P1-02 | [x] | Venda e contrato preservam vínculos, itens e quantidades. Opção 11 separa as contagens e resume produtos repetidos por contrato. Opção 15 consulta estado e comissão por item. | RN03 |
| P1-03 | [x] | Carga inicial explícita de arquivo oficial com `ITEM_ID` e `STATUS`; não inferir estado por `DataInstalacao`. Transições posteriores seguem revisão e ciclo normal. Vendas avulsas ficam fora do ciclo por item e da elegibilidade operacional. | RN04 |
| P1-04 | [x] | Prioridade e estado geral implementados em SeletorProdutoPrincipal. Empate pelo menor ITEM_ID e somente adicionais pelo mesmo critério. | RN05 |
| P1-05 | [x] | RepositorioVendasExcel atende o fluxo vigente com integridade referencial, backup e troca atômica. Um processo escritor. | RN03 · RN08 |
| P1-06 | [x] | Trilha ampliada com revisões de comissão e fotografias de apurações fechadas. O fechamento operacional da opção 27 grava responsável, perfil, data e itens. | RN08 |

## P2 — Revisão de importação, comissões e cancelamento

| ID | Estado | Entrega e critério de conclusão | Depende de |
|---|:---:|---|---|
| P2-01 | [x] | Importação Excel/CSV aceita contratos padronizados e analíticos RDT/VNA. Valida cabeçalhos, concilia IDs, preserva a origem e evita duplicar cadastros. | RN01 · ImportacaoParceirosTest |
| P2-02 | [x] | Sugestões, pedidos de reativação e revisão por campo com autoria e motivo. Política confirmada: nenhuma exceção comercial; bloqueios e invariantes permanecem ativos. | RN01 · RN02 · RN07 |
| P2-03 | [x] | `TABELA_COMISSOES` parametriza planos, combos e vigências. As estratégias consultam a tabela na data da venda. A aprovada prevalece sobre a calculada, sempre condicionada à elegibilidade. O ADM fecha por competência sem apurar duas vezes. Opções 25–28 · TabelaEFechamentoComissoesTest | RN06 |
| P2-04 | [x] | Mudança de Tecnologia registrada e cancelada separadamente, com R$ 5,00 e relatório dedicado. | RN09 |
| P2-05 | [x] Marcone | Principal e item instalados para comissão comercial; Mudança de Tecnologia elegível desde cadastro. Pagamento integral por comissão na GUI, registrado por Vendedor (próprio escopo), Apoio ou ADM. Pagamento anterior preservado após cancelamento. Estorno integral somente por ADM, com motivo e vínculo ao original. Fotografia de apuração separada de pagamento. | RN10 · ServicoPagamentosTest · FluxoComercialInterfaceTest |
| P2-06 | [x] | Cancelamento em cascata inclui apenas ativos e grava UUID e origem junto aos eventos. | RN11 |
| P2-07 | [x] | Reativação direta ou por pedido recupera apenas itens do grupo ainda aptos. Testado após reabertura com CHIP previamente cancelado. | RN11 |
| P2-08 | [x] Marcone | Fluxos vigentes integrados ao terminal e à GUI. Opção 15 e Estados e histórico mostram a sequência completa de eventos dos itens, com autor, perfil, data, valores anterior/novo, motivo, origem e grupo. Consulta revalida conta e exige Apoio/ADM. Comissões aprovadas na opção 15, revisão na 22–23 e pendências de conciliação na 20. Decisões comerciais pendentes continuam nas tarefas correspondentes. | RN02–RN10 · ServicoVendasTest · FluxoComercialInterfaceTest |

### Valores para validar na RN06 e na RN09

| Produto ou operação | Comissão prevista |
|---|---|
| VIRTUA 600 MB | R$ 79,90 comum ou R$ 99,90 SOLAR na tabela padrão. Cadastrar os demais planos pela opção 26 quando confirmados. |
| CHIP | Valor fixo por plano e modalidade. A tabela aceita os planos, mas nenhum valor foi confirmado. |
| FONE | R$ 35,00. |
| TV | R$ 89,00 isolada ou com CHIP sem VIRTUA, R$ 119,00 com VIRTUA, R$ 139,00 com VIRTUA e outro produto. TV com FONE e os demais combos aceitam chave própria, como `TV+FONE`, mas os valores não foram confirmados. |
| Wi-Fi Mesh | R$ 15,00 por unidade. |
| Mudança de Tecnologia | R$ 5,00 por operação. |

## Interface gráfica — primeira versão proposta

| ID | Estado | Entrega e critério de conclusão | Depende de |
|---|:---:|---|---|
| GUI-01 | [x] Marcone | Tela básica de login em Swing com senha oculta e `ServicoAutenticacao`. [Uso](../../README.md#tela-de-login--gui-01) · [Testes](../../src/test/java/TelaLoginTest.java). | P0-02 |
| GUI-02 | [x] Marcone | Janela principal com nome, perfil, navegação por permissão e logout com retorno ao login limpo. Áreas comerciais ligadas aos serviços. [Uso](../../README.md#janela-principal--gui-02) · [Testes](../../src/test/java/TelaPrincipalTest.java). | GUI-01 |
| GUI-03 | [x] Marcone | Gestão de usuários em Swing com listagem, cadastro, edição, situação e exclusão confirmada de contas sem vínculos. | GUI-02, P0-07 |
| GUI-04 | [x] Marcone | Validação e tratamento de falhas na gestão e no login. Leituras e gravações em segundo plano. | GUI-03 |
| GUI-05 | [x] Marcone | Demonstração dos perfis, gestão administrativa e reabertura. [Roteiro](GUI-05_DEMONSTRACAO.md). | GUI-04 |
| GUI-06 | [x] Marcone | Fluxo comercial em Swing: cadastros, rascunho e confirmação de vendas, solicitações, revisão, estados e histórico, Mudanças de Tecnologia, relatórios, importação e processamento. Abertura por Iniciar.vbs, escolha de base e primeiro administrador sem terminal. Reutiliza as regras vigentes; decisões comerciais pendentes continuam nas tarefas P1/P2. [Uso](../../README.md#janela-principal--gui-02) · [Testes](../../src/test/java/FluxoComercialInterfaceTest.java). | GUI-05, serviços P1/P2 |

## P3 — Validação e entrega da Unidade 03

| ID | Estado | Entrega e critério de conclusão | Depende de |
|---|:---:|---|---|
| P3-01 | [x] | `mvn package` reexecutado em 30/11/2026 com Java 21.0.13.1 e Maven 3.10.0: 235 testes, zero falhas, zero erros, zero ignorados; JAR gerado. O registro de 221 testes/quatro ignorados é histórico. | [Auditoria final](../AUDITORIA_FINAL.md#auditoria-vigente--30112026) |
| P3-02 | [~] | Cenários confirmados testados, incluindo tabela, vigências, precedência e fechamento. Ainda faltam os valores comerciais dos planos e combos não informados, que devem ser cadastrados pela opção 26. Exceções comerciais foram encerradas por decisão explícita de não permitir nenhuma. | Auditoria final |
| P3-03 | [x] Marcone | Fluxo vigente validado com reinício em três processos Java, recuperação dos dados e reativação. Testes comerciais cobrem base corrompida, cabeçalhos e dados inválidos, referências quebradas, bloqueio, somente leitura e falhas de gravação, preservando base, backup e outras abas. [Evidências atuais](../AUDITORIA_FINAL.md#auditoria-vigente--30112026). | Auditoria final |
| P3-04 | [x] | README, status, esquema e UML da execução atual revisados. | Auditoria final |
| P3-05 | [x] | 27 operações e 12 além do CRUD. Opção 14 altera a situação; opção 24 exclui usuários sem vínculos, com confirmação e proteção da própria conta e do último administrador ativo. Opções 15, 20, 22 e 23 cobrem a integração RDT/VNA; opções 25 a 28 cobrem tabela e fechamento de comissões (P2-03). | Auditoria final · ImportacaoParceirosTest · ServicoUsuariosTest · TabelaEFechamentoComissoesTest |
| P3-06 | [~] | [Roteiro, matriz e checklist de ensaio](../apresentacao/README.md) preparados, com divisão sugerida de falas e scripts de demonstração isolada. Faltam confirmar as falas com a equipe e ensaiar na máquina da apresentação, incluindo operações, UML, regras, dois polimorfismos e cinco riscos. | P3-05 |
| P3-07 | [ ] | Conferir nomes, matrículas, link do repositório e contribuições. Gerar ZIP sem dados reais ou segredos, testar a execução a partir do pacote e designar um integrante para o envio no SIGAA. Registrar envio e apresentação. | P3-06 |

## Distribuição

Os responsáveis seguem as atribuições registradas nas tarefas. As tarefas sem
atribuição permanecem com responsável a escolher; revisores e prazos seguem a definir.

| Frente | Tarefas | Responsável | Revisor | Prazo |
|---|---|---|---|---|
| Perfis de usuários | P0-01 | Jefferson | A escolher | A definir |
| Autenticação e cadastro | P0-02 | Jefferson e Marcone | A escolher | A definir |
| Persistência de usuários | P0-03 | Marcone e Jefferson | A escolher | A definir |
| Cadastro comercial pelo terminal | P0-04 | Faby | A escolher | A definir |
| Processamento de planilhas | P0-05 | Jefferson | A escolher | A definir |
| Autorização nos serviços | P0-06 | A escolher | A escolher | A definir |
| Gestão de usuários | P0-07 | Marcone e Fael | A escolher | A definir |
| Contratos, estados e persistência | P1-01 a P1-06 | A escolher | A escolher | A definir |
| Importação e revisão | P2-01 a P2-02 | A escolher | A escolher | A definir |
| Comissões, cancelamento e relatórios | P2-03 a P2-08 | A escolher | A escolher | A definir |
| Tela de login | GUI-01 | Marcone | A escolher | A definir |
| Janela principal | GUI-02 | Marcone | A escolher | A definir |
| Gestão e validação na interface gráfica | GUI-03 a GUI-05 | A escolher | A escolher | A definir |
| Fluxo comercial na interface gráfica | GUI-06 | Marcone | A escolher | A definir |
| Persistência e reabertura | P3-03 | Marcone | A escolher | A definir |
| Validação e entrega | P3-01, P3-02 e P3-04 a P3-07 | A escolher | A escolher | A definir |


## Pré-código

| Estado | Ação | Responsável | Prazo |
|:---:|---|---|---|
| [x] | Definir a arquitetura da aplicação e as responsabilidades do terminal, do domínio, dos serviços e dos repositórios Excel. | | |
| [x] | Revisar e aprovar com a equipe os diagramas do modelo-alvo que orientarão a implementação. | | |
| [~] | Validar as regras de telecomunicações (RN01–RN11), priorizar as da primeira entrega e registrar decisões pendentes. | | |
| [x] | Definir os fluxos prioritários e os cenários de aceitação da primeira entrega. | | |
| [x] | Criar as tabelas nas abas necessárias de `BASE_GERAL.xlsx`, com cabeçalhos, IDs e vínculos conforme os diagramas. | | |
| [x] | Preencher uma cópia da base com dados fictícios de usuários, clientes, produtos e contratos com múltiplos itens. | | |
| [x] | Preparar planilhas de importação de exemplo, com um contrato novo e outro com divergência para revisão. | | |
