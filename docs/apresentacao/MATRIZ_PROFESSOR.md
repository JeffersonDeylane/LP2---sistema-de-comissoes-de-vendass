# Exigências do professor e evidências do projeto

Fonte: enunciado "Atividade Unidade - 03", do professor Jerffeson Gomes Dutra,
sete páginas, lido em 30/11/2026. A cópia local do PDF não é distribuída no
repositório.
Os números de página abaixo se referem ao PDF original. Esta matriz é material
de preparação e não altera o checklist oficial nem declara avaliação aprovada.

## Exigências que orientam o ensaio

| Exigência do PDF | Onde mostrar | Conferência necessária |
|---|---|---|
| Aplicação funcional e domínio de POO; grupo de 3 a 4, Git colaborativo (p. 1) | Execução ao vivo, decisões e histórico do repositório | Todos devem conseguir explicar sua parte e o fluxo completo. |
| CRUD, incluindo remoção (p. 1) | Cadastro, consulta, edição e exclusão de usuários pela opção 24 ou botão Excluir | Demonstrar a exclusão confirmada de uma conta nova sem vínculos. Contas com vendas ou histórico são preservadas e podem ser desativadas. |
| 10 classes, excluindo enums, serviços, controllers e repositórios (p. 2) | Tabela de domínio abaixo | Classes de tela, exceções e políticas não são usadas para completar esse mínimo. |
| Encapsulamento (p. 2) | Usuario, Venda e ItemVenda | Atributos privados e alterações controladas por comportamento. |
| Dois casos relevantes de polimorfismo (p. 2-5) | PoliticaComissao e PoliticaElegibilidade | Explicar variação de regra e mostrar o resultado. Não contar Swing ou mera impressão. |
| 10 regras de negócio relevantes (p. 2-3) | Tabela abaixo e fluxo do terminal | Formato de texto, CPF, tipo numérico e campo obrigatório não contam como regras comerciais. |
| Interação entre classes (p. 2) | Venda, ItemVenda, Produto, Cliente e Contrato | Mostrar uma confirmação real e sua persistência. |
| Exceções próprias e validação com exceções (p. 2) | PersistenciaVendasException, ProcessamentoException e captura em Main | Usar o salto de estado recusado e os testes de falha de gravação. Herança de RuntimeException não conta como polimorfismo do domínio. |
| UML com classes, relações e multiplicidades (p. 2 e 6-7) | docs/diagramas/DIAGRAMAS_COMPLETOS.md | Conferir a visualização e explicar associações por ID. |
| Arquivos e recuperação ao iniciar; banco é opcional (p. 2) | Fechar o processo e reabrir a mesma base | Mostrar decisões e relacionamentos recuperados, não apenas a existência do XLSX. |
| Estado dinâmico e transições controladas (p. 2-3) | Venda, StatusVenda e ServicoCancelamento | Recusar CADASTRADA para INSTALADA e executar o caminho válido. O enum não conta entre as dez classes. |
| Autenticação e autorização, dois perfis no mínimo (p. 3) | Login dos três perfis e recusa administrativa para vendedor | Mostrar a checagem de conta persistida no serviço. |
| Cinco riscos com situação, problema, impacto, mitigação e classe (p. 3 e 6) | RISCOS.md e seção correspondente no README | Explicações específicas do projeto; separar proteção existente de melhoria ainda proposta. |
| 15 funcionalidades, sete além de CRUD (p. 3) | Inventário abaixo e menu | Não contar métodos, aliases de GUI/terminal ou Java/Python como funcionalidades duplicadas. |
| Interação real por terminal ou GUI, sistema funcionando obrigatório (p. 1 e 3) | Roteiro ao vivo | Rodar na máquina da apresentação antes. O PDF informa nota zero para ausência de apresentação ou sistema sem executar. |
| README com nomes, matrículas, repositório, instruções; fonte ZIP e envio por uma pessoa (p. 1) | README e preparação final da P3-07 | Confirmar dados da equipe e responsável pelo SIGAA. Não enviar nada durante este ensaio. |

O PDF não estabelece tempo de fala, prazo ou formato de slides. A ordem é por
sorteio, com troca por acordo; apresentação online depende da disponibilidade.
Se houver integrantes de turmas distintas, conferir a orientação da página 2
sobre identificar a turma/horário na planilha do professor.

## Dez classes de domínio para explicar

| Classe própria | Responsabilidade ou comportamento concreto |
|---|---|
| Usuario | Identidade, situação da conta e capacidades abstratas. |
| Vendedor | Matrícula e capacidades do perfil vendedor. |
| Apoio | Capacidade de revisão e aprovação. |
| Administrador | Capacidade de gestão administrativa. |
| Cliente | Identificação, nome e situação do cliente vinculado. |
| Contrato | Número, empresa, cliente e identidade global normalizada. |
| Produto | Catálogo, preço, unidade e permissão de fração. |
| Venda | Rascunho, confirmação, vínculos e total. |
| ItemVenda | Quantidade, fotografia comercial, estado e comissão do item. |
| MudancaTecnologia | Operação separada com estado e comissão próprios. |

Abra os arquivos em `src/main/java`. Tipos adicionais do domínio existem, mas
essa lista evita depender de enums, infraestrutura ou classes vazias para contar.
Herança de perfis precisa ser explicada pela variação de capacidade, além da matrícula.

## Regras comerciais com evidências observáveis

| Regra | Evidência no ensaio ou código |
|---|---|
| Conta inativa não autentica | Desativar a conta fictícia na GUI e tentar entrar. |
| Somente administrador gerencia usuários | Vendedor tenta opção 12; serviço recusa. |
| Último administrador ativo é protegido | ServicoUsuarios e TelaUsuariosTest; mostrar o teste, sem desativar a conta principal no ensaio. |
| Vendedor consulta seu próprio escopo | Entrar com demo.outro: não há vendas desse vendedor. |
| Contrato vinculado pertence ao cliente da venda | ServicoVendasTest e validação em criarRascunho. |
| Confirmação fixa preço e subtotal | Venda#confirmar e ItemVenda#confirmar. |
| Divergência espera decisão | Pedido ATIVO fica pendente sem desativar o contrato. |
| Revisor não decide o próprio pedido | ServicoImportacao#revisar e ComissoesEConciliacaoTest. |
| Recusa preserva o valor atual | Recusar pedido 1 e manter contrato ativo. |
| Estado não pode pular etapas | Recusa de CADASTRADA para INSTALADA. |
| Principal determina o estado geral | VIRTUA permanece instalada após cancelar TV. |
| Cancelamento TV preserva VIRTUA | Opções 16 e 15 com os dois itens. |
| Reativação respeita grupo e origem | Pedido 3 e histórico após reabrir. |
| Mudança de Tecnologia não conta como venda | Opções 17 e 18, relatório separado. |
| Cancelamento encerra elegibilidade da Mudança | R$ 5,00 calculados, sem valor elegível após opção 19. |

## Funcionalidades do menu

| Opção | Funcionalidade | Além de CRUD |
|---:|---|:---:|
| 1 | Autenticar conta | Sim |
| 3 | Processar planilhas e consolidar resultados | Sim |
| 4 | Cadastrar usuário | - |
| 5 | Encerrar sessão | Sim |
| 6 | Cadastrar cliente | - |
| 7 | Cadastrar produto | - |
| 8 | Cadastrar contrato | - |
| 9 | Registrar rascunho de venda | - |
| 10 | Confirmar venda com fotografia dos produtos | Sim |
| 11 | Consultar vendas no escopo permitido | - |
| 12 | Listar usuários | - |
| 13 | Editar usuário | - |
| 14 | Alterar situação da conta | - |
| 15 | Consultar estado e apuração de comissão por item | Sim |
| 16 | Executar transição ou cancelamento em cascata | Sim |
| 17 | Registrar Mudança de Tecnologia | - |
| 18 | Apurar e apresentar Mudanças de Tecnologia | Sim |
| 19 | Cancelar Mudança de Tecnologia, encerrando elegibilidade | Sim |
| 20 | Importar e conciliar contratos, estados e comissões | Sim |
| 21 | Solicitar alteração ou reativação com escopo | Sim |
| 22 | Consultar solicitações | - |
| 23 | Revisar campo, aplicar decisão e preservar histórico | Sim |
| 24 | Excluir usuário sem vínculos, com confirmação | - |
| 25 | Consultar tabela de comissões vigente | - |
| 26 | Registrar vigência na tabela de comissões | - |
| 27 | Prévia e fechamento da apuração de comissões sem dupla apuração | Sim |
| 28 | Consultar apurações fechadas | - |

O inventário atual apresenta 27 operações e 12 além de CRUD. Mesmo sem apoiar
a contagem em login/logout, há nove outras operações listadas além de CRUD.
Rascunho não foi contado como regra adicional só por ter tela ou método próprio.

## Limites a apresentar com clareza

- Tabelas, precedência, fechamento e pagamentos estão implementados conforme
  DC07–DC09. A fotografia de apuração não é comprovação de pagamento.
- Permanecem pendentes o mapeamento externo inequívoco de itens e a carga de
  estados sem exportação oficial com `ITEM_ID` e `STATUS`.
- Valores de planos e combos sem confirmação continuam sem comissão. Nenhum
  valor ou identificador externo foi inventado.
- Recomendação por idade depende de dados e critérios ainda não confirmados.
- LoteImportacao é retorno em memória; cadastros, origens, pedidos e decisões têm persistência própria.
- O armazenamento exige um processo escritor por base. Os scripts mantêm o ensaio isolado.
- O professor permite banco de dados como alternativa: Excel não é uma dispensa de persistência.

Em 30/11/2026, `mvn package` executou 235 testes, zero falhas, zero erros e zero
ignorados e gerou o JAR. A auditoria documenta a linha de base atual;
ensaio presencial, ZIP e envio ainda não foram realizados.
