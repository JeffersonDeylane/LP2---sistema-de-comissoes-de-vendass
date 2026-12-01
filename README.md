# Sistema de cálculo de comissões de vendas de telecomunicações

## Integrantes

- Fabiany Fabricio Lopes - 20250061870
- Jefferson Deylane Costa dos Santos - 20240063272
- Marcone Rafael do Nascimento Junior - 20220022835
- Rafael da Silva Cosme - 20250044600

**Repositório:** https://github.com/JeffersonDeylane/LP2---sistema-de-comissoes-de-vendass

## 1. Identificação do projeto

- **Disciplina** Linguagem de Programação II (LP2), Atividade da Unidade 03.
- **Professor** A PREENCHER.
- **Repositório** [LP2 — Sistema de vendas](https://github.com/JeffersonDeylane/LP2---sistema-de-vendas).

| Integrante registrado | Nome completo confirmado | Matrícula |
|---|---|---|
| Jefferson | A PREENCHER | A PREENCHER |
| Marcone | A PREENCHER | A PREENCHER |
| Faby | A PREENCHER | A PREENCHER |

A composição final da equipe e os dados acadêmicos devem ser conferidos antes do envio. [Checklist acadêmico](docs/requisitos/REQUISITOS_ATIVIDADE_UNIDADE_03.md)

## 2. Objetivo

O sistema registra vendas de telecomunicações, vincula contratos e itens e concilia informações de planilhas externas com a base local. Ele separa divergências que precisam de revisão, mantém a trilha de estados e decisões e acompanha cálculo, elegibilidade, apuração e pagamento de comissões.

## 3. Tecnologias

| Tecnologia | Uso |
|---|---|
| Java 21 e Maven | Implementação, compilação, execução e empacotamento |
| Apache POI | Leitura e gravação de arquivos Excel |
| Apache Commons CSV | Importação de arquivos CSV |
| Swing | Interface gráfica |
| JUnit 4 | Testes automatizados |
| PowerShell e VBScript | Preparação do ensaio e inicialização no Windows |

## 4. Como executar

Use Git e JDK 21 ou superior. Os exemplos usam PowerShell e o Maven incluído. Com Maven instalado, a chamada pelo caminho completo pode ser substituída por `mvn`.

```powershell
git clone https://github.com/JeffersonDeylane/LP2---sistema-de-vendas.git
Set-Location LP2---sistema-de-vendas
java -version
$mvn = '.\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd'
& $mvn clean package
```

### Interface gráfica

```powershell
& $mvn compile exec:java '-Dexec.mainClass=TelaLogin'
```

No Windows, também é possível abrir `Iniciar.vbs` com dois cliques. A tela de login permite escolher a base. Em uma base vazia, a interface orienta a criação do primeiro administrador. A janela principal exibe as áreas permitidas pelo perfil.

### Terminal

```powershell
& $mvn compile exec:java '-Dexec.mainClass=Main'
```

Por padrão, o terminal usa `dados/BASE_GERAL.xlsx` e `dados/exportacao/vendas.xlsx`. Os dois caminhos podem ser informados em `exec.args`, primeiro a base e depois a exportação.

### Base fictícia de demonstração

Copie a base de exemplo antes de executar operações que gravam dados.

```powershell
$demo = Join-Path $PWD 'target\demonstracao'
New-Item -ItemType Directory -Force $demo | Out-Null
Copy-Item -LiteralPath dados/exemplos/BASE_GERAL_EXEMPLO.xlsx -Destination (Join-Path $demo 'base.xlsx')
& $mvn compile exec:java '-Dexec.mainClass=TelaLogin' "-Dsistema.base=$(Join-Path $demo 'base.xlsx')"
& $mvn compile exec:java '-Dexec.mainClass=Main' '-Dexec.args=target/demonstracao/base.xlsx target/demonstracao/vendas.xlsx'
```

Use as credenciais fictícias documentadas nos exemplos. Para preparar uma sessão independente do roteiro acadêmico, execute `& '.\scripts\apresentacao\preparar.ps1'`. [Bases e contas fictícias](dados/exemplos/README.md) · [Roteiro de demonstração](docs/apresentacao/README.md)

### Testes

```powershell
& $mvn test
```

## 5. Perfis e permissões

| Perfil | Escopo |
|---|---|
| Vendedor | Registra clientes, contratos e suas vendas, acompanha dados no próprio escopo e solicita correções ou reativação. Registra pagamentos elegíveis no próprio escopo. |
| Apoio | Acompanha a equipe, importa e concilia dados, revisa solicitações de outros usuários, consulta estados e apurações e opera pagamentos no escopo da equipe. |
| Administrador | Administra usuários e catálogo, opera o fluxo comercial, registra vigências, fecha apurações e autoriza estornos com motivo. A exclusão de contas exige ausência de vínculos e preserva a própria conta e o último administrador ativo. |

Os serviços revalidam conta ativa, papel e escopo antes das operações.

## 6. Funcionalidades

O inventário do terminal registra **27 operações**, das quais **12 vão além do CRUD**, usando os mesmos serviços da interface gráfica quando há uma tela equivalente. [Inventário e evidências](docs/apresentacao/MATRIZ_PROFESSOR.md)

| Categoria | Operações |
|---|---|
| CRUD de usuários | Criar, consultar, editar, alterar situação e excluir contas sem vínculos |
| Cadastros comerciais | Cadastrar cliente, produto, contrato e rascunho, consultar vendas e agrupar itens por contrato |
| Sessão | Autenticar e encerrar sessão |
| Processamento e importação | Tratar planilhas RDT/VNA, conciliar contratos e itens, registrar carga histórica e propor divergências |
| Revisão e estados | Confirmar venda, registrar e revisar solicitações, consultar histórico, transicionar, cancelar e reativar |
| Comissões | Consultar cálculo e elegibilidade, cadastrar vigências, pré-visualizar e fechar apuração, consultar fotografias fechadas |
| Mudança de Tecnologia e pagamentos | Registrar e cancelar operação avulsa, emitir relatório separado, registrar pagamentos e estornos no Swing |

As opções **20–23** do terminal cobrem importação e revisão. As opções **25–28** cobrem consulta da tabela, vigências, fechamento e consulta de apurações. A opção **15** detalha estados, histórico e comissões do contrato.

## 7. Regras de negócio

| Regra | Comportamento entregue | Classes responsáveis |
|---|---|---|
| RN01 | Contrato tem chave global textual. Divergências de cliente, empresa ou item ficam pendentes. Apoio e ADM confirmam explicitamente vínculos externos. | `Contrato`, `NormalizadorContrato`, `ServicoImportacao`, `VinculoItemExterno` |
| RN02 | Conta ativa e permissões são verificadas conforme perfil, titularidade e autoria. | `ServicoAutenticacao`, `ServicoAutorizacao`, `ServicoUsuarios` |
| RN03 | Produtos repetidos mantêm IDs, estados e quantidades por item. Quantidade multiplica unidades do mesmo item. | `VendaComercial`, `Venda`, `ItemVenda`, `ServicoVendas` |
| RN04 | Carga histórica exige estado explícito e vínculo inequívoco. O ciclo operacional segue CADASTRADA → AGENDADA → INSTALADA, com cancelamento e reativação autorizados. Vendas sem contrato ficam fora do ciclo por item. | `StatusVenda`, `ServicoImportacao`, `ServicoCancelamento` |
| RN05 | O principal segue VIRTUA, TV, CHIP e FONE em ordem de prioridade. Empates e contratos só com adicionais usam o menor ID. | `SeletorProdutoPrincipal` |
| RN06 | Estratégias usam a tabela por vigência para planos, modalidades, combos, quantidades e operações. Comissão aprovada prevalece; valor ausente continua indisponível. | `PoliticaComissao`, `CalculadoraComissao`, `TabelaComissoes`, `ApuradorComissoes` |
| RN07 | Revisor autorizado e diferente do solicitante registra decisão e motivo. As invariantes de contrato, item e ciclo continuam aplicáveis. | `ServicoImportacao`, `SolicitacaoAlteracao`, `DecisaoAlteracao` |
| RN08 | Cadastros, vínculos, eventos e decisões persistem com autoria. A apuração fechada conserva a fotografia financeira. | `RegistroHistorico`, `VinculoItemExterno`, `ApuracaoFechada`, `RepositorioVendasExcel` |
| RN09 | Mudança de Tecnologia tem registro, cálculo e ciclo próprios. O cancelamento remove sua elegibilidade. | `MudancaTecnologia`, `ServicoMudancaTecnologia`, `ComissaoPorOperacao` |
| RN10 | Pagamento integral exige elegibilidade e valor conhecido, com bloqueio de duplicidade. Estorno integral exige ADM e motivo. | `PoliticaElegibilidade`, `ServicoComissoes`, `ServicoPagamentos` |
| RN11 | Cancelar o principal agrupa itens afetados. Reativação autorizada restaura apenas os itens pertinentes ao mesmo grupo vigente. | `GrupoCancelamento`, `ServicoCancelamento` |

**Importação comercial.** Use `ITEM_ID` ou um `ITEM_EXTERNO_ID` já conciliado, acompanhado de `EMPRESA_ID` e `ORIGEM_ITEM`. Apoio ou ADM registra o vínculo em um arquivo exclusivo com contrato, cliente, empresa, origem, os dois IDs e motivo. Use códigos fornecidos pela origem e preserve zeros à esquerda. Em produção, use a fonte oficial para o primeiro evento histórico. O CSV fictício demonstra o formato com `ITEM_ID` e `STATUS` explícitos. Para propor uma transição posterior, importe sem carga inicial e encaminhe o pedido a outro revisor. [Modelos e exemplos](dados/exemplos/README.md) · [Especificação das regras](docs/regras/REGRAS_DE_NEGOCIO.md)

## 8. Conceitos de POO

| Conceito | Exemplo no projeto |
|---|---|
| Encapsulamento | `Venda` protege os itens e o total e valida a confirmação. `Usuario` controla seu estado e os dados de acesso. |
| Herança | `Vendedor`, `Apoio` e `Administrador` especializam `Usuario`. `Venda` e `MudancaTecnologia` derivam de `OperacaoComercial`. |
| Abstração | `OperacaoComercial` define identidade, vendedor e data compartilhados. |
| Interfaces e polimorfismo comercial 1 | `PoliticaComissao` permite que estratégias por plano, combo, quantidade e operação sejam usadas pela mesma calculadora. |
| Interfaces e polimorfismo comercial 2 | `PoliticaElegibilidade` aplica critérios diferentes à venda instalada e à Mudança de Tecnologia cadastrada. |
| Composição | Uma `Venda` possui seus `ItemVenda`, e uma `ApuracaoFechada` conserva suas linhas. |
| Exceções | Os repositórios sinalizam falhas com `PersistenciaVendasException` e `PersistenciaUsuariosException`. O processamento usa `ProcessamentoException`. |
| Estados dinâmicos | `Venda` muda de rascunho para confirmada. `ServicoCancelamento` aplica transições a itens e grava seus eventos. |

Dez classes de domínio consideradas na avaliação são `Usuario`, `Vendedor`, `Apoio`, `Administrador`, `Cliente`, `Contrato`, `Produto`, `Venda`, `ItemVenda` e `MudancaTecnologia`.

## 9. Arquitetura e UML

`Main` e as telas Swing recebem entradas e delegam aos serviços. Os serviços aplicam as regras às entidades e usam os repositórios Excel para carregar e gravar dados. `lp2.processamento` concentra o tratamento de planilhas. [Diagramas UML](docs/diagramas/DIAGRAMAS_COMPLETOS.md) · [Matriz acadêmica](docs/apresentacao/MATRIZ_PROFESSOR.md)

## 10. Persistência

A base `BASE_GERAL.xlsx` reúne usuários, clientes, produtos, contratos, vendas e itens vinculados por IDs. Abas adicionais guardam revisões, histórico, vínculos externos, tabela de comissões, apurações e pagamentos. Os repositórios validam tipos e referências no carregamento, preservam outras abas e usam arquivo temporário, backup e substituição atômica na gravação. A base opera com um processo escritor por vez. [Esquema das abas](docs/planejamento/ESTRUTURA_DADOS.md)

## 11. Cinco situações de risco

| Situação | Problema | Impacto | Mitigação | Classes e métodos |
|---|---|---|---|---|
| Vendedor tenta aprovar o próprio pedido | Autorização baseada só na interface | Alteração indevida | Revalidar conta, perfil e autoria no serviço | `ServicoImportacao#revisar`, `ServicoAutorizacao` |
| Valor monetário do analítico legado é inválido | Conversão genérica pode devolver zero | Total consolidado incorreto | Conferir valores na origem; a importação comercial valida valor monetário e sinaliza a linha | `TabelaDados#numero`, `ServicoImportacao#importar` |
| Arquivo VNA perde a identificação | Classificação do processamento pode assumir RDT | Filtro de parceiro errado | Conferir origem; na importação comercial, rejeitar evidências de empresa conflitantes | `TratadorAnalitico#tratar`, `ServicoImportacao#importar` |
| Processamento é repetido no mesmo dia | Saída reutiliza o nome anterior | Relatório anterior pode ser substituído | Usar pastas de execução separadas e preservar cópias | `ProcessadorPlanilhas#executar`, `PlanilhasIO#salvar` |
| Planilha complementar perde uma coluna | Seleção pode preencher campos ausentes com nulo | Cruzamento incompleto pode parecer válido | Conferir o esquema e a origem antes de aceitar o resultado | `TabelaDados#selecionarColunas`, `ComplementadorClaro#adicionar`, `CruzadorContratos#cruzar` |

## 12. Testes

A execução de `mvn package` da primeira entrega aprovou **239 testes**, com zero falhas, erros ou ignorados, e gerou o JAR. A suíte cobre RN01–RN11, importação e reabertura, regras de comissão, pagamentos, escopo por perfil, terminal e fluxos Swing. [Auditoria vigente](docs/AUDITORIA_FINAL.md)

## 13. Regras identificadas e não implementadas

A recomendação por faixa etária permanece fora da primeira entrega. Sua implementação depende de fonte autorizada, faixas, população de referência e critérios de recomendação. A política confirmada da RN07 veda exceções comerciais que contornem as invariantes.

## 14. Limitações e trabalhos futuros

- As exportações oficiais ainda precisam fornecer identificadores confiáveis de itens, estados e elementos de conciliação para homologar o fluxo externo. O sistema mantém pendentes linhas sem vínculo demonstrável.
- Planos e combos sem valor comercial confirmado permanecem sem comissão calculada. A opção 26 permite registrar valores e vigências depois da confirmação. Os exemplos fictícios ficam fora da base principal.
- O ensaio com a equipe, a apresentação, a confirmação dos dados acadêmicos e o envio ao SIGAA continuam pendentes. [Checklist](docs/planejamento/CHECKLIST.md)
