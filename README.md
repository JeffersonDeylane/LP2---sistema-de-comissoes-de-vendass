# Sistema de vendas de telecomunicações

Projeto de Linguagem de Programação II em Java para registrar vendas e contratos de telecomunicações, acompanhar a instalação dos produtos, revisar divergências de planilhas de parceiros e apurar comissões por vendedor. A estratégia segue as [regras RN01–RN11](docs/regras/REGRAS_DE_NEGOCIO.md) e o [UML](docs/diagramas/DIAGRAMAS_COMPLETOS.md).

Auditoria de 30/11/2026. A suíte completa e o empacotamento passaram com 235 testes, sem falhas, erros ou ignorados; o terminal e os fluxos Swing foram verificados com dados temporários. O terminal oferece cadastro e confirmação de vendas, acompanhamento dos itens, revisão por campo, apuração e pagamentos. [Auditoria final](docs/AUDITORIA_FINAL.md) · [UML atual](docs/diagramas/DIAGRAMAS_COMPLETOS.md)

## Usuários e autorização — P0-06 e P0-07

O cadastro administrativo passa por `ServicoAutenticacao`. `ServicoUsuarios`
implementa listagem, edição de nome/login, ativação/desativação e exclusão com persistência
em Excel. No terminal, as opções 12, 13, 14 e 24 oferecem essas operações ao
administrador. A exclusão pede confirmação e só permite remover contas sem vínculos
com vendas ou histórico, preservando a própria conta e o último administrador ativo.
Contas com vínculos podem ser desativadas. O último administrador ativo não pode ser desativado; a
autodesativação com outro administrador ativo encerra a sessão no terminal.

O serviço confere a conta persistida. Vendedor consulta as próprias vendas, sugere correções e pede reativação dos próprios itens. Apoio e ADM revisam pedidos de terceiros e executam as transições comerciais. ADM gerencia usuários e catálogo. O tratamento RDT/VNA no terminal exige conta ativa de Apoio ou ADM.

## Tela de login — GUI-01

`TelaLogin` apresenta uma interface Swing básica, com login, senha oculta e botão
Entrar. A tecla Enter também envia o formulário. As mensagens aparecem na própria
janela, sem ícones ou cores personalizados.

No Windows, abra **`Iniciar.vbs` com dois cliques**. O iniciador procura um JDK 21
ou superior, compila em uma pasta isolada dentro de `target/interface` e abre o
login sem precisar de terminal. Na primeira execução, o Maven pode baixar
dependências. Se houver erro, uma janela informa o problema; o registro fica em
`target/interface-inicializacao.log`.

Para iniciar pelo terminal, a alternativa continua disponível:

```powershell
& ".\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd" compile exec:java "-Dexec.mainClass=TelaLogin"
```

A base padrão continua sendo `dados/BASE_GERAL.xlsx`. Para escolher outro arquivo,
acrescente `"-Dexec.args=caminho/BASE_GERAL.xlsx"` ou use **Escolher base** no login.
**Primeiro acesso** permite cadastrar um administrador somente se a base estiver
sem usuários. Uma base existente com contas não pode ser reinicializada por esse botão.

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
| Vendedor | Início, Minha conta, Cadastros, Minhas vendas, Solicitações, Mudanças de Tecnologia, Importação e Relatórios do perfil. |
| Apoio | Início, Minha conta, Vendas da equipe, Revisão, Estados e histórico, Mudanças de Tecnologia, Importação, Relatórios do perfil e Processamento. |
| Administrador | Todas as áreas, incluindo Usuários, cadastro de produtos e sincronização da exportação de vendas. |

Minha conta mostra os dados da própria sessão, incluindo matrícula para vendedor.
**Pagamentos** está disponível nos três perfis: selecione uma comissão elegível e
registre o pagamento integral com motivo ou comprovante. Vendedor acessa apenas
as próprias comissões; Apoio e ADM acessam a equipe. A comissão aprovada vigente
tem prioridade sobre a calculada. Pagamentos duplicados ou parciais são recusados.
Cancelamento não apaga nem estorna um pagamento. Somente ADM autoriza o estorno
integral, preservando o original e registrando motivo, responsável e data.
Esses registros não executam transferências bancárias nem alteram apurações fechadas.
Uma revisão de comissão pendente bloqueia o fechamento daquele item, não cancela
uma aprovação anterior nem substitui a comissão calculada elegível para pagamento;
o critério segue DC09 até uma decisão revisada ser aprovada.
As páginas executam as operações pelos serviços existentes, com leitura e gravação
em segundo plano. Em **Cadastros**, registre clientes, produtos (ADM) e contratos.
Em **Nova venda**, escolha cliente, contrato opcional, empresa, produtos e quantidades;
salve o rascunho e confirme pela aba **Consultar vendas**. A confirmação também
exporta para `exportacao/vendas.xlsx`, ao lado da base selecionada.

**Solicitações/Revisão** permite propor alterações e aprovar ou recusar pedidos de
terceiros com motivo. **Estados e histórico** consulta itens, comissões e eventos,
altera estados e reativa pela origem. **Mudanças de Tecnologia** mantém essas operações
separadas das vendas. **Relatórios** respeita o perfil, filtra pela data de cadastro
(ou fechamento para fotografias) e permite salvar o texto.

Em **Importação**, selecione Excel/CSV e acompanhe as pendências. **Processamento**
permite escolher a pasta de trabalho, adicionar arquivos e a base complementar,
processar e abrir os resultados. A substituição da saída exige confirmação.
A tabela de comissões e o fechamento podem ser gerenciados pelas opções 25 a 28 do terminal. Administradores continuam gerindo contas em **Usuários**.

Sair da conta descarta o usuário da janela, fecha a tela principal e abre um novo
login sem campos preenchidos. A nova tela reutiliza o serviço de autenticação e
o mesmo caminho da base, inclusive quando configurado por argumento. Fechar a
janela pelo X encerra a interface.

`TelaLoginTest`, `TelaPrincipalTest` e `TelaUsuariosTest` verificam autenticação,
erros, permissões, navegação e gestão administrativa. Usam dados fictícios e
precisam de ambiente gráfico; em modo headless, são ignorados.

O login e a gestão administrativa validam campos e tratam falhas na tela. As leituras e gravações são feitas em segundo plano, com confirmação após salvar.

## Terminal

Com JDK 21 ou superior configurado, execute na raiz do projeto:

```powershell
& '.\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd' compile exec:java '-Dexec.mainClass=Main'
```

Entre com uma conta ativa. As opções disponíveis dependem do perfil; os serviços
também verificam a conta persistida e o escopo antes de executar cada operação.
O primeiro argumento de `Main` permite escolher outra base; o segundo configura
o arquivo de exportação de vendas.

Para demonstrações, use os [scripts e o roteiro de apresentação](docs/apresentacao/README.md),
que preparam uma cópia isolada com contas e dados fictícios.

## Documentação do projeto

| Documento | Finalidade |
|---|---|
| [Regras de negócio](docs/regras/REGRAS_DE_NEGOCIO.md) | Especificação RN01–RN11 de telecomunicações |
| [Checklist](docs/planejamento/CHECKLIST.md) | Entregas, dependências e critérios de conclusão |
| [Decisões técnicas](docs/planejamento/DECISOES_E_PENDENCIAS.md) | Persistência, autenticação e autorização |
| [Apresentação](docs/apresentacao/README.md) | Roteiro, requisitos e scripts de demonstração |
| [Diagramas 01–09](docs/diagramas/README.md) | Estruturas do código atual e seus estados de implementação |
| [Modelo-alvo](docs/diagramas/DIAGRAMAS_COMPLETOS.md) | Contratos, estados, comissões, revisão e cascata |
| [Diagnóstico técnico](docs/STATUS_DO_PROJETO.md) | Fluxos ativos e lacunas |
| [Requisitos da Unidade 03](docs/requisitos/REQUISITOS_ATIVIDADE_UNIDADE_03.md) | Critérios acadêmicos e evidências |

## Estratégia e funcionalidades

- **Operação atual.** O terminal oferece login, cadastro/listagem/edição/ativação/desativação/exclusão de usuários e cadastro inicial de clientes, produtos, contratos e vendas. A gestão de usuários exige administrador ativo. A persistência usa `dados/BASE_GERAL.xlsx`.
- **Integração atual.** O menu executa o processamento RDT/VNA, cruza dados com a base Claro quando disponível e gera analíticos e consolidados.
- **Evolução.** O estado das entregas está no checklist. Tabelas, exceções e critérios comerciais ainda abertos estão nas [decisões pendentes](docs/DECISOES_COMERCIAIS_PENDENTES.md).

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
Java 21.0.10, **119 testes, 0 falhas, 0 erros e 0 ignorados**. A validação
vigente de 30/11/2026 executou **235 testes, 0 falhas, 0 erros e 0 ignorados**,
e gerou o JAR com `mvn package`.
Consulte a [auditoria final](docs/AUDITORIA_FINAL.md) para a evidência atual e
os [registros históricos](docs/STATUS_DO_PROJETO.md).

## Gestão de usuários em Swing

A janela de administração lista, cadastra, edita, ativa, desativa e exclui usuários via serviços persistentes. A exclusão exige confirmação e as mesmas verificações do terminal. A demonstração GUI-05 cobre login dos três perfis e reabertura das telas com dados fictícios. [Roteiro](docs/planejamento/GUI-05_DEMONSTRACAO.md) · [Bases de exemplo](dados/exemplos/README.md)

## Fluxo comercial no terminal

1. Como administrador, use **7** para cadastrar os produtos.
2. Como vendedor ou administrador, use **6** para cadastrar o cliente e **8**
   para cadastrar um contrato, quando houver vínculo.
3. Use **9** para montar a venda com um ou mais itens. Deixe o contrato vazio
   para uma venda avulsa.
4. Use **10** para confirmar e **11** para consultar as vendas do seu escopo.

Os dados comerciais compartilham a base Excel com os usuários, com backup e
gravação atômica. Consulte o [esquema de dados](docs/planejamento/ESTRUTURA_DADOS.md).

| Opção | Operação |
|---|---|
| 11 | Consulta vendas, contratos e itens. Exibe contagem por contrato e agrupa produtos repetidos por quantidade, preservando os itens individuais. |
| 15–16 | Consultam estado, comissão, origem do cadastro e histórico completo dos itens, com responsável, perfil, data, valores anterior/novo, motivo, origem e grupo. Apoio e ADM atualizam o estado com motivo. A mesma consulta autorizada atende Estados e histórico na GUI. |
| 17–19 | Registram, relatam e cancelam Mudanças de Tecnologia. Vendedor registra e consulta as próprias operações. ADM registra para vendedor ativo. Apoio e ADM cancelam. |
| 20 | Importa CSV UTF-8 ou Excel de contratos e analíticos RDT/VNA. Apoio e ADM podem confirmar uma carga inicial explícita de estados históricos. |
| 21–23 | Solicitam alterações, consultam pedidos e revisam por campo com confirmação explícita e motivo. Para pedir reativação, selecione `REATIVACAO_ITEM` e informe o ID do item. |
| 25 e 26 | Consultam a tabela de comissões vigente. O ADM registra uma vigência por grupo, chave, modalidade, base, valor e datas. |
| 27 e 28 | O ADM vê a prévia do período e fecha a apuração. Apoio e ADM consultam as apurações fechadas. |

O cadastro manual aceita código de empresa e número, com caminho legado para contratos sem empresa. A importação continua conciliando o número global e encaminha homônimos para revisão manual. Grave números com zeros iniciais como texto no Excel. Na aba `CONTRATOS` use `NUMERO,CLIENTE_ID,ATIVO`. No analítico RDT/VNA use `Contrato,Produtos` e `CLIENTE_ID` ou a combinação `IdCliente,Cliente` que corresponda de forma única à identificação e ao nome de um cliente ativo já cadastrado. Um `ATIVO` explícito aceita true ou false. Sem essa coluna, contratos novos seguem o cadastro ativo e a situação dos existentes é preservada. Linhas analíticas repetidas são conciliadas quando trazem os mesmos dados do contrato.

Para carga histórica, use somente uma exportação oficial com `ITEM_ID` da base e `STATUS` explícito (`CADASTRADA`, `AGENDADA`, `INSTALADA` ou `CANCELADA`). Apoio/ADM confirma a origem e a carga, que grava somente itens confirmados sem histórico; estado sem `ITEM_ID` válido é rejeitado. `DataInstalacao`, indicadores e outros campos não são convertidos em estados. Alterações posteriores seguem as opções 22 e 23 e as transições vigentes. Divergências em estado, cliente e atividade são revisadas separadamente. A recusa preserva o valor atual. Vendas avulsas não participam do ciclo por item, histórico, cancelamento/reativação nem elegibilidade operacional. A opção 20 informa o ID de cada contrato novo para consulta de origem na opção 15.

Itens confirmados vinculados a contratos começam cadastrados. O produto principal segue VIRTUA > TV > CHIP > FONE. VIRTUA cancela todos os itens ativos, TV preserva VIRTUA e os demais cancelam individualmente. A raiz restaura os itens ainda cancelados pelo mesmo grupo.

Preço, comissão calculada e comissão elegível são valores distintos. A opção 15 identifica os tipos por categoria (`VIRTUA`, `TV`, `CHIP`, `FONE`, `MESH` ou `WI-FI MESH`). Use os nomes `VIRTUA 600 MB` ou `600 MB` para o plano comum e `SOLAR VIRTUA 600 MB` para SOLAR. A opção 18 apresenta R$ 5,00 por Mudança de Tecnologia e sua elegibilidade até o cancelamento.

O cálculo consulta a aba `TABELA_COMISSOES` na data de confirmação da venda. Sem a aba, vale a tabela padrão com os valores confirmados da RN06 e da RN09. VIRTUA e CHIP são procurados pelo código do produto e depois pelo nome do plano. TV usa a chave do combo, como `TV`, `TV+CHIP` ou `TV+FONE`. Quando não há chave exata, vale o curinga mais específico, como `TV+VIRTUA+*`. Adicionais usam a categoria e podem multiplicar o valor pela quantidade. Uma nova vigência encerra na véspera a vigência aberta da mesma chave. Sobreposições são recusadas. Planos e combos sem linha na tabela continuam sem comissão.

Para revisar comissão de um item, informe `ITEM_ID` e `COMISSAO` na opção 20. `MENSALIDADE` é opcional e fica registrada como evidência da origem, separada do preço local. A coluna `Valor` do analítico externo exige valor atribuível a um único item. Pacotes precisam de `COMISSAO` explícita. Em linhas exportadas pelo próprio sistema, `Valor` continua sendo preço. A opção 22 mostra os valores anterior e importado, a origem e a decisão com responsável e motivo. A opção 15 apresenta a comissão aprovada junto aos resultados de cálculo e elegibilidade.

A importação mantém a chave global e mostra na opção 20 as pendências de empresa, cliente, contrato e item para correção manual. A identificação da origem usa RDT/VNA declarados, nomes de origem reconhecidos e evidências já registradas. Conflitos de empresa impedem a aplicação do contrato correspondente.

A comissão aprovada na revisão prevalece sobre a calculada. Sem aprovação, vale a calculada. Em qualquer caso, o valor só entra na apuração quando o item é elegível. No fechamento (opção 27), a competência do item é a data em que ele passou a INSTALADA. Para a Mudança de Tecnologia, vale a data do cadastro. Itens com revisão de comissão pendente, sem valor ou com principal não instalado aparecem como pendência e ficam fora da apuração. Um item ou operação já apurado nunca volta a ser apurado, mesmo em período sobreposto. A fotografia fechada preserva os valores da época e não registra pagamento. [Decisões comerciais](docs/DECISOES_COMERCIAIS_PENDENTES.md) Pagamentos e estornos são registrados separadamente, conforme a DC09.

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
| RN04 | Obter exportação oficial com `ITEM_ID` e `STATUS` explícito. Estados não são inferidos dos analíticos RDT/VNA e avulsas ficam fora do ciclo por item. |
| RN06 e RN10 | Tabela, vigências, precedência e fechamento implementados. Faltam os valores dos planos VIRTUA e CHIP e dos combos ainda não informados, cadastrados pela opção 26 quando confirmados. Pagamentos e estornos seguem a DC09. |
| RN07 | Encerrada pela P2-02: nenhuma exceção comercial será autorizada. O fluxo continua exigindo aprovação explícita por campo e bloqueia violações de invariantes; divergências devem ser corrigidas na origem. |
| RN08 | A trilha inclui cadastros importados e as apurações fechadas pela opção 27. Faltam os registros anteriores à implantação. |
| Recomendação por idade | Confirmar faixas etárias e fonte autorizada de idade. Cliente atualmente não tem data de nascimento. |

## Desenvolvimento colaborativo

Diretrizes para organizar as contribuições da equipe:

- Branches por tarefa: docs/descricao, feat/descricao ou fix/descricao.
- Commits com objetivo claro e mudanças de escopo limitado; não misturar implementação e documentação sem necessidade.
- Tarefas com responsável, critério de aceitação e evidência no checklist.
- Revisar impactos nas RN, atualizar status/UML quando pertinente e executar testes disponíveis antes de integrar.
- Identificar corretamente autoria e contribuição de cada integrante.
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
