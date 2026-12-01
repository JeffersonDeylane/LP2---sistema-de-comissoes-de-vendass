# Requisitos Acadêmicos — Atividade Unidade 03

**Avaliação documental atualizada em 30/11/2026.**

Este documento organiza os requisitos da atividade transcritos pela equipe nesta solicitação. O enunciado original do professor não está versionado no repositório; a equipe deve conferir a transcrição antes da entrega, sem interpretar decisões de produto como exigências acadêmicas adicionais.

As regras comerciais de telecomunicações RN01–RN11 são definidas na [especificação](../regras/REGRAS_DE_NEGOCIO.md). O [diagnóstico técnico](../STATUS_DO_PROJETO.md) detalha as evidências. O [README](../../README.md) contém apresentação, comandos de uso e situações de risco.

## 1. Como interpretar o checklist

| Estado | Significado |
|---|---|
| IMPLEMENTADO | Evidência identificável no código ou documento; execução comprovada é informada separadamente |
| PARCIALMENTE IMPLEMENTADO | Existe parte do requisito, com lacunas relevantes |
| NÃO IMPLEMENTADO | Implementação ou documento necessário não identificado |
| NÃO VERIFICÁVEL | Evidências insuficientes, ambiente indisponível ou fato externo ainda não comprovado |
| NÃO APLICÁVEL | Alternativa que não foi adotada ou critério sem aplicação no escopo; não dispensa exigência equivalente |

Os estados refletem o código e a suíte JUnit reinspecionados em 30/11/2026.
Uma menção a classe ou método, isoladamente, não comprova execução; as evidências
abaixo apontam os testes executados. `mvn package` registrou 239 testes, zero
falhas, zero erros e zero ignorados. A apresentação presencial e a entrega do ZIP
continuam sendo verificações externas.

## 2. Requisitos de orientação a objetos e aplicação

| ID | Requisito | Critério de aceitação | Status atual | Evidência | Pendência |
|---|---|---|---|---|---|
| RA01 | Mínimo de 10 classes próprias contabilizáveis | Dez classes de domínio justificadas, excluídas as categorias da seção 3 | IMPLEMENTADO | Usuario, Vendedor, Apoio, Administrador, Cliente, Contrato, Produto, Venda, ItemVenda e MudancaTecnologia; discriminadas na matriz de apresentação | Ensaiar a explicação da contagem |
| RA02 | Encapsulamento de todas as entidades | Estado protegido e alterações pelos comportamentos da entidade | IMPLEMENTADO | Campos privados e operações controladas nas entidades; testes de Usuario, Venda e ItemVenda | Preservar o padrão |
| RA03 | Duas situações relevantes de polimorfismo | Tipos próprios com contrato comum, comportamentos distintos e uso efetivo em operações do domínio | IMPLEMENTADO | PoliticaComissao (plano, combo, quantidade/operação) e PoliticaElegibilidade (venda/Mudança de Tecnologia), usadas por apuração e pagamento | Demonstrar os dois resultados no ensaio |
| RA04 | Pelo menos 10 regras de negócio relevantes | Regras implementadas, não apenas documentadas; sem contar validação exclusiva de formato | IMPLEMENTADO | Regras RN01–RN11 exercitadas em testes; RN01 e RN04 têm pendências de dados externos, não ausência das validações | Explicar os limites externos |
| RA05 | Operações entre múltiplas classes e regras associadas | Fluxos completos demonstram colaboração de classes e condições do domínio | IMPLEMENTADO | Vendas, revisão, estado/cascata, apuração e pagamento coordenam entidades e serviços; suite de integração | Demonstrar um fluxo ponta a ponta |
| RA06 | Exceções personalizadas em situações reais | Exceção própria efetivamente lançada e tratada, não só declarada | IMPLEMENTADO | PersistenciaVendasException, PersistenciaUsuariosException e ProcessamentoException; testes de integridade, falha e processamento | Apresentar um caso de falha |
| RA07 | Validação com exceções | Entrada inválida lança exceção, preserva estado e recebe tratamento adequado | IMPLEMENTADO | Validador lança IllegalArgumentException; Main captura matrícula/login vazios | Criar verificações automatizadas e cobrir futuras operações |
| RA08 | UML completo | Todas as classes, relações e multiplicidades relevantes, correspondentes ao código | IMPLEMENTADO | Diagramas atualizados para domínio, políticas, pagamentos, apuração, vínculos externos e abas persistidas | Conferir a apresentação visual |
| RA09 | Persistência em arquivos e recuperação ao iniciar, ou banco | Salvar entidades, encerrar, reiniciar e recuperar estado e relacionamentos | IMPLEMENTADO | ReaberturaSistemaTest em três processos cobre usuários, vendas, históricos, comissão e apuração; ServicoPagamentosTest valida pagamento/estorno após novas instâncias; testes de tabela e repositório cobrem outras abas | Demonstração presencial |
| RA10 | Estado dinâmico com transições controladas | Pelo menos uma classe bloqueia transições inválidas por comportamento | IMPLEMENTADO | Venda e itens controlam transições; testes cobrem estados válidos/inválidos, carga inicial e reabertura | Nenhuma lacuna de implementação identificada |
| RA11 | Autenticação e autorização | Verificar credenciais e permissões nas operações protegidas | IMPLEMENTADO | Serviços revalidam a conta persistida e o escopo; testes incluem GUI, pagamentos, revisão, processamento e gestão | Nenhuma lacuna de implementação identificada |
| RA12 | Dois perfis com permissões diferentes | Dois tipos concretos efetivos, com acesso permitido/negado demonstrado | IMPLEMENTADO | Vendedor, Apoio e ADM são concretos. Cadastro administrativo e escopo de vendas demonstram permissões distintas | Demonstrar permissões dos três perfis nos novos fluxos |
| RA13 | Pelo menos 15 funcionalidades | Operações reais, sem contar métodos ou etapas técnicas da mesma operação separadamente | IMPLEMENTADO | Inventário do menu contém 27 operações distintas, sem duplicar GUI/terminal | Demonstrar no ensaio |
| RA14 | Pelo menos 7 funcionalidades além do CRUD | Operações adicionais com regras de negócio ou interação entre classes | IMPLEMENTADO | 12 operações identificadas além de CRUD; nove permanecem sem contar login/logout | Demonstrar no ensaio |

As funcionalidades de processamento Java/Python não são contadas duas vezes.
Execução atual comprovada pela suíte e inicialização isolada do terminal.

## 3. Restrições de contagem e validade

| ID | Requisito | Critério de aceitação | Status atual | Evidência | Pendência |
|---|---|---|---|---|---|
| RC01 | Enums não contam no mínimo | Não usar enum para completar RA01 | IMPLEMENTADO | EstadoVenda e StatusVenda são enums excluídos da contagem | Manter o critério |
| RC02 | Serviços, controllers e repositórios não contam | Excluir essas classes do mínimo de dez | IMPLEMENTADO | Serviços e repositórios Excel ficam fora do mínimo de classes de domínio | Manter classificação por responsabilidade |
| RC03 | Subclasses possuem atributos ou comportamentos próprios | Especialização não pode ser vazia | IMPLEMENTADO | Vendedor tem matrícula e podeSolicitarAlteracao | Aplicar aos próximos tipos |
| RC04 | Herança, implementação e polimorfismo demonstrados com tipos próprios | Contratos e especializações pertinentes desenvolvidos pelo grupo | IMPLEMENTADO | Vendedor/Usuario e RegraProduto/implementações são próprios | Herança de RuntimeException não é contada como caso de polimorfismo comercial |
| RC05 | Polimorfismo relevante ao domínio | Não contar sobrescrita/interface artificial ou sem utilização | IMPLEMENTADO | PoliticaComissao e PoliticaElegibilidade têm regras distintas e são usadas nos fluxos comerciais | Demonstrar os resultados |
| RC06 | Formato de dado não conta como regra comercial | Não contar texto obrigatório, tipo, tamanho ou formato isoladamente | IMPLEMENTADO | Contagem exclui Validador e normalização de contratos | Manter contagem independente de validações técnicas |
| RC07 | Classes de constantes não contam | Não criar classe só de valores para completar mínimo | IMPLEMENTADO | Nenhuma classe de constantes foi contada; auxiliares também foram excluídas | Preservar critério |

RC01–RC07 registram os critérios de contagem aplicados; os mínimos RA01,
RA03 e RA04 foram verificados como alcançados na auditoria vigente.

## 4. Documentação exigida

| ID | Requisito | Critério de aceitação | Status atual | Evidência | Pendência |
|---|---|---|---|---|---|
| RD01 | Regras identificadas mas não implementadas no README | Listagem explícita no documento principal | IMPLEMENTADO | Seção de regras pendentes no README com referência às RN vigentes | Atualizar após cada implementação |
| RD02 | Cinco situações de risco no README | Cinco situações específicas ligadas a classes reais | IMPLEMENTADO | Cinco cenários contextualizados no README | Rever quando o núcleo comercial for ampliado |
| RD03 | Estrutura obrigatória de cada risco | Situação, Problema, Impacto, Mitigação e Classes relacionadas | IMPLEMENTADO | Cinco campos presentes em cada cenário | Não substituir por explicações genéricas |
| RD04 | README com instruções de execução | Pré-requisitos, compilação, execução principal e módulos | IMPLEMENTADO | README documenta Java/Maven, terminal, GUI e processamento; terminal iniciado e GUI exercitada nos testes | Python continua uma alternativa não validada |
| RD05 | Identificação da equipe e repositório | Nomes, matrículas e link do repositório preenchidos | PARCIALMENTE IMPLEMENTADO | Equipe e link do repositório registrados no README | Confirmar nomes completos e matrículas |

## 5. Apresentação e entrega

| ID | Requisito | Critério de aceitação | Status atual | Evidência | Pendência |
|---|---|---|---|---|---|
| RE01 | Sistema funcionando | Aplicação compila e executa na apresentação | PARCIALMENTE IMPLEMENTADO | Testes atuais passaram; `Main` iniciou e exibiu menu em base isolada. A GUI passou pelos testes de inicialização e fluxo | Confirmar execução na máquina da apresentação |
| RE02 | Demonstração interativa por terminal ou GUI | Inserir informações e selecionar operações reais | PARCIALMENTE IMPLEMENTADO | Terminal, telas comerciais, revisão, estado e pagamento exercitados por testes de fluxo | Ensaio interativo ao vivo ainda pendente |
| RE03 | Apresentar o diagrama | Explicar classes, relações e multiplicidades correspondentes | NÃO VERIFICÁVEL | UML existe; apresentação não comprovada | Atualizar e apresentar |
| RE04 | Apresentar situações de risco | Explicar os cinco cenários e mitigação | NÃO VERIFICÁVEL | Cenários documentados; apresentação não comprovada | Preparar demonstração/explicação |
| RE05 | Explicar código e decisões de modelagem | Integrantes demonstram compreensão das escolhas | NÃO VERIFICÁVEL | Documentação técnica disponível | Preparar divisão de falas e exemplos |
| RE06 | Grupo de três ou quatro componentes | Identificar integrantes e matrículas | NÃO VERIFICÁVEL | Jefferson, Marcone e Faby constam no checklist | Confirmar nomes completos e matrículas |
| RE07 | Uso colaborativo de Git | Histórico de contribuições identificáveis dos integrantes | PARCIALMENTE IMPLEMENTADO | `git log` recente mostra contribuições distintas, mas a correspondência com todos os integrantes não está confirmada | Confirmar autoria/membros com a equipe |
| RE08 | Código-fonte compactado em ZIP | Pacote reproduzível com código/documentação necessários, sem segredos ou dados reais | NÃO VERIFICÁVEL | Não há pacote de entrega identificado | Gerar e conferir ZIP na etapa de entrega |
| RE09 | Envio por apenas um integrante no SIGAA | Responsável definido e envio conforme instrução | NÃO VERIFICÁVEL | Sem evidência de envio | Definir responsável e efetuar envio |
| RE10 | Apresentação obrigatória | Demonstrar o sistema; ausência de demonstração ou sistema que não execute implica nota zero, conforme os requisitos fornecidos | NÃO VERIFICÁVEL | Não há apresentação realizada comprovada | Validar execução antes da apresentação e conferir enunciado original |

## 6. Critérios de encerramento da atividade

- [ ] Confirmar os requisitos acima contra o enunciado original, inclusive prazo e formato de entrega.
- [ ] Demonstrar dez classes contabilizáveis, dois polimorfismos e dez regras relevantes.
- [ ] Demonstrar quinze funcionalidades, sendo sete adicionais ao CRUD, sem duplicar etapas técnicas.
- [ ] Provar autenticação, permissões diferentes e bloqueio de transição inválida.
- [ ] Salvar dados, encerrar e recuperar automaticamente na inicialização.
- [ ] Executar testes/cenários e registrar resultados sem presumir sucesso.
- [ ] Atualizar UML, status, regras pendentes e riscos conforme a implementação final.
- [ ] Preencher equipe/repositório e demonstrar participação colaborativa.
- [ ] Preparar ZIP, conferir execução e realizar apresentação/envio por um integrante.

Checklist documentado não equivale a checklist cumprido. A avaliação deve ser atualizada com evidências de código, testes, execução e entrega.
