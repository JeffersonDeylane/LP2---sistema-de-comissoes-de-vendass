# Exemplos de preparação de dados

Dados inteiramente fictícios, preparados em 29/11/2026 para dar evidência às
tarefas de pré-código do checklist. A busca nos arquivos atuais, na documentação
e nos nomes de arquivos do histórico Git não identificou a cópia anterior com
múltiplos itens. Os relatos de demonstrações em diretórios temporários permanecem
válidos como registros históricos; a ausência dessa cópia no checkout não prova
que ela nunca foi criada.

## Arquivos e resultados esperados

| Arquivo | Conteúdo | Resultado esperado |
|---|---|---|
| [BASE_GERAL_EXEMPLO.xlsx](BASE_GERAL_EXEMPLO.xlsx) | Seis abas do esquema atual, três usuários, um cliente, dois produtos, um contrato e uma venda confirmada com dois itens. | Reabrir a base e recuperar um contrato com dois itens por meio da venda vinculada, com total de R$ 150,00. |
| [CONTRATO_NOVO.csv](CONTRATO_NOVO.csv) | Contrato de ID 2, número `000002`, cliente 1 e `ATIVO=true`. | Reconhecer um contrato ausente da base de exemplo. |
| [CONTRATO_DIVERGENTE.csv](CONTRATO_DIVERGENTE.csv) | Contrato de ID 1, número `000001`, cliente 1 e `ATIVO=false`. | Identificar a diferença em `ATIVO`, que está `true` na base, preservando a situação atual enquanto não houver revisão. |

As abas são `USUARIOS`, `CLIENTES`, `PRODUTOS`, `CONTRATOS`, `VENDAS` e
`ITENS_VENDA`, com os cabeçalhos, tipos de célula e vínculos do
[esquema atual](../../docs/planejamento/ESTRUTURA_DADOS.md). IDs são numéricos,
situações são booleanas e números de contrato são texto, preservando os zeros à
esquerda. Datas ISO e decimais em texto seguem o formato exigido pelos repositórios.
Não há fórmulas nas linhas de dados.

O contrato `000001` pertence ao cliente 1. A venda 1 referencia esse contrato e
o vendedor 2. Seus itens referenciam os produtos 1 e 2, com quantidade 1, preços
de R$ 100,00 e R$ 50,00 e fotografias comerciais correspondentes. Esses valores
são preços fictícios ao cliente, não comissões nem uma tabela comercial oficial.

## Contas de demonstração

| Login | Perfil | Matrícula |
|---|---|---|
| `exemplo.admin` | Administrador | Não se aplica. |
| `exemplo.vendedor` | Vendedor | `EX-002` |
| `exemplo.apoio` | Apoio | Não se aplica. |

A senha fictícia das três contas é `Exemplo123!`. A aba `USUARIOS` armazena apenas
hashes PBKDF2 com salt no formato já aceito por `Senhas`; essa senha serve somente
para estes exemplos.

## Entradas de importação

Os CSVs usam UTF-8, separador `;` e as quatro colunas atuais de `CONTRATOS`:
`ID;NUMERO;CLIENTE_ID;ATIVO`. Como CSV não tem tipos de célula, IDs e booleanos
estão representados em texto; sua interpretação pertence ao futuro importador.
Os IDs indicados são os valores destes cenários, sem reservar IDs na base real.

Essas entradas são recortes de contratos para a futura P2-01. Elas não são
planilhas RDT/VNA e não devem ser processadas pela opção 3 do terminal, que exige
outro esquema. O importador comercial e a revisão por campo ainda estão pendentes;
os resultados da tabela são os cenários esperados, sem importação automática
implementada nesta entrega. As decisões de chave e identificação de itens da
P1-01 continuam em aberto.

## Verificação e uso

[ExemplosPreparacaoDadosTest](../../src/test/java/ExemplosPreparacaoDadosTest.java)
confere a leitura pelos repositórios Java, os três logins, os vínculos, os dois
itens, os totais, os zeros à esquerda e as diferenças das entradas. Os testes
somente leem os exemplos e verificam que a base permanece com os mesmos bytes.

Em 29/11/2026, foram executados somente os três testes dessa classe, com
compilação para Java 21: **3 testes, 0 falhas, 0 erros e 0 ignorados**.
Essa verificação não é uma nova execução da suíte histórica de 119 testes.

```powershell
& ".\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd" "-Dtest=ExemplosPreparacaoDadosTest" test
```

Para uma demonstração que grave dados, trabalhe em uma cópia:

```powershell
New-Item -ItemType Directory -Force target/demonstracao-exemplos | Out-Null
Copy-Item -LiteralPath dados/exemplos/BASE_GERAL_EXEMPLO.xlsx -Destination target/demonstracao-exemplos/BASE_GERAL.xlsx
& ".\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd" compile exec:java "-Dexec.mainClass=Main" "-Dexec.args=target/demonstracao-exemplos/BASE_GERAL.xlsx"
```

Execute os comandos na raiz do projeto com JDK 21 ou superior configurado. A base
principal em `dados/BASE_GERAL.xlsx` e seus arquivos de importação não são usados
pelos testes destes exemplos.
