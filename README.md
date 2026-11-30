# Sistema de vendas de telecomunicações

Projeto de Linguagem de Programação II em Java para registrar vendas e contratos de telecomunicações, acompanhar a instalação dos produtos, revisar divergências de planilhas de parceiros e apurar comissões por vendedor. A estratégia segue as [regras RN01–RN11](docs/regras/REGRAS_DE_NEGOCIO.md) e o [UML](docs/diagramas/DIAGRAMAS_COMPLETOS.md).

Auditoria de 29/11/2026. O terminal oferece cadastro e confirmação de vendas, acompanhamento dos itens, revisão por campo e relatório de Mudança de Tecnologia. [Auditoria final](docs/AUDITORIA_FINAL.md) · [UML atual](docs/diagramas/DIAGRAMAS_COMPLETOS.md)

## Usuários e autorização — P0-06 e P0-07

O cadastro administrativo passa por `ServicoAutenticacao`. `ServicoUsuarios`
implementa listagem, edição de nome/login e ativação/desativação com persistência
em Excel. No terminal, as opções 12, 13 e 14 oferecem essas operações ao
administrador. O último administrador ativo não pode ser desativado; a
autodesativação com outro administrador ativo encerra a sessão no terminal.

O serviço confere a conta persistida. Vendedor consulta as próprias vendas, sugere correções e pede reativação dos próprios itens. Apoio e ADM revisam pedidos de terceiros e executam as transições comerciais. ADM gerencia usuários e catálogo. O tratamento RDT/VNA no terminal exige conta ativa de Apoio ou ADM.

## Tela de login — GUI-01

`TelaLogin` apresenta uma interface Swing básica, com login, senha oculta e botão
Entrar. A tecla Enter também envia o formulário. As mensagens aparecem na própria
janela, sem ícones ou cores personalizados.

Com JDK 21 ou superior configurado, execute na raiz do projeto:

```powershell
& ".\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd" compile exec:java "-Dexec.mainClass=TelaLogin"
```

A base padrão continua sendo `dados/BASE_GERAL.xlsx`. Para escolher outro arquivo,
acrescente `"-Dexec.args=caminho/BASE_GERAL.xlsx"`. Use uma conta ativa já cadastrada;
a tela não cria usuários nem modifica a planilha.

A autenticação usa `ServicoAutenticacao` em segundo plano, com os campos
desabilitados durante a tentativa. Senha incorreta, conta inativa e erro de leitura
recebem mensagens na tela. Se a tentativa falhar, os campos voltam a ficar
disponíveis. O sucesso abre `TelaPrincipal` e fecha o login. O terminal continua
disponível pelo `Main`.

## Janela principal — GUI-02

`TelaPrincipal` mantém o visual básico do login e mostra o nome e o perfil do
usuário conectado. O menu abre uma página por vez:

| Perfil | Páginas disponíveis |
|---|---|
| Vendedor | Início, Minha conta e Minhas vendas. |
| Apoio | Início, Minha conta e Revisão. |
| Administrador | Início, Minha conta, Vendas, Usuários, Revisão e Relatórios. |

Minha conta mostra os dados da própria sessão, incluindo matrícula para vendedor.
As páginas de vendas, revisão e relatórios reservam espaço de navegação. Administradores podem gerir contas pela página Usuários. Os serviços verificam as permissões de cada operação.

Sair da conta descarta o usuário da janela, fecha a tela principal e abre um novo
login sem campos preenchidos. A nova tela reutiliza o serviço de autenticação e
o mesmo caminho da base, inclusive quando configurado por argumento. Fechar a
janela pelo X encerra a interface.

Os sete testes de `TelaLoginTest` e os seis de `TelaPrincipalTest` verificam
autenticação, erros, menus dos três perfis, navegação, logout e troca de conta sem
herdar opções administrativas. Os testes usam dados fictícios e precisam de
ambiente gráfico; em modo headless, são ignorados. O registro histórico da
entrega GUI-02 informa **108 testes** sem falhas, erros ou ignorados. O registro
posterior da integração c3fc544 informa 119 testes e está descrito na seção
[Testes](#8-testes). Nenhuma dessas execuções foi repetida nesta revisão documental.

O login e a gestão administrativa validam campos e tratam falhas na tela. As leituras e gravações são feitas em segundo plano, com confirmação após salvar.

## Atualização P1 — Cadastro de vendas — 22/11/2026

O perfil `Vendedor` já existente agora pode cadastrar clientes e registrar suas
próprias vendas. Um administrador cadastra produtos; vendedor ou administrador
pode cadastrar contratos vinculados a um cliente. A venda aceita vários itens,
com contrato opcional, é salva como rascunho e só passa a confirmada após ação
explícita. O serviço revalida o usuário ativo persistido, o vínculo do contrato e
o escopo do vendedor; o menu não é a única barreira de autorização.

Para usar o fluxo, entre com uma conta existente e ativa:

1. Como administrador, use **7** para cadastrar ao menos um produto.
2. Como vendedor ou administrador, use **6** para cadastrar o cliente e, se
   necessário, **8** para associar um contrato ao cliente.
3. Use **9** para montar uma venda com um ou mais itens. Deixe o contrato em
   branco para uma venda avulsa.
4. Use **10** para confirmar a venda e **11** para consultar as vendas visíveis
   ao perfil.

As abas `CLIENTES`, `PRODUTOS`, `CONTRATOS`, `VENDAS` e `ITENS_VENDA` são
persistidas no mesmo `dados/BASE_GERAL.xlsx` da aba `USUARIOS`, com backup e
gravação atômica. Consulte o [esquema e as limitações](docs/planejamento/ESTRUTURA_DADOS.md).

**Limites desta entrega:** categoria e unidade são descrições de texto, sem
cadastro próprio; não há edição/inativação pela interface, cancelamento,
conclusão, auditoria completa, comissões ou solicitações de alteração. A
fotografia ao confirmar preserva código/nome/categoria/unidade, quantidade,
preço e subtotal, mas ainda não a permissão de fração ou uma política de
comissão. Subtotais são arredondados por item com `HALF_UP` para duas casas.
No código atual, Apoio consulta as vendas da equipe; registro e confirmação
continuam restritos a vendedor e administrador.

## Login local simples — 16/11/2026

Execute na raiz pelo PowerShell:

```powershell
& ".\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd" compile exec:java "-Dexec.mainClass=Main"
```

Use **4** para cadastrar um vendedor (nome, login, senha e matrícula), **1**
para entrar, **5** para sair da conta e **0** para encerrar. A opção **3** exige
login. As contas são recuperadas da aba `USUARIOS` de `dados/BASE_GERAL.xlsx`.

Registro histórico desse upgrade: compilação com Temurin 25.0.5.1 para Java 25
e **84 testes aprovados** com Maven. Os artefatos da execução ficam em `target/`.

Veja [EXPLICACAO_LOGIN.txt](EXPLICACAO_LOGIN.txt) para detalhes das mudanças,
do código reaproveitado do Marcone e dos limites.



## Atualização P0-03 — 14/11/2026

`RepositorioUsuariosExcel` salva e atualiza os três perfis na aba `USUARIOS` de
`dados/BASE_GERAL.xlsx`, preservando IDs, demais usuários e outras abas. A base é
lida na inicialização. Arquivo ausente não cria contas; base inválida interrompe
a inicialização com uma mensagem de erro e não é sobrescrita.

Para executar com o Maven da raiz:

```powershell
mvn compile exec:java "-Dexec.mainClass=Main"
# Caminho alternativo da base, passado como primeiro argumento:
mvn exec:java "-Dexec.mainClass=Main" "-Dexec.args=dados/BASE_GERAL.xlsx"
# Também é possível informar o caminho de vendas.xlsx como segundo argumento:
mvn exec:java "-Dexec.mainClass=Main" "-Dexec.args=dados/BASE_GERAL.xlsx dados/exportacao/vendas.xlsx"
mvn test
```

Cada atualização prepara e verifica um temporário, guarda a versão anterior em
`BASE_GERAL.xlsx.bak` e exige substituição atômica. A base, o backup e seus
temporários padrão estão no `.gitignore`. Não são gerados usuários administrativos
nem persistidos os exemplos da demonstração. Login e cadastro administrativo chegaram na entrega de 16/11/2026.

Na validação registrada da P0-03, foram executados **54 testes, sem falhas,
erros ou ignorados**. Veja o
[esquema implementado](docs/planejamento/ESTRUTURA_DADOS.md) e o
[relatório da P0-03](docs/planejamento/P0-03_PERSISTENCIA_USUARIOS.md), incluindo
API, comandos reais de validação e limitações de concorrência.

## Atualização P0-01 — 14/11/2026

Na entrega da P0-01, `Usuario` recebeu as especializações `Vendedor`, `Apoio`
e `Administrador`. O `Main` de demonstração exercitava suas capacidades por
referências `Usuario`, incluindo o bloqueio de autoaprovação por ID.
Os serviços de autenticação e autorização foram integrados posteriormente;
o estado atual está descrito na seção de usuários e autorização acima.

O registro dessa entrega informa **19 testes, sem falhas ou erros**
(14 de usuários e 5 de processamento), além da demonstração
do menu com as opções 2 e 0. Consulte as [decisões, comandos e limites da entrega](docs/planejamento/P0-01_USUARIOS.md).
## Documentação do projeto

| Documento | Finalidade |
|---|---|
| [Regras de negócio](docs/regras/REGRAS_DE_NEGOCIO.md) | Especificação RN01–RN11 de telecomunicações |
| [Checklist](docs/planejamento/CHECKLIST.md) | Entregas, dependências e critérios de conclusão |
| [Diagramas 01–09](docs/diagramas/README.md) | Estruturas do código atual e seus estados de implementação |
| [Modelo-alvo](docs/diagramas/DIAGRAMAS_COMPLETOS.md) | Contratos, estados, comissões, revisão e cascata |
| [Diagnóstico técnico](docs/STATUS_DO_PROJETO.md) | Fluxos ativos e lacunas |
| [Requisitos da Unidade 03](docs/requisitos/REQUISITOS_ATIVIDADE_UNIDADE_03.md) | Critérios acadêmicos e evidências |

## Estratégia e funcionalidades

- **Operação atual.** O terminal oferece login, cadastro/listagem/edição/ativação/desativação de usuários e cadastro inicial de clientes, produtos, contratos e vendas. A gestão de usuários exige administrador ativo. A persistência usa `dados/BASE_GERAL.xlsx`.
- **Integração atual.** O menu executa o processamento RDT/VNA, cruza dados com a base Claro quando disponível e gera analíticos e consolidados.
- **Próxima etapa.** Estruturar contrato com múltiplos produtos e estado por item, integrar a revisão por campo e o histórico e implementar comissão, elegibilidade e cancelamento/reativação em cascata. A Mudança de Tecnologia terá classificação própria nos relatórios.

## Tecnologias e pré-requisitos

As dependências Java estão no [pom.xml da raiz](pom.xml).

| Tecnologia | Versão/evidência | Necessidade |
|---|---|---|
| JDK | Java 21 declarado por maven.compiler.release | Compilar/executar Java; usar JDK, não apenas JRE |
| Maven | Versão não fixada; sem wrapper | Aplicação e testes Java |
| Apache POI poi-ooxml | 5.4.1 | Excel no módulo Java |
| Apache Commons CSV | 1.13.0 | CSV no módulo Java |
| Maven Compiler Plugin | 3.13.0 | Compilação do módulo |
| Exec Maven Plugin | 3.5.0 | Execução do ponto de entrada do módulo |
| Python | Versão mínima não declarada; interpretador observado na análise: 3.11.9 | Somente alternativa Python |
| pandas e openpyxl | Importados pelo script; versões não fixadas | Processamento Python |
| pywin32 / win32com.client | Importado pelo script; versão não fixada | Automação do Excel no Windows |
| Microsoft Excel desktop | Versão não declarada e instalação não verificada | Tabelas dinâmicas do Python; dispensável no Java |
| xlrd | Não importado diretamente nem fixado; mecanismo adicional para XLS no pandas | Quando utilizar XLS no Python |

Git é necessário para obter o projeto por clone. Maven precisa de acesso aos repositórios de dependências no primeiro build. As dependências Python são instaladas separadamente.

Na análise de 08/11/2026, Python, pandas e openpyxl estavam disponíveis; win32com e xlrd não foram localizados. Java/javac/Maven não foram encontrados no PATH. Isso descreve o ambiente consultado, não uma ausência comprovada em toda a máquina.

## Instalação e execução

Os comandos são para **PowerShell**, a partir da raiz do repositório, salvo indicação contrária. São instruções para o usuário executar posteriormente; não foram instaladas dependências nem gerados artefatos nesta revisão documental.

### 1. Obter o projeto

Se já possui o repositório, abra um terminal na pasta existente. Para obter uma cópia, use a URL do repositório na seção de entrega.

~~~powershell
$urlRepositorio = Read-Host "Informe a URL Git do repositorio"
git clone "$urlRepositorio" "LP2---sistema-de-vendas"
Set-Location "LP2---sistema-de-vendas"
~~~

### 2. Conferir o ambiente

Configure JDK 21 ou superior e Maven. Disponibilize seus executáveis no PATH e confira:

~~~powershell
java -version
javac -version
mvn -version
~~~

Para a alternativa Python:

~~~powershell
python --version
~~~

Python 3.11.9 foi observado, mas não é declarado como versão mínima ou única suportada. A equipe ainda deve fixar/validar as versões Python e Maven em uma máquina de apresentação.

### 3. Compilar e iniciar o menu Java

~~~powershell
mvn compile exec:java "-Dexec.mainClass=Main"
~~~

Entre com uma conta ativa em **1**. Use **3** para processar as planilhas, **5** para sair da conta e **0** para encerrar. As opções de cadastro, confirmação e consulta estão descritas na atualização P1 acima.

### 4. Preparar dados da integração especializada

Use somente amostras fictícias ou arquivos de trabalho mantidos fora do versionamento. Os padrões XLS/XLSX/CSV e as saídas são ignorados pelo .gitignore.

~~~powershell
New-Item -ItemType Directory -Force -Path "dados/importacao/analitico_da_claro", "dados/exportacao/arquivos_para_processar/saida"
~~~

- Entradas: arquivos diretamente em dados/importacao, sem busca recursiva.
- Base complementar: dados/importacao/analitico_da_claro/claro.xlsx.
- Aba preferida: Analítico; se ausente, é lida a primeira.
- No Java, Produtos e Contrato são colunas obrigatórias.
- Supervisor, Vendedor, FormaPagamento, DataInstalacao e Valor são usados na classificação e nos relatórios; a ausência pode tornar o resultado incompleto.
- CSV Java: UTF-8, vírgula ou ponto e vírgula por detecção simples. O Python usa a leitura padrão de CSV, sem a mesma detecção.
- O nome do arquivo define VNA quando contém esse texto; os demais nomes são tratados como RDT. Não use arquivos genéricos de outros segmentos esperando adaptação automática.
- Valor é campo numérico da origem, tratado historicamente como comissão nesse contexto; não é convertido automaticamente em preço ao cliente.

| Aba complementar | Colunas esperadas, com grafia do código |
|---|---|
| virtua | NM_INDICADOR_NEGOCIO, NR_CONTRATO, NM_PARCEIRO |
| tv | NM_INDICADOR_NEGOCIO, NM_PARCEIRO, DT |
| chip | DT_ATIVACAO, CD_COMTA, CONTRATO_NET |
| tel fixo | NM_INDICADOR_NEGOCIO, NM_PARCEIRO, NR_CONTRATO |

Não foi confirmado um arquivo real com esses cabeçalhos; o esquema foi extraído do código. Não renomeie CD_COMTA ou DT supondo erro sem conferir a fonte.

### 5. Compilar e executar o processamento Java

Use a opção **3** do menu após autenticar ou execute o processamento diretamente da raiz:

~~~powershell
mvn compile exec:java "-Dexec.mainClass=lp2.processamento.ExecutarProcessamento" "-Dexec.args=."
~~~

Comportamentos a considerar:

- Sem entradas, retorna aviso.
- Sem claro.xlsx, o Java gera analítico/relatórios com aviso e omite cruzamentos.
- Outra entrada da mesma empresa pode ser ignorada com aviso; não há mesclagem automática.
- Nomes de saída repetidos podem substituir arquivos anteriores; preserve cópias antes de reexecutar.
- Feche as planilhas de destino se estiverem bloqueadas por outro programa.

### 6. Alternativa Python com Excel no Windows

O caminho Java é independente desta alternativa. Para preparar um ambiente Python separado, execute manualmente:

~~~powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install pandas openpyxl pywin32
~~~

Para entradas XLS, também pode ser necessário o mecanismo xlrd:

~~~powershell
.\.venv\Scripts\python.exe -m pip install xlrd
~~~

Os pacotes não têm versões fixadas pelo projeto; instalação e fluxo completo não foram validados nesta revisão. A pasta .venv não está explicitamente ignorada na configuração atual; mantenha o ambiente local fora dos commits e confira git status antes de adicionar arquivos.

**Efeito importante do script:** ao iniciar, ele remove todos os arquivos diretamente em dados/exportacao/arquivos_para_processar/saida, antes de verificar se há entradas. Faça cópia dos resultados necessários. O fluxo Python requer a base complementar e Excel desktop funcionando.

Após preparar esses recursos:

~~~powershell
.\.venv\Scripts\python.exe src/main/python/processar_planilhas_minusculas.py
~~~

O comando não foi executado na revisão. O módulo win32com estava ausente e não houve automação do Excel.

### 7. Localizar os resultados

| Caminho | Conteúdo |
|---|---|
| dados/exportacao/arquivos_para_processar/saida/ | Arquivos por empresa, como VNA - ANALITICO dd.MM.xlsx e RDT - ANALITICO dd.MM.xlsx |
| dados/exportacao/vendas.xlsx | Consolidado dos analíticos |
| Abas Planilha1 e Planilha2 | Resumos no Java; tabelas dinâmicas nativas no Python |

O cadastro da aplicação fica em `dados/BASE_GERAL.xlsx`. As saídas acima são geradas pelo processamento RDT/VNA.
Ao registrar uma venda pelo menu, informe a empresa (`VNA` ou `RDT`) e se ela é
nova. A venda confirmada é exportada para a aba `Analítico` de `vendas.xlsx`,
com uma linha por item; `DataInstalacao` recebe a data em que o rascunho foi
cadastrado. O sistema usa `TratadorAnalitico` para classificar os produtos e
mantém os registros do sistema numa aba auxiliar oculta, preservando-os nas
consolidações seguintes. Como o cadastro comercial ainda não solicita forma de
pagamento nem supervisor, esses campos ficam vazios na exportação.

### 8. Testes

~~~powershell
mvn test
~~~

A suíte em `src/test/java/` cobre usuários, autenticação, autorização, persistência,
vendas, interface Swing e processamento de planilhas.

**Registro histórico da integração c3fc544:** a P3-01 informa execução Maven com
Java 21.0.10, **119 testes, 0 falhas, 0 erros e 0 ignorados**, além da verificação
do menu em diretório isolado com conta e planilha fictícias. Esse resultado não
foi revalidado na revisão documental de 29/11/2026. Consulte o
[diagnóstico](docs/STATUS_DO_PROJETO.md) para os registros das entregas anteriores.

## Gestão de usuários em Swing

A janela de administração lista, cadastra, edita, ativa e desativa usuários via serviços persistentes. A demonstração GUI-05 cobre login dos três perfis e reabertura das telas com dados fictícios. [Roteiro](docs/planejamento/GUI-05_DEMONSTRACAO.md) · [Bases de exemplo](dados/exemplos/README.md)

## Fluxo comercial no terminal

| Opção | Operação |
|---|---|
| 11 | Consulta vendas, contratos e itens. Exibe contagem por contrato e agrupa produtos repetidos por quantidade, preservando os itens individuais. |
| 15–16 | Consultam estado e comissão por item e a origem do cadastro importado. Apoio e ADM atualizam o estado com motivo. |
| 17–19 | Registram, relatam e cancelam Mudanças de Tecnologia. Vendedor registra e consulta as próprias operações. ADM registra para vendedor ativo. Apoio e ADM cancelam. |
| 20 | Importa CSV UTF-8 ou Excel de contratos e analíticos RDT/VNA. Apoio e ADM podem confirmar uma carga inicial explícita de estados históricos. |
| 21–23 | Solicitam alterações, consultam pedidos e revisam por campo com confirmação explícita e motivo. Para pedir reativação, selecione `REATIVACAO_ITEM` e informe o ID do item. |

O cadastro manual aceita código de empresa e número, com caminho legado para contratos sem empresa. A importação continua conciliando o número global e encaminha homônimos para revisão manual. Grave números com zeros iniciais como texto no Excel. Na aba `CONTRATOS` use `NUMERO,CLIENTE_ID,ATIVO`. No analítico RDT/VNA use `Contrato,Produtos` e `CLIENTE_ID` ou a combinação `IdCliente,Cliente` que corresponda de forma única à identificação e ao nome de um cliente ativo já cadastrado. Um `ATIVO` explícito aceita true ou false. Sem essa coluna, contratos novos seguem o cadastro ativo e a situação dos existentes é preservada. Linhas analíticas repetidas são conciliadas quando trazem os mesmos dados do contrato.

Para carga histórica, use somente uma exportação oficial com `ITEM_ID` da base e `STATUS` explícito (`CADASTRADA`, `AGENDADA`, `INSTALADA` ou `CANCELADA`). Apoio/ADM confirma a origem e a carga, que grava somente itens confirmados sem histórico; estado sem `ITEM_ID` válido é rejeitado. `DataInstalacao`, indicadores e outros campos não são convertidos em estados. Alterações posteriores seguem as opções 22 e 23 e as transições vigentes. Divergências em estado, cliente e atividade são revisadas separadamente. A recusa preserva o valor atual. Vendas avulsas não participam do ciclo por item, histórico, cancelamento/reativação nem elegibilidade operacional. A opção 20 informa o ID de cada contrato novo para consulta de origem na opção 15.

Itens confirmados vinculados a contratos começam cadastrados. O produto principal segue VIRTUA > TV > CHIP > FONE. VIRTUA cancela todos os itens ativos, TV preserva VIRTUA e os demais cancelam individualmente. A raiz restaura os itens ainda cancelados pelo mesmo grupo.

Preço, comissão calculada e comissão elegível são valores distintos. A opção 15 identifica os tipos por categoria (`VIRTUA`, `TV`, `CHIP`, `FONE`, `MESH` ou `WI-FI MESH`). Use os nomes `VIRTUA 600 MB` ou `600 MB` para o plano comum e `SOLAR VIRTUA 600 MB` para SOLAR. A opção 18 apresenta R$ 5,00 por Mudança de Tecnologia e sua elegibilidade até o cancelamento.

Para revisar comissão de um item, informe `ITEM_ID` e `COMISSAO` na opção 20. `MENSALIDADE` é opcional e fica registrada como evidência da origem, separada do preço local. A coluna `Valor` do analítico externo exige valor atribuível a um único item. Pacotes precisam de `COMISSAO` explícita. Em linhas exportadas pelo próprio sistema, `Valor` continua sendo preço. A opção 22 mostra os valores anterior e importado, a origem e a decisão com responsável e motivo. A opção 15 apresenta a comissão aprovada junto aos resultados de cálculo e elegibilidade.

A importação mantém a chave global e mostra na opção 20 as pendências de empresa, cliente, contrato e item para correção manual. A identificação da origem usa RDT/VNA declarados, nomes de origem reconhecidos e evidências já registradas. Conflitos de empresa impedem a aplicação do contrato correspondente.

O repositório aceita fotografias de apurações já fechadas, com período, responsável, data e itens. Os valores calculado, elegível e apurado são preservados como valores da época. Fechamento operacional e registro de pagamentos aguardam critérios comerciais. [Decisões comerciais pendentes](docs/DECISOES_COMERCIAIS_PENDENTES.md)

## Arquitetura

Os repositórios compartilham a base central e serializam gravações na JVM com backup e troca atômica por `PlanilhasIO`. Serviços de domínio coordenam os fluxos e revalidam os perfis. [UML consolidado](docs/diagramas/DIAGRAMAS_COMPLETOS.md)

## Cinco situações de risco

As mitigações abaixo orientam a evolução dos serviços atuais.

### Risco 1 — Revisão ou reativação fora da permissão do perfil

- **Situação:** um vendedor solicita correção ou reativação de uma venda.
- **Problema:** se o novo serviço confiar apenas na opção exibida pelo menu, uma chamada direta pode contornar a permissão.
- **Impacto:** uma alteração pode ser aplicada por usuário fora do próprio escopo ou sem autorização de Apoio/ADM.
- **Mitigação:** `ServicoImportacao#revisar` verifica conta ativa, perfil e autoria. `ServicoCancelamento#transicionar` revalida o perfil e grava responsável e grupo junto à alteração.
- **Classes relacionadas:** `ServicoAutorizacao`, `ServicoAutenticacao`, `ServicoUsuarios`, `ServicoVendas`, `ServicoImportacao`, `ServicoCancelamento` e `Usuario`.

### Risco 2 — Valor importado convertido silenciosamente em zero

- **Situação:** uma planilha traz Valor como 1.234,56 ou texto inválido.
- **Problema:** TabelaDados.numero substitui vírgula por ponto e retorna zero se a conversão falhar; não distingue erro de valor zero.
- **Impacto:** GeradorRelatorios pode apresentar total menor sem indicar qual registro foi descartado.
- **Mitigação:** validar formato monetário por fonte, rejeitar/avisar por registro e usar BigDecimal no futuro domínio comercial.
- **Métodos relacionados:** `TabelaDados#numero`, `GeradorRelatorios#criar` e `PlanilhasIO#ler`.

### Risco 3 — Arquivo classificado no parceiro incorreto

- **Situação:** arquivo da VNA renomeado sem VNA no nome, é colocado em dados/importacao.
- **Problema:** a classificação atual assume RDT para nomes sem VNA e aplica filtros de parceiros/códigos específicos.
- **Impacto:** dados podem ser atribuídos à empresa errada ou excluídos inadequadamente.
- **Mitigação:** validar a origem do lote antes de comparar os contratos da base.
- **Métodos relacionados:** `ProcessadorPlanilhas#executar`, `TratadorAnalitico#tratar` e `ComplementadorClaro#adicionar`.

### Risco 4 — Perda de resultados ao reexecutar

- **Situação:** processamento da mesma empresa é repetido no mesmo dia, ou a alternativa Python é iniciada.
- **Problema:** Java usa nomes por empresa e dd.MM com substituição do destino; o Python limpa previamente todos os arquivos da pasta de saída.
- **Impacto:** resultados anteriores podem ser perdidos; a gravação temporária do Java não é backup ou histórico de versões.
- **Mitigação:** preservar cópias, identificar execuções, definir política de substituição e revisar futuramente a limpeza do script.
- **Métodos relacionados:** `ProcessadorPlanilhas#limparPastaSaida` e `PlanilhasIO#salvar`.

### Risco 5 — Conciliação com esquema complementar incompleto

- **Situação:** claro.xlsx não possui coluna de parceiro ou código esperada em uma aba.
- **Problema:** TabelaDados.selecionarColunas preenche campos ausentes com null; filtros podem deixar de excluir registros e alguns avisos só aparecem no console.
- **Impacto:** relatório de contratos divergentes pode parecer completo sem respeitar o escopo empresarial.
- **Mitigação:** validar cabeçalhos obrigatórios por aba, interromper ou sinalizar lote incompleto e propagar avisos ao resultado.
- **Métodos relacionados:** `ComplementadorClaro#adicionar`, `TabelaDados#selecionarColunas` e `CruzadorContratos#cruzar`.

## Regras identificadas com implementação pendente

| Regra | Pendência |
|---|---|
| RN01 e RN06 | Confirmar chave por empresa e vínculos externos insuficientes. Revisão de comissões disponível para valores identificados por item. |
| RN04 e RN05 | Obter exportação oficial com `ITEM_ID` e `STATUS` explícito; definir critério para empates ou contratos só com adicionais. Estados não são inferidos dos analíticos RDT/VNA e avulsas ficam fora do ciclo por item. |
| RN06 e RN10 | Confirmar tabela e vigência, combos, elegibilidade de secundários e tratamento de valores pagos. A fotografia fechada já pode ser persistida. A operação de fechamento depende de critérios comerciais. |
| RN07 | Encerrada pela P2-02: nenhuma exceção comercial será autorizada. O fluxo continua exigindo aprovação explícita por campo e bloqueia violações de invariantes; divergências devem ser corrigidas na origem. |
| RN08 | A trilha inclui cadastros importados e fotografias fechadas. Faltam fluxo de fechamento e registros anteriores à implantação. |
| Recomendação por idade | Confirmar faixas etárias e fonte autorizada de idade. Cliente atualmente não tem data de nascimento. |

## Desenvolvimento colaborativo

O repositório possui histórico Git, mas não comprova uma convenção histórica de branches/commits nem a participação de todos os integrantes. Para os próximos trabalhos, adotam-se como diretrizes documentais, sem alterar configuração:

- Branches por tarefa: docs/descricao, feat/descricao ou fix/descricao.
- Commits com objetivo claro e mudanças de escopo limitado; não misturar implementação e documentação sem necessidade.
- Tarefas com responsável, critério de aceitação e evidência; Issues ou quadro da equipe são possibilidades, não ferramentas já implantadas.
- Revisar impactos nas RN, atualizar status/UML quando pertinente e executar testes disponíveis antes de integrar.
- Identificar corretamente autoria e contribuição de cada integrante; não usar variantes de nome como prova de pessoas diferentes.
- Preservar português nos identificadores do domínio, convenções Java e nomes próprios de APIs externas.
- Não versionar credenciais, dados comerciais reais ou ambientes locais. Conferir o conteúdo antes de adicionar arquivos.

Cada integrante deve registrar suas contribuições e evidências de teste.

## Integrantes

Equipe registrada no checklist. Confirmar nomes completos e matrículas.

| Integrante | Nome completo | Matrícula |
|---|---|---|
| 1 | Jefferson | A preencher |
| 2 | Marcone | A preencher |
| 3 | Faby | A preencher |

## Repositório e apresentação acadêmica

- **Repositório:** [LP2 — Sistema de vendas](https://github.com/JeffersonDeylane/LP2---sistema-de-vendas).
- **Prazo e turma:** conferir no enunciado/SIGAA.
- **Responsável único pelo envio:** a definir.
- **Pacote de código-fonte ZIP:** preparar e conferir na entrega; ainda não gerado.
- **Apresentação:** demonstrar sistema interativo funcionando, diagrama, cinco riscos, código e decisões de modelagem.
- **Envio:** por apenas um integrante no SIGAA, conforme requisitos fornecidos.

A apresentação é obrigatória. Conforme a atividade transcrita, ausência de demonstração ou sistema que não execute implica nota zero. Confirmar o texto original e validar a máquina de apresentação antes da entrega. O [checklist acadêmico](docs/requisitos/REQUISITOS_ATIVIDADE_UNIDADE_03.md) mantém as pendências e evidências.
