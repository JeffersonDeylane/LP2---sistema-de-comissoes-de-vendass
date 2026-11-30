# Roteiro de apresentação

Sugestão de 15 a 20 minutos, a ajustar ao tempo combinado com o professor.
As falas abaixo são propostas para Marcone, Faby e Jefferson confirmarem no ensaio.
Use uma base recém-criada por `preparar.ps1`. O sistema deve ser operado ao vivo,
com entradas e resultados, além da explicação do código.

## 1. Abertura e usuários - Marcone, cerca de 4 minutos

"O sistema registra vendas de telecomunicações, controla os itens de cada contrato
e permite revisar dados importados. Nesta versão usamos arquivos Excel, com contas
e dados comerciais na mesma base."

Abra `abrir.ps1 gui` e faça:

| Ação | O que mostrar |
|---|---|
| Tentar `demo.admin` com senha incorreta | A tentativa é recusada e permite corrigir. |
| Entrar como `demo.vendedor` / `Demo123!` | Matrícula em Minha conta; sem gestão de usuários. |
| Sair e entrar como `demo.apoio` | Revisão aparece no menu; Usuários não aparece. |
| Sair e entrar como `demo.admin` | Abrir Usuários, cadastrar um Apoio com login `apoio.novo` e senha fictícia `Nova123!`. |
| Selecionar a conta nova, editar seu nome e salvar | Persistência pelo serviço e mensagem após salvar. |
| Desativar a conta nova | Explicar que é desativação, não exclusão física. |
| Sair e tentar entrar com `apoio.novo` / `Nova123!` | Conta inativa não autentica. Entrar novamente como administrador. |
| Fechar e reabrir a GUI; entrar como administrador | Conta nova e situação recuperadas. |
| Selecionar `apoio.novo`, clicar em Excluir e confirmar | A conta sem vínculos é removida da base e da tabela. Reabrir para conferir. |

Mostre `Usuario`, `Vendedor`, `Apoio` e `Administrador` no código: estado encapsulado,
matrícula do vendedor e capacidades específicas. Mostre a passagem de `TelaUsuarios`
para `ServicoUsuarios` e `ServicoAutorizacao`; esconder um botão não basta para autorizar.
Explique também `SwingWorker`: leitura e gravação não bloqueiam a thread da tela.

Feche a GUI. Vendas, revisão e relatórios comerciais no Swing ainda são áreas de
navegação; a demonstração funcional desses recursos será no terminal.

## 2. Venda e vínculos - Faby, cerca de 4 minutos

Abra `abrir.ps1 terminal`. A base do terminal é independente da GUI.

| Opção | Entradas, na ordem dos campos | Resultado esperado |
|---|---|---|
| 1 | `demo.vendedor`, `Demo123!` | Login do vendedor. |
| 12 | Nenhuma outra entrada | Gestão administrativa recusada pelo serviço. |
| 6 | `CLI-DEMO`, `Cliente demonstracao` | Cliente ID 1. |
| 8 | cliente `1`, empresa `RDT`, número `000001` | Contrato ID 1; zeros preservados. |
| 9 | empresa da venda `RDT`, nova `s`, cliente `1`, número `000001`, empresa do contrato `RDT`, produto `1`, quantidade `1`, produto `2`, quantidade `1`, produto `0` | Venda ID 1 em rascunho com VIRTUA e TV. |
| 10 | venda `1` | Confirmação, total R$ 150,00 e exportação na cópia local. |
| 11 | - | Uma venda, um contrato vinculado e dois itens. |
| 17 e 18 | Nenhuma outra entrada para vendedor | Mudança de Tecnologia ID 1, separada da venda, R$ 5,00 elegíveis. |
| 21 | contrato `1`, campo `ATIVO`, valor `false` | Solicitação ID 1 pendente; contrato ainda ativo. |
| 20 | `entradas/comissao.csv` | Solicitação ID 2 de comissão importada; vendedor não recebe a pergunta de carga inicial. |
| 22 | - | As duas pendências, sem aprovação automática. |

Abra `Venda#confirmar` e `ItemVenda#confirmar`: a confirmação reúne produto,
quantidade e fotografia do preço. O contrato mantém relação por ID com cliente e venda.
Explique a diferença entre preço ao cliente e comissão. Mostre na UML a relação
entre venda e itens e as multiplicidades existentes, sem contar telas como domínio.

## 3. Estados, revisão e comissões - Jefferson, cerca de 5 minutos

Na mesma execução do terminal:

| Opção | Entradas | Resultado esperado |
|---|---|---|
| 5 e 1 | sair; entrar `demo.apoio` / `Demo123!` | Troca de perfil. |
| 16 | contrato `1`, item `1`, destino `INSTALADA`, motivo `Salto invalido` | Recusa do salto direto a partir de CADASTRADA. |
| 16 | `1`, `1`, `AGENDADA`, `Agendamento` | Transição válida. |
| 16 | `1`, `1`, `INSTALADA`, `Instalacao` | VIRTUA instalada. |
| 15 | contrato `1` | VIRTUA calculada/elegível R$ 79,90; TV calculada R$ 119,00, sem elegibilidade enquanto não instalada. |
| 23 | pedido `1`, aprovar `n`, motivo `Contrato mantido` | Recusa preserva a atividade do contrato. |
| 23 | pedido `2`, aprovar `s`, motivo `Comissao conferida` | Comissão aprovada R$ 85,00, separada da calculada R$ 79,90. |
| 16 | contrato `1`, item `2`, `CANCELADA`, `Cancelamento TV` | TV cancelada; VIRTUA continua instalada. |
| 15 | `1` | Estados e histórico recuperados da base. |
| 5 e 1 | sair; entrar `demo.vendedor` / `Demo123!` | Vendedor solicita; não aprova. |
| 21 | contrato `1`, `REATIVACAO_ITEM`, item `2` | Pedido ID 3. |
| 5 e 1 | sair; entrar `demo.apoio` / `Demo123!` | Revisão pelo perfil autorizado. |
| 23 | pedido `3`, `s`, `Reativacao conferida` | TV volta a CADASTRADA, preservando o grupo de origem. |
| 19 e 18 | cancelar Mudança `1`, motivo `Mudanca cancelada`; consultar relatório | Calculada permanece R$ 5,00; elegibilidade termina. |
| 20 | `entradas/contrato-novo.csv`, carga inicial `n` | Contrato 000002 cadastrado com ID 2. |
| 20 | mesmo arquivo, carga inicial `n` | Nenhum contrato ou pedido duplicado. |
| 3 | - | Um analítico fictício processado na pasta isolada; relatório separado. |

Mostre dois casos de polimorfismo próprios, com resultados observáveis:

1. `PoliticaComissao`: `CalculadoraComissao` usa a política por plano para VIRTUA
   e por combo para TV. A mesma assinatura `calcular` tem regras distintas.
2. `PoliticaElegibilidade`: `ApuradorComissoes` usa `ElegibilidadeVenda` e
   `ElegibilidadeMudanca`. Venda depende de instalação; Mudança de Tecnologia
   é elegível no cadastro e deixa de ser no cancelamento.

Não use sobrescrita de `JFrame`, exceções Java ou impressão de textos como os
dois exemplos exigidos. O professor exclui herança de bibliotecas e comportamento
polimórfico sem relevância de domínio.

O valor aprovado de R$ 85,00 não deve ser apresentado como precedência automática
na apuração: a política de fechamento continua pendente. A regra global de contrato
está integrada; vínculos externos ambíguos continuam sujeitos a conciliação.

## 4. Reabertura, riscos e fechamento - grupo, cerca de 3 minutos

Saia pela opção `0`. Execute `abrir.ps1 terminal` novamente e entre como
`demo.admin` / `Demo123!`. Mostre `11`, `15` para o contrato `1`, `22` e `18`:
venda, estados, decisões, comissão e Mudança cancelada devem continuar presentes.
No código, abra `PlanilhasIO#salvarComBackup` e os testes da P3-03 para explicar
backup, troca atômica e preservação da base quando a gravação falha.

Abra o [UML consolidado](../diagramas/DIAGRAMAS_COMPLETOS.md) no modo de
visualização do Markdown e percorra herança, interfaces e relações por ID.
Não dependa de um serviço online para mostrar o diagrama no dia; confira a
renderização na máquina de apresentação durante o ensaio.

Apresentem os cinco casos de [RISCOS.md](RISCOS.md), com divisão sugerida:
Marcone nos casos 1 e 4; Faby no caso 2; Jefferson nos casos 3 e 5.
Finalizem indicando o que está demonstrado e as decisões comerciais ainda abertas.

## Perguntas para cada integrante treinar

- Por que os dados são privados e as mudanças passam por métodos?
- Que classe impediria um salto de estado e onde a exceção é tratada?
- Por que um contrato pode ter vários itens e quantidades diferentes?
- Por que esconder Usuários do vendedor não substitui autorização no serviço?
- Qual parte varia em cada política e qual chamador trabalha pela interface?
- O que é recuperado após reiniciar? O que não é persistido integralmente?
- Por que aprovação, cálculo, elegibilidade e pagamento não são sinônimos?
- Como uma falha de gravação evita decisão salva com histórico incompleto?

A exclusão também está disponível na opção 24 do terminal. Contas com vínculos
comerciais ou de histórico devem ser desativadas para preservar as referências.
