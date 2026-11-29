# Status atual e diagnóstico técnico

Atualização de 29/11/2026, incluindo a integração c3fc544, as telas Swing e a revalidação da conta antes do processamento de planilhas. O projeto segue as [regras de telecomunicações RN01–RN11](regras/REGRAS_DE_NEGOCIO.md). Os [diagramas 01–09](diagramas/README.md) reúnem estruturas implementadas e pendentes; os diagramas 08 e 09 refletem os serviços atuais de usuários e autorização, e a revisão dos demais continua na P3-04. O [modelo consolidado](diagramas/DIAGRAMAS_COMPLETOS.md) descreve os fluxos planejados.

Os resultados de testes estão registrados por entrega. A verificação da opção 3 está separada dos resultados históricos das integrações anteriores.

## Fluxos ativos

| Área | Evidência | Limite atual |
|---|---|---|
| Usuários e acesso | Hierarquia de `Usuario`, `ServicoAutenticacao`, `ServicoUsuarios`, `ServicoAutorizacao` e `Main` | Login, logout e cadastro administrativo, listagem, edição de nome/login e ativação/desativação pelo terminal e pelo Swing. A conta persistida é revalidada nas operações integradas e o último administrador ativo é protegido. |
| Venda | `Cliente`, `Produto`, `Contrato`, `ItemVenda`, `Venda`, `EstadoVenda`, `ServicoVendas` e `ServicoAutorizacao` | Rascunho e confirmação, contrato opcional validado pelo cliente, múltiplos itens e fotografia de preço, com total em `BigDecimal`. Vendedor consulta as próprias vendas; Apoio e ADM consultam a equipe. Apoio não registra nem confirma vendas. |
| Interface gráfica | `TelaLogin`, `TelaPrincipal` e `TelaUsuarios` | Login com senha oculta, navegação por perfil, logout e gestão administrativa com validações, tratamento de erros e operações em segundo plano. As áreas de vendas, revisão e relatórios ainda são espaços de navegação, sem consulta ou alteração dos dados. |
| Persistência | `RepositorioUsuariosExcel`, `RepositorioVendasExcel` e `PlanilhasIO` | Carga a partir de `BASE_GERAL.xlsx` com abas de usuários e comerciais, backup e troca atômica. A serialização na JVM ainda requer uso por um processo escritor de cada vez. |
| Planilhas externas | `ProcessadorPlanilhas`, `ComplementadorClaro`, `CruzadorContratos`, `GeradorRelatorios` e `ConsolidadorVendas` | Processamento RDT/VNA, cruzamento quando a base Claro está disponível, relatórios e consolidação. A aprovação por campo e a gravação de decisões na base central estão pendentes. |

O [esquema de dados](planejamento/ESTRUTURA_DADOS.md) detalha as abas em uso. `ServicoImportacao` e `ServicoCancelamento` já chamam verificações de autorização, mas suas operações comerciais continuam pendentes e lançam `UnsupportedOperationException`. A abstração de persistência de contratos e as políticas de comissão e elegibilidade também precisam ser ligadas aos fluxos ativos.

## Regras e lacunas

| Regra | Situação atual e entrega pendente |
|---|---|
| RN01 — Revisão de contratos | O cruzamento de planilhas identifica diferenças. Falta registrar divergências e aplicar aprovação/recusa por campo pelo Apoio/ADM, preservando o valor recusado. Confirmar se o número do contrato é único por empresa. |
| RN02 — Perfis | Login e gestão administrativa de usuários no terminal já funcionam. `ServicoAutorizacao` confere a conta persistida; Vendedor consulta as próprias vendas e Apoio/ADM consultam a equipe. Faltam integrar a validação de escopo à criação de solicitações, executar revisão/cancelamento/reativação, integrar relatórios gerais com autorização e definir/aplicar as permissões do tratamento de planilhas. |
| RN03 — Contratos e itens | A venda pode ter vários itens e vínculo com contrato. Falta completar o modelo de telecomunicações com quantidade, estado e comissão por item e contagens distintas de contratos e itens. |
| RN04 — Estados | O fluxo ativo confirma vendas em rascunho. Falta integrar por item o ciclo CADASTRADA → AGENDADA → INSTALADA, o cancelamento nos três estados e o retorno autorizado para CADASTRADA. |
| RN05 — Produto principal | Falta aplicar VIRTUA > TV > CHIP > FONE e derivar o estado geral do contrato. Confirmar empates e contratos só com adicionais. |
| RN06 — Comissões | Falta calcular por plano, combo, quantidade ou operação, guardar separadamente preço, comissão informada e calculada e encaminhar divergências para revisão. A tabela completa de planos, vigências e combos ainda precisa de confirmação. |
| RN07 — Conflitos | Falta pedir confirmação explícita ao Apoio quando houver exceção comercial permitida, respeitar as validações obrigatórias e registrar a decisão. |
| RN08 — Histórico | Falta persistir responsável, perfil, data/hora, campo, antes/depois, motivo e autorizações para alterações, cancelamentos e reativações. |
| RN09 — Mudança de Tecnologia | Falta registrar a operação separadamente, aplicar R$ 5,00 por operação e apresentá-la fora da contagem de vendas comerciais. |
| RN10 — Elegibilidade | Falta apurar elegibilidade de venda instalada e de Mudança de Tecnologia cadastrada, cuja elegibilidade termina no cancelamento. Preservar apurações e confirmar critérios para itens secundários e pagamentos já realizados. |
| RN11 — Cascata | Falta cancelar os itens ativos conforme a origem (VIRTUA atinge todos, TV exclui VIRTUA, demais cancelam apenas o próprio item) e permitir que Apoio/ADM reative pela raiz apenas os itens afetados pelo grupo original, preservando cancelamentos anteriores e mudanças posteriores. |

## Orientação a objetos e critérios acadêmicos

- Usuários compartilham a abstração `Usuario` e especializam capacidades por perfil. A integração de planilhas usa `RegraProduto` com estratégias de presença de produto e detecção de DCC.
- As políticas de comissão e elegibilidade são casos de polimorfismo previstos para o núcleo comercial. A demonstração exige políticas em uso com resultados observáveis.
- `Cliente`, `Contrato`, `Produto`, `Venda`, `ItemVenda` e a hierarquia de usuários são candidatos à matriz de classes de domínio. Conferir o mínimo de dez pela [matriz da Unidade 03](requisitos/REQUISITOS_ATIVIDADE_UNIDADE_03.md), considerando responsabilidade e uso efetivo.
- A integração já classifica arquivos por empresa, aplica filtros por parceiro/código, exclui status específicos em abas complementares e calcula o indicador DCC. Registrar essas políticas com sua evidência para a avaliação acadêmica, evitando duplicar os casos Java/Python.

## Pontos de validação

- Usar dados fictícios em pasta isolada ao testar a consolidação. A execução limpa arquivos regulares da pasta de saída.
- Validar cabeçalhos e formato de valores de origem. `TabelaDados.numero` pode converter um valor inválido em zero, e o cruzamento pode operar com dados complementares incompletos.
- Testar gravação e reabertura da base em caso de erro, arquivo bloqueado ou conteúdo inválido. Ao integrar o histórico, salvar o evento junto com a mudança comercial.
- Acompanhar a ordem de implementação e os cenários de aceitação no [checklist da equipe](planejamento/CHECKLIST.md).
- A opção 3 do terminal revalida a conta persistida antes de executar o processamento e alterar as saídas. Os três perfis ativos continuam aceitos; a definição/aplicação de permissões de perfil e escopo permanece na P0-06.
- O login e a gestão administrativa Swing tratam campos inválidos e falhas de persistência, com operações em segundo plano e confirmação somente após salvar. A entrega GUI-03/GUI-04 passou com 138 testes, incluindo 12 de `TelaUsuariosTest` com bases temporárias.

## Autorização do processamento — 29/11/2026

O `Main` usa `ServicoAutorizacao.exigirContaAtiva()` antes de iniciar a opção 3.
Conta desativada ou sessão com login/perfil diferente da base é recusada antes
de chamar o processamento. As regras de perfil e escopo continuam na P0-06;
Vendedor, Apoio e Administrador ativos mantêm acesso à operação.

A suíte completa passou antes da alteração, com **122 testes**, e depois, com
**126 testes**, sem falhas, erros ou ignorados em ambas as execuções. A compilação
usou Java 21 como alvo. Os quatro testes de
[AutorizacaoProcessamentoTest](../src/test/java/AutorizacaoProcessamentoTest.java)
executam o terminal em processos separados e diretórios temporários. Eles cobrem
os três perfis ativos e alterações de situação, login e perfil após autenticar.
Nos casos recusados, o arquivo anterior de saída e o consolidado permanecem com
os mesmos bytes, sem novos arquivos na pasta de saída.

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
