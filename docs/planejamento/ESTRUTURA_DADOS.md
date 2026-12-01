# Estrutura de persistência por planilhas

## USUARIOS — implementado na P0-03

**Atualização** · 24/11/2026. A API usa `dados/BASE_GERAL.xlsx` por padrão,
relativo ao diretório de execução. `RepositorioUsuariosExcel(Path arquivo)`
permite escolher outro caminho; o primeiro argumento do `Main` configura essa
mesma localização. O repositório Git contém a base e o backup com a conta de
administrador de demonstração. A revisão desses arquivos é acompanhada na P0-06.

A primeira linha deve conter exatamente estas sete colunas, nesta ordem:

| Coluna | Tipo da célula Excel | Contrato |
|---|---|---|
| `ID` | Numérico | Inteiro de 1 a 2147483647, único e imutável na entidade. |
| `NOME` | Texto | Obrigatório, conforme `Usuario`. |
| `LOGIN` | Texto | Obrigatório; unicidade sem distinguir maiúsculas/minúsculas. A grafia original é preservada. |
| `SENHA_HASH` | Texto | Conteúdo de `Usuario.getSenhaHash()`, obrigatório e preservado. Não existe campo de senha em texto puro. |
| `PERFIL` | Texto | Exatamente `VENDEDOR`, `APOIO` ou `ADMINISTRADOR`. |
| `ATIVO` | Booleano | Valor lógico nativo do Excel, sem conversão de texto para booleano. |
| `MATRICULA` | Texto ou célula vazia | Obrigatória para Vendedor; vazia para Apoio e Administrador. |

Não são aceitas fórmulas nos registros, colunas extras ou espaços externos em
textos. Os construtores do domínio continuam validando os campos. Linhas
inteiramente vazias são ignoradas; qualquer outro registro inválido impede a
carga completa. O erro identifica arquivo, aba e linha ou ID, sem imprimir hashes.

`PERFIL` determina a subclasse construída pelos construtores existentes, com o ID
original. Perfil desconhecido, ID repetido, login repetido, campos ou tipos
inválidos são recusados. Não há conversão para um perfil padrão nem descarte
silencioso de usuários.

`listar()` relê a base e devolve novas instâncias. `salvar(Usuario)` relê e valida
todos os usuários antes de inserir ou substituir pelo ID; altera apenas a linha
correspondente, mantendo posições, definições da aba e demais abas. Alterações
somente em memória não são persistidas até chamar `salvar`. `proximoId()` calcula
o maior ID persistido mais um, incluindo
inativos; não usa tamanho da lista e não reinicia ao recriar o repositório.
Esgotamento do intervalo é um erro. Após a primeira exclusão, o nome definido
`ULTIMO_ID_USUARIO` guarda o maior ID já utilizado, sem mudar as sete colunas.
`proximoId()` também considera esse valor para não reaproveitar IDs excluídos.

`ServicoUsuarios.excluir` exige administrador ativo, impede excluir a própria
conta ou o último administrador ativo e recusa usuários com vínculos comerciais
ou de histórico. A exclusão remove a linha de `USUARIOS`, preserva as demais
linhas e abas e usa a mesma gravação com backup. O backup conserva a versão anterior.

Arquivo inexistente corresponde a uma base inicial vazia, criada apenas no
primeiro salvamento. Arquivo existente vazio/corrompido, aba ausente, cabeçalho
incompatível ou falha de acesso geram `PersistenciaUsuariosException`, preservando
a causa técnica. Uma base inválida também impede novas gravações.

### Backup e gravação segura

`PlanilhasIO.salvarComBackup` grava um temporário na mesma pasta e o reabre com
POI para conferir sua legibilidade. Se a base já existir, copia seus bytes para
outro temporário e substitui atomicamente o backup `<nome-do-arquivo>.bak`.
Somente então substitui atomicamente a base. Não há alternativa de substituição
não atômica: se o sistema de arquivos não a suportar, a operação falha.

O backup é a última versão anterior, não uma coleção de versões. A primeira
gravação não tem backup. Se a troca final falhar depois do backup, base e backup
podem conter a mesma versão anterior válida. Falha no backup impede a troca da
base; temporários são removidos ao encerrar a operação. A restauração é manual,
após corrigir o bloqueio e validar o arquivo; uma base inválida nunca é substituída
automaticamente pelo backup.

As gravações dos repositórios são serializadas na mesma JVM e cada uma relê a
base. **Usar um processo escritor por vez**: não há bloqueio entre JVMs ou contra
edição externa no Excel. `proximoId()` informa um candidato, sem reservá-lo;
cadastros simultâneos precisam de coordenação na futura gestão de usuários.
Uma leitura concorrente pode observar a versão válida anterior à troca atômica.
Não há garantia de recuperação de queda de energia nem migração de esquema.

Os campos de hash são tratados como dados já preparados pelo futuro serviço de
cadastro. A P0-03 não gera ou verifica hashes, não reconhece algoritmos e não
oferece criptografia do arquivo. Geração de hash com salt e parâmetros fica na
P0-04; acesso ao arquivo e backup deve ser restrito pela instalação.

## Abas comerciais — implementadas parcialmente na P1

**Atualização:** 22/11/2026. `RepositorioVendasExcel` usa o mesmo arquivo
informado ao `RepositorioUsuariosExcel`, normalmente
`dados/BASE_GERAL.xlsx`. Cada aba usa cabeçalho estrito; gravações preservam as
demais abas e reutilizam o backup e a substituição atômica de
`PlanilhasIO.salvarComBackup`. IDs são positivos e sequenciais por entidade,
calculados pelo maior ID persistido. O esquema não tem migração automática.

| Aba | Colunas (ordem obrigatória) | Regras principais |
|---|---|---|
| `CLIENTES` | `ID` numérico, `IDENTIFICACAO` texto, `NOME` texto, `ATIVO` booleano | `ATIVO` aceita valor lógico ou fórmula com resultado lógico booleano; texto não é convertido. Identificação única sem distinguir caixa; cliente é obrigatório e deve estar ativo ao iniciar uma venda. |
| `PRODUTOS` | `ID` numérico, `CODIGO` texto, `NOME` texto, `CATEGORIA` texto, `PRECO` decimal em texto, `UNIDADE` texto ou vazia, `PERMITE_FRACAO` booleano, `ATIVO` booleano | Campos booleanos aceitam valor lógico ou fórmula com resultado lógico booleano; texto não é convertido. Código único sem distinguir caixa; preço positivo com até duas casas; somente administrador cadastra; sem unidade, quantidade é 1. |
| `CONTRATOS` | `ID` numérico, `NUMERO` texto, `EMPRESA_ID` texto, `CLIENTE_ID` numérico, `ATIVO` booleano | `ATIVO` aceita valor lógico ou fórmula com resultado lógico booleano; texto não é convertido. Cadastro manual usa empresa e número, sem distinguir caixa. Na importação, números com mais de um vínculo geram pendência. o contrato usado pela venda deve estar ativo e pertencer ao mesmo cliente. |
| `VENDAS` | `ID`, `CLIENTE_ID`, `VENDEDOR_ID` numéricos; `CONTRATO_ID` numérico ou vazio; `CRIADA_EM`, `CONFIRMADA_EM` texto ISO; `ESTADO` texto; `TOTAL` decimal em texto | Venda registra seu responsável e cliente; contrato é opcional; estados atuais: `RASCUNHO` e `CONFIRMADA`. |
| `ITENS_VENDA` | `ID`, `VENDA_ID`, `PRODUTO_ID` numéricos; `QUANTIDADE` decimal em texto; `CODIGO_PRODUTO`, `NOME_PRODUTO`, `CATEGORIA`, `UNIDADE`, `PRECO_UNITARIO`, `SUBTOTAL` textos | No rascunho, os campos de fotografia ficam vazios. Na confirmação, são capturadas as condições comerciais vigentes do produto. |

O vendedor consulta apenas as próprias vendas; o administrador consulta todas.
A confirmação exige ao menos um item e valida produto/cliente ativos, contrato
compatível e quantidade conforme unidade/fração. Preços são registrados com
duas casas; cada subtotal é arredondado a duas casas com `HALF_UP`, e o total é
a soma dos subtotais. Repetir a confirmação ou sobrescrever uma venda confirmada
é recusado.

Para estado histórico, somente uma exportação oficial contendo `ITEM_ID` da base
e `STATUS` explícito pode fornecer a carga inicial. A confirmação de carga é
feita por Apoio/Administrador; valores ausentes, IDs inválidos ou sem vínculo
não alteram estados. `DataInstalacao`, indicadores e outros campos não são
convertidos em estados internos. Depois da carga inicial, mudanças passam pela
revisão e pelas transições normais. Vendas avulsas permanecem no ciclo da venda
(rascunho/confirmação), mas não participam do ciclo por item, histórico,
cancelamento/reativação ou elegibilidade operacional.

Essas abas não implementam categorias/unidades como entidades, inativação pela
interface, histórico completo de eventos, comissão, cancelamento, conclusão ou
permissões de Apoio por atribuição. As datas são armazenadas em horário local
ISO, sem fuso explícito. Usar um único processo escritor por vez; não há
coordenação entre processos ou edição simultânea externa.

As abas antigas de contratos e itens continuam legíveis. A primeira gravação adiciona `EMPRESA_ID` aos contratos e `STATUS` e `COMISSAO` aos itens quando necessário. A revisão de comissão e os eventos operacionais permanecem nas abas próprias.

## Abas adicionadas na auditoria

| Aba | Estrutura |
|---|---|
| `HISTORICO_ITENS` | contrato_id, item_id, origem_id, grupo UUID opcional, anterior, novo, data_hora ISO, responsavel_id, perfil, motivo. A ordem das linhas reconstitui o estado, inicializado como CADASTRADA na confirmação da venda vinculada a contrato. |
| `REVISOES_CONTRATOS` | ID, contrato, autor, perfil e data do pedido, campo, valor anterior e proposto, revisor, perfil, data, resultado e motivo. Para pedido de reativação, o anterior guarda o UUID do grupo e o proposto guarda o ID do item. A decisão e a alteração correspondente compartilham a gravação. |
| `MUDANCAS_TECNOLOGIA` | ID da operação, vendedor, estado, data_hora ISO, responsável, perfil e motivo em eventos de cadastro e cancelamento. A contagem de vendas não usa esta aba. |

| `CADASTROS_IMPORTADOS` | contrato_id, número, cliente_id, ativo, arquivo, layout, responsável, perfil e data/hora ISO. Uma linha por contrato, na mesma gravação que cria o contrato. |

| `VINCULOS_ITENS_EXTERNOS` | origem, empresa, contrato, identificador externo textual, item interno confirmado, responsável, perfil, data/hora, arquivo e motivo. Chave por origem, empresa, contrato e identificador; vínculo um a um no mesmo escopo. Decisões repetidas não geram novas linhas. |
| `ORIGENS_CONTRATOS` | contrato_id e empresa RDT/VNA reconhecida em conciliação, sem substituir evidência existente. |
| `APURACOES_FECHADAS` | UUID, início/fim, data de fechamento, responsável e perfil, tipo, operação (venda ou Mudança de Tecnologia), item opcional, vendedor, descrição com competência e fonte do valor, e valores calculado, elegível e apurado. Uma linha por item ou operação da fotografia. UUIDs fechados são somente leitura. Um item de venda ou uma Mudança de Tecnologia aparece em no máximo uma apuração. |
| `TABELA_COMISSOES` | id, grupo (`VIRTUA`, `CHIP`, `TV_COMBO`, `FONE`, `ADICIONAL`, `MUDANCA_TECNOLOGIA`), chave normalizada, modalidade, base (`FIXO` ou `POR_UNIDADE`), valor, início e fim opcional em ISO. Não pode haver vigências sobrepostas para o mesmo grupo e a mesma chave. Sem a aba, vale a tabela padrão, gravada por completo na primeira alteração. |
| `PAGAMENTOS_COMISSOES` | `id`, `tipo`, `operacao_id`, `item_id`, `vendedor_id`, `valor`, `data_hora`, `responsavel_id`, `perfil`, `motivo`, `estorna_id`. Registros anexados com UUID e valor integral positivo; estorno referencia o pagamento original e conserva exatamente seu valor. Sem exclusão, alteração ou estorno duplicado. Usa backup e troca atômica existentes. |

`COMISSAO_ITEM` em `REVISOES_CONTRATOS` usa o valor anterior aprovado e seu ID de decisão como referência. A proposta registra item, valor importado, mensalidade opcional e arquivo. A aprovação corrente é obtida da cadeia de decisões, preservando recusas e aprovações anteriores. Valor apurado pertence à fotografia. Pagamento possui registro próprio em `PAGAMENTOS_COMISSOES`.

Bases antigas podem omitir essas abas. Cada aba é criada na primeira operação que grava nela. Em `HISTORICO_ITENS`, `anterior` vazio marca exclusivamente a primeira carga histórica do item. Em `REVISOES_CONTRATOS`, `ESTADO_ITEM` guarda estado anterior e quantidade de eventos para detectar pedido desatualizado, e ID do item, estado e arquivo de origem no valor proposto. Pedidos antigos com apenas ID e estado continuam legíveis.

## Demais abas — planejamento legado

As abas abaixo continuam conceituais e não foram criadas por esta entrega.
Prevalece a especificação comercial vigente sobre o esquema legado.

| Aba sugerida | Finalidade |
|---|---|
| `SOLICITACOES` | Propostas de alteração e estado da solicitação |
| `DECISOES` | Aprovação ou recusa de campos |
| `HISTORICO` | Autor, data, campo, valor antigo, novo e motivo |
| `CANCELAMENTOS` | Grupos de cancelamento e referência aos itens afetados |
| `IMPORTACOES` | Lotes, arquivos de origem e registro de processamento |
| `TABELA_COMISSOES` | Políticas e valores por produto, plano e vigência |

## Cuidados
- Um contrato pode ter vários itens; não duplicar o contrato na aba `CONTRATOS` para representar vários produtos.
- Os valores originais importados devem ser preservados para auditoria e comparação.
- Um único arquivo Excel não oferece transações multiusuário como um banco: planejar cópia de segurança, bloqueio de edição concorrente e gravações seguras.
- Não versionar `BASE_GERAL.xlsx` com dados comerciais ou pessoais no GitHub.
- O banco SQLite poderá ser considerado numa versão futura, mantendo as regras de domínio independentes da camada de persistência.
