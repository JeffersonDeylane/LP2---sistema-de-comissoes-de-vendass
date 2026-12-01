# Auditoria final do LP2

29/11/2026 · Java 21 · Maven · Excel/Apache POI · JUnit

## Registros de entregas anteriores

Resultados preservados das entregas correspondentes. Esta revisão documental
não representa uma nova execução dos testes.

| Data ou entrega | Verificação registrada |
|---|---|
| 14/11/2026 — Perfis de usuários | 19 testes, sem falhas, erros ou ignorados: 14 de usuários e 5 de processamento. |
| 14/11/2026 — Persistência de usuários | 54 testes, sem falhas, erros ou ignorados: 14 de usuários, 35 de persistência e 5 de processamento. |
| 16/11/2026 — Login e cadastro | 84 testes aprovados. |
| 22/11/2026 — Cadastro de vendas | 92 testes, sem falhas ou erros; 2 ignorados por plataforma. |
| 24/11/2026 — Gestão de usuários no terminal | Três perfis autenticados; edição recusada a Vendedor/Apoio e permitida ao administrador. Nome e login editados foram recuperados após reiniciar com a mesma base fictícia. |
| GUI-02 | 108 testes, sem falhas, erros ou ignorados. |
| 28/11/2026 — Integração c3fc544 | 119 testes, sem falhas, erros ou ignorados, com Java 21.0.10 e menu verificado em diretório isolado. |
| 29/11/2026 — GUI-05 | 3 testes direcionados aprovados. A suíte completa registrou 139 testes antes e 142 depois, com a mesma falha anterior em AutorizacaoProcessamentoTest nas duas execuções. |

## Execução

| Verificação | Resultado |
|---|---|
| Linha de base | Árvore de trabalho limpa. Suíte inicial com 120 aprovados, 0 falhos e 0 ignorados. |
| Ciclos específicos | Ciclo de estados e autorização com 13 aprovados. Revisão, comissão e Mudança de Tecnologia incluídas no ciclo seguinte, com 16 aprovados. Última rodada de regressão comercial com 14 aprovados, incluindo Excel e cascata de VIRTUA. |
| Suíte final | `mvn -o -B package` em cópia temporária de pom.xml e src. 125 aprovados, 0 falhos e 0 ignorados. Compilação Java 21 e JAR concluídos. |
| Inicialização | `exec:java` abriu o menu com caminhos temporários e encerrou pela opção 0. `ServicoVendasTest#menuPermiteAdministradorPrepararCatalogoEVendedorConfirmarVenda` demonstrou login, cadastros, venda, agendamento, consulta e Mudança de Tecnologia com dados fictícios. |
| Alcance | Arquivos reais de clientes não foram usados como destino de escrita. A máquina da apresentação e os layouts reais de parceiros não foram verificados. |

## Continuação técnica — RN01, RN04 e RN08

| Verificação | Evidência |
|---|---|
| Linha de base reutilizada | 125 testes aprovados na rodada anterior. A auditoria geral não foi repetida. |
| Inspeção de origem | Cabeçalhos do RDT e VNA confirmaram a aba analítica com Contrato, Produtos, IdCliente, Cliente e DataInstalacao. Os arquivos existentes não trazem estado explícito nem ID local de item. |
| Testes direcionados | 17 aprovados em ImportacaoParceirosTest, RegrasComerciaisTest e ProcessamentoPlanilhasTest. Última rodada específica com 5 aprovados, incluindo pedido de estado obsoleto após retorno ao mesmo estado. |
| Suíte final | `mvn -o -B package` em cópia temporária. 130 aprovados, 0 falhos e 0 ignorados. Compilação e JAR concluídos. |
| Terminal | Teste com as opções 15, 20, 22 e 23 confirmou importação, consulta da origem, carga inicial e revisão. A opção 14 desativou a conta persistida, mantendo o cadastro. |
| Alcance | Foram usadas planilhas fictícias para escrever e testar. Nos arquivos reais, a inspeção limitou-se aos cabeçalhos. |

A importação reaproveita `TratadorAnalitico#tratarParaRevisao`. O processamento analítico da opção 3 continua separado da gravação de contratos. Na opção 20, Apoio e ADM podem confirmar a carga inicial explícita para itens sem eventos. Uma alteração posterior exige aprovação, versão do estado vigente e a transição operacional correspondente. Um cancelamento histórico inicial tem grupo individual, pois o analítico não informa quais itens foram afetados pelo mesmo cancelamento.

Os analíticos RDT/VNA atualmente inspecionados não trazem estado explícito nem `ITEM_ID`; não são fonte de carga histórica. A política confirmada exige exportação oficial com `ITEM_ID` local e `STATUS`, e não infere estado de `DataInstalacao` ou indicadores. Vendas avulsas ficam fora do ciclo por item e da elegibilidade operacional. Permanecem abertas a identificação de itens externos sem `ITEM_ID`, as políticas de apuração fechada, comissão e elegibilidade.

## Continuação técnica — comissões, apuração e conciliação

| Verificação | Resultado |
|---|---|
| Linha de base reutilizada | 130 testes aprovados. As auditorias de requisitos anteriores não foram repetidas. |
| Revisão de comissão | `COMISSAO_ITEM` reaproveita a aprovação por campo. Preserva mensalidade informada, valor importado, origem, valor aprovado anterior e cadeia de decisões. Cálculo e elegibilidade permanecem independentes. |
| Fotografia fechada | `ApuracaoFechada` e `RepositorioVendasExcel#registrarApuracaoFechada` preservam período, autor, data, itens e valores ao reabrir. O UUID existente impede regravação. Seleção, competência, fechamento operacional e pagamento ficam pendentes. |
| Conciliação | A chave continua global. Origem em arquivo RDT/VNA reconhecido, campo declarado e metadados locais revelam conflitos. A opção 20 informa identificações insuficientes, conflitos de empresa e valores sem item inequívoco. |
| Testes | 22 aprovados no ciclo direcionado inicial e 10 no ciclo de regressão final. Suíte completa com 135 aprovados, 0 falhos e 0 ignorados. `mvn -o -B package` compilou e gerou o JAR em cópia temporária. |
| Arquivos | Código de importação e terminal, `ComissaoImportada`, `ApuracaoFechada`, `RepositorioVendasExcel` e `ComissoesEConciliacaoTest`. Documentação atualizada no README, status, checklist, esquema e regras. |

Os 130 casos existentes foram mantidos. A aprovação registra o valor importado como decisão comercial do item. A precedência desse valor em elegibilidade ou apuração depende de confirmação. Os valores exibidos nos nomes do catálogo serviram apenas para reconhecer a descrição dos planos, sem servir de fonte de comissão. [Decisões comerciais pendentes](DECISOES_COMERCIAIS_PENDENTES.md)

## Integração das entregas da equipe

A integração local combina GUI-03 a GUI-05 da main remota (`7d2c264`) e P1-01/P1-02 da branch de Rafael (`5039a5d` e `0e6afa1`). Foram mantidos a exportação, a conciliação global na importação, a revisão de comissões, as apurações e o histórico local. O cadastro manual usa empresa e número, enquanto a importação envia homônimos para revisão. A opção 3 continua restrita a Apoio/ADM e revalida a conta ativa. Nenhuma base real foi copiada ou migrada.

`mvn -o -B package` em cópia temporária: 163 aprovados, 0 falhos e 0 ignorados. A mensagem da equipe sobre P1-05 indica atribuição, sem entrega correspondente nas atualizações consultadas.

## P1-01 — Identificação de contratos e itens

**PARCIAL · RN01 e RN03.** O número normalizado é a chave global confirmada. Um número identifica um único contrato em toda a base, inclusive entre empresas diferentes. Empresa e cliente são conferidos antes do vínculo. Números de Excel formatados com zeros são tratados como texto e novos registros persistem o número como texto. A importação informa conflitos sem fundir cadastros. Contratos legados homônimos permanecem legíveis e não recebem novos vínculos por número ambíguo.

`RepositorioVendasExcel#salvarVenda` impede reutilizar um ID de item pertencente a outra venda. Itens do mesmo produto mantêm IDs distintos e quantidade individual. `ServicoVendasTest` cobre vínculo global, reabertura, homônimos legados, colisão de ID e alteração individual. `ImportacaoParceirosTest` cobre zeros produzidos pelo formato do Excel, reimportação e conflitos de cliente e empresa. A conciliação de item externo exige identificação inequívoca.

**Validação:** 22 testes direcionados e 166 na suíte completa, todos aprovados. `mvn -o -B package` executado em cópia temporária com planilhas fictícias.

**Decisão pendente:** definir quais identificadores externos distinguem itens independentes do mesmo produto.

## P3-03 — Persistência e reabertura

Verificação de 29/11/2026, com JDK 25.0.2 e compilação para Java 21, em cópia
isolada de `pom.xml`, `src` e exemplos fictícios. A suíte inicial passou com
163 testes; a suíte final passou com **176 testes, 0 falhas, 0 erros e 0 ignorados**.
Os resultados das auditorias anteriores permanecem como registros históricos.

- [RepositorioVendasExcelTest](../src/test/java/RepositorioVendasExcelTest.java):
  12 testes de integridade comercial, incluindo corrupção, cabeçalhos e valores
  inválidos, referências inexistentes, arquivo bloqueado, somente leitura e falha
  no backup. Conferem bytes preservados, ausência de temporários, novas tentativas
  e preservação de usuários, fórmulas e formatação de outra aba. Revisão, cascata
  e reativação por pedido também são verificadas após falha de gravação.
- [ReaberturaSistemaTest](../src/test/java/ReaberturaSistemaTest.java): um cenário
  em três processos Java independentes, usando os serviços reais. O primeiro
  prepara a base; o segundo recupera os dados e aprova a reativação; o terceiro
  confere a persistência da decisão e do histórico. Verifica usuários e senhas,
  vínculos, zeros à esquerda, quantidades, preços, comissão aprovada, apuração,
  origem importada e grupo de cancelamento. A consulta final e a reimportação não
  alteram os bytes da base, do backup ou das entradas.

Para executar somente os testes desta entrega, com JDK 21 ou superior configurado:

```powershell
& '.\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd' '-Dtest=RepositorioVendasExcelTest,ReaberturaSistemaTest' test
```

Os casos de bloqueio e somente leitura foram executados no Windows e são
ignorados em outros sistemas. `LoteImportacao` continua sendo um resultado em
memória; a recuperação conferida abrange os cadastros e as origens persistidos,
sem afirmar que o resumo completo de cada lote é armazenado. A validação cobre
o fluxo desta branch; os cenários afetados por novas integrações devem ser repetidos.

Após integrar a `main` (`9df7ed1`), em 30/11/2026, a suíte completa foi repetida
em cópia isolada: **179 testes, 0 falhas, 0 erros e 0 ignorados**.

## P3-06 — Preparação da apresentação

Em 30/11/2026, foram preparados [roteiro, matriz dos requisitos, riscos e checklist
de ensaio](apresentacao/README.md), com divisão sugerida de falas. Os scripts de
`scripts/apresentacao/` criam bases fictícias separadas para GUI e terminal em
`apresentacao-local/`, ignorada pelo Git. O roteiro técnico foi executado com
venda, revisão, estados, comissão, importação e reabertura; os 20 testes direcionados
passaram, sem falhas, erros ou ignorados. O ensaio falado com a equipe e a execução
na máquina da apresentação continuam pendentes, mantendo a P3-06 parcial.

## Continuação técnica — P2-03: tabela, precedência e fechamento

| Verificação | Resultado |
|---|---|
| Tabela | `ParametrizacaoComissao` e `TabelaComissoes` guardam grupo, chave, modalidade, base, valor e vigência sem sobreposição. A aba `TABELA_COMISSOES` é validada a cada gravação. Sem a aba, vale a tabela padrão com os valores confirmados. |
| Cálculo | `ComissaoPorPlano`, `ComissaoPorCombo`, `ComissaoPorQuantidade` e `ComissaoPorOperacao` definem a chave e consultam a tabela na data da venda. TV aceita chave de combo com curinga, como `TV+VIRTUA+*`. |
| Precedência | `ApuradorComissoes` aplica a ordem aprovada, calculada e sem valor. A elegibilidade é sempre aplicada. |
| Fechamento | Opções 25 a 28 do terminal (a 24 é a exclusão de usuários). `ServicoComissoes#previa` e `#fechar` são exclusivos do ADM. A competência é a data de instalação e as pendências ficam visíveis. `RepositorioVendasExcel#registrarApuracaoFechada` recusa um item já apurado. |
| Testes | `mvn -o test` após integrar a `main`: 221 executados, 0 falhos, 0 erros e 4 ignorados (casos exclusivos do Windows), incluindo os 5 casos de `TabelaEFechamentoComissoesTest`. `ReaberturaSistemaTest` passou a esperar a comissão aprovada (R$ 85,00) como valor elegível, conforme DC07. |
| Pendente | Valores comerciais dos planos VIRTUA e CHIP e dos combos ainda não informados. Registro de pagamentos e estornos. |

## Requisitos acadêmicos

| ID | Status | Evidência classe#método | Teste | Pendência |
|---|---|---|---|---|
| RE01 | OK | 16 tipos de domínio em uso, incluindo RegistroCadastroImportado | Serviços de vendas, revisão, importação e usuários | — |
| RE02 | OK | `Venda#confirmar`, `ItemVenda#confirmar`, `GrupoCancelamento#itens` | ServicoVendasTest | — |
| RE03 | OK | `CalculadoraComissao#calcular` e `ApuradorComissoes#apurar` despacham interfaces próprias | RegrasComerciaisTest | — |
| RE04 | OK | Regras operacionais discriminadas abaixo | ServicoAutorizacaoTest, ServicoVendasTest e RegrasComerciaisTest | — |
| RE05 | OK | [README, regras pendentes](../README.md#regras-identificadas-com-implementação-pendente) | Inspeção | — |
| RE06 | OK | `ServicoVendas#confirmar`, `ServicoImportacao#revisar`, `ServicoCancelamento#transicionar` | ServicoVendasTest e RegrasComerciaisTest | — |
| RE07 | OK | `RepositorioVendasExcel#alterar`, `PlanilhasIO#salvarComBackup`, `Main#main` | PlanilhasIOSegurancaTest, RepositorioUsuariosExcelTest e testes de transição | — |
| RE08 | OK | [UML de classes, serviços, interfaces e estados](diagramas/DIAGRAMAS_COMPLETOS.md) com associações por ID | Inspeção do código | — |
| RE09 | OK | `Main#main`, `RepositorioVendasExcel#listarVendas`, `#listarHistorico`, `#listarSolicitacoes`, `#listarMudancas` | Bases temporárias reabertas pelos testes | — |
| RE10 | OK | `Venda#confirmar`, `StatusVenda#permite`, `ServicoCancelamento#transicionar` | ServicoVendasTest | — |
| RE11 | OK | `ServicoAutenticacao#autenticar`, `ServicoAutorizacao#exigirContaAtiva`, `ServicoImportacao#revisar` | ServicoAutenticacaoTest, ServicoAutorizacaoTest | — |
| RE12 | OK | [Cinco riscos no README](../README.md#cinco-situações-de-risco), incluindo `ServicoImportacao#revisar` e `TabelaDados#numero` | Inspeção | — |
| RE13 | OK | `Main#main` oferece 26 operações. A opção 14 desativa contas sem exclusão física | Menu e ImportacaoParceirosTest | — |
| RE14 | OK | 11 operações além de CRUD no inventário abaixo | Menu e testes de serviço | — |
| RE15 | OK | `Main#main` e `TelaLogin#main` | ServicoVendasTest, TelaLoginTest e ensaio Maven | Formulários de gestão Swing |
| RE16 | OK | Histórico Git com contribuições distintas, incluindo alterações de usuários, Swing e vendas | `git shortlog -s HEAD` e log local | — |
| RE17 | PARCIAL | [README](../README.md) com integrantes disponíveis, repositório e comandos Maven | Revisão documental e execução de comandos | Confirmar nomes completos e matrículas com a equipe |
| RE18 | OK | `Main#main`, compilação e empacotamento Java 21 | `package`, `exec:java` e fluxo de venda pelo terminal | Ensaiar na máquina da apresentação |

## Regras comerciais

| ID | Status | Evidência classe#método | Teste | Pendência |
|---|---|---|---|---|
| RN01 | PARCIAL | `ServicoImportacao#importar`, `#revisar`, `ComissaoImportada` | RDT/VNA, aprovação e recusa de comissão, conflitos de empresa, reimportação e reabertura | De-para externo e vínculos que exigem conciliação manual |
| RN02 | OK | `ServicoAutorizacao#exigirContaAtiva`, `ServicoUsuarios#alterarSituacao`, `ServicoImportacao#exigirEscopo` | ServicoAutenticacaoTest, ServicoUsuariosTest, ServicoAutorizacaoTest e pedido de reativação | — |
| RN03 | OK | `ServicoVendas#criarRascunho`, `RepositorioVendasExcel#listarVendas`, `Main#listarVendas` | Venda multi-item, persistência e terminal | Catálogo integral de comissão tratado em RN06 |
| RN04 | PARCIAL | `ServicoImportacao#prepararEstados`, `StatusVenda#permite` e `ServicoCancelamento#prepararTransicao` | Fonte oficial com `ITEM_ID` e `STATUS` explícito; rejeição de inferência, carga explícita, reabertura, transição inválida, pedido obsoleto; avulsas excluídas do ciclo | Obter e conciliar exportação oficial de estados |
| RN05 | OK | `SeletorProdutoPrincipal#selecionar`, `ServicoCancelamento#estadoContrato` | VIRTUA instalada preservada ao cancelar TV | Critério de empate e contrato só com adicionais a confirmar |
| RN06 | PARCIAL | `CalculadoraComissao#calcular`, `TabelaComissoes#buscar`, `ApuradorComissoes#apurar`, `ServicoComissoes#fechar` | Tabela com vigências, valores conhecidos preservados, precedência da aprovada e fechamento sem duplicidade | Valores dos planos e combos ainda não informados |
| RN07 | OK | `ServicoImportacao#revisar` exige decisão, motivo e revalida invariantes | Revisão sem permissão bloqueada e alterações autorizadas | Encerrado pela P2-02: nenhuma exceção comercial será autorizada; conflitos retornam à correção da origem |
| RN08 | OK | `RepositorioVendasExcel#gravarImportacao`, `#registrarApuracaoFechada`, `ServicoComissoes#fechar` | Histórico de revisão com ator e motivo e fechamento pelo ADM. A fotografia é preservada após cancelamento | Registros anteriores à implantação |
| RN09 | OK | `ServicoMudancaTecnologia#cadastrar`, `ApuradorComissoes#apurar`, opções 17–19 | R$ 5,00, separação das vendas e reabertura | — |
| RN10 | PARCIAL | `ElegibilidadeVenda#podePagar`, `ElegibilidadeMudanca#podePagar`, `ApuracaoFechada#totalApurado` | Elegibilidade vigente separada dos valores imutáveis fechados | Secundários, competência, autorização de fechamento e registro de pagamentos/estornos |
| RN11 | OK | `ServicoCancelamento#prepararTransicao`, `ServicoImportacao#revisar` | CHIP previamente cancelado, TV/FONE restaurados, VIRTUA intocado, grupos antigos e reativação por pedido | — |
| Idade | BLOQUEADO | `Cliente` com identificação e nome, sem idade ou data de nascimento | Inspeção do cadastro | Confirmar faixas e fonte de dados, sem números simulados |

## Contagens

- **16 tipos de domínio.** Usuario, Vendedor, Apoio, Administrador, Cliente, Contrato, Produto, Venda, ItemVenda, GrupoCancelamento, RegistroHistorico, RegistroCadastroImportado, SolicitacaoAlteracao, DecisaoAlteracao, LoteImportacao e MudancaTecnologia. Os perfis diferem em comportamento. Os registros aqui contados representam ações, decisões e agrupamentos usados por serviços. Esqueletos, enums e infraestrutura ficaram fora da contagem.
- **2 polimorfismos comerciais verificados.** Estratégias de cálculo por plano, combo, quantidade e operação. Estratégias de elegibilidade comercial e de Mudança de Tecnologia com efeitos distintos.
- **Mais de 10 regras operacionais.** Contas inativas não autenticam. Venda e pedidos respeitam o escopo do vendedor. O último ADM ativo é protegido. Apoio não registra vendas. Contrato vinculado pertence ao cliente da venda. Confirmação preserva a fotografia do preço. Divergências aguardam autorização. Revisor não decide o próprio pedido. Recusa conserva o valor. O produto principal determina o estado do contrato. O ciclo bloqueia saltos. A cascata agrupa só os itens ativos. Reativação da origem restaura apenas o mesmo grupo ainda vigente. Mudança de Tecnologia tem contagem separada e perde elegibilidade no cancelamento.
- **26 operações disponíveis.** Opções 1 e 3 a 27. Login, processamento, cadastro de usuário, logout, cadastro de cliente, produto e contrato, rascunho, confirmação, consulta de vendas, listagem, edição e situação de usuários, resumo contrato/comissões, transição, cadastro, relatório e cancelamento de Mudança de Tecnologia, importação, solicitação, consulta de solicitações e revisão, consulta e vigência da tabela de comissões, fechamento e consulta de apurações.
- **12 além do CRUD.** Opções 1, 3, 5, 10, 15, 16, 18, 19, 20, 21, 23 e 26.

## Decisões e pendências

- O checklist anterior descrevia a cascata de TV com redação ambígua. Prevaleceu a regra confirmada da missão e das decisões comerciais, que exclui apenas VIRTUA e alcança CHIP ainda ativo. CHIP já cancelado continua fora do novo grupo.
- A base atual exige número de contrato único. A decisão de adotar chave por empresa permanece pendente. A importação preserva zeros iniciais e rejeita ambiguidades depois da normalização.
- A elegibilidade comercial exibida exige principal e item instalados. O caso de item secundário pendente fica sem valor elegível até confirmação da política, sem alterar valores de pagamentos.
- Escopo do processamento global no terminal limitado a Apoio/ADM para preservar o escopo próprio do vendedor. O executável especializado de arquivos permanece disponível como ferramenta local independente.
- Confirmar tabela, vigências, combos, principal em casos indefinidos, exceções autorizáveis, migração sem estado explícito, pagamento/estorno, recomendação por idade e dados acadêmicos faltantes. Completar o fechamento operacional e os formulários Swing. Detalhes no [README](../README.md#regras-identificadas-com-implementação-pendente).

## Arquivos da continuação técnica

- Código: ServicoImportacao, LoteImportacao, SolicitacaoAlteracao, RegistroCadastroImportado, RepositorioVendasExcel, Main, PlanilhasIO, TabelaDados, TratadorAnalitico e ProcessadorPlanilhas.
- Evidência: ImportacaoParceirosTest e atualizações de README, STATUS_DO_PROJETO, CHECKLIST, ESTRUTURA_DADOS, GUIA_PROCESSAMENTO_PLANILHAS, REGRAS_DE_NEGOCIO e UML afetado.

## Arquivos da auditoria anterior

- Domínio e fluxos em `src/main/java`: Main, StatusVenda, SeletorProdutoPrincipal, ServicoCancelamento, GrupoCancelamento, RegistroHistorico, ServicoImportacao, LoteImportacao, SolicitacaoAlteracao, DecisaoAlteracao, ServicoMudancaTecnologia e MudancaTecnologia.
- Persistência: RepositorioVendasExcel e RepositorioUsuariosExcel. Comissões: ApuradorComissoes, CalculadoraComissao, PoliticaComissao, ComissaoPorPlano, ComissaoPorCombo, ComissaoPorQuantidade, ComissaoPorOperacao, PoliticaElegibilidade, ElegibilidadeVenda e ElegibilidadeMudanca.
- Testes: ServicoAutorizacaoTest, ServicoVendasTest e RegrasComerciaisTest.
- Documentação: README, este relatório, STATUS_DO_PROJETO, CHECKLIST, ESTRUTURA_DADOS, REGRAS_DE_NEGOCIO, índice e UML consolidado e diagramas 01–07.
