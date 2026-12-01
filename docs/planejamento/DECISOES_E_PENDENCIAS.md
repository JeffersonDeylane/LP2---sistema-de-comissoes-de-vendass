# Decisões técnicas

## Persistência em Excel

A aplicação usa uma base central, `dados/BASE_GERAL.xlsx`, com abas de usuários
e dados comerciais. Os repositórios preservam os IDs e as outras abas ao atualizar
um registro. O [esquema de dados](ESTRUTURA_DADOS.md) define cabeçalhos, tipos e vínculos.

`PlanilhasIO.salvarComBackup` prepara e reabre um temporário, guarda os bytes
anteriores em `<nome>.bak` e substitui a base por movimento atômico. A falha do
backup impede a alteração da base. Se a troca final falhar, a versão anterior
permanece disponível; base e backup podem conter a mesma versão válida.
Não há substituição não atômica nem recuperação automática de uma base inválida.

A leitura de usuários é estrita: não reutiliza a conversão genérica das planilhas
de importação para reconstruir identidades. Cabeçalhos, tipos, perfis e duplicidades
são validados antes de carregar ou gravar.

`RepositorioUsuariosExcel.listar()` reconstrói os três perfis com seus IDs.
`salvar(Usuario)` insere ou atualiza pelo ID e não apaga as demais contas.
`proximoId()` considera também contas inativas, mas não reserva o ID.

As escritas dos repositórios são serializadas dentro da JVM. Deve haver um único
processo escritor por base; a aplicação não coordena outra JVM nem edição externa
no Excel. Restauração de backup e alterações de esquema exigem verificação manual.

## Usuários e autorização

`Senhas` usa PBKDF2WithHmacSHA256, com 600.000 iterações, salt aleatório de
16 bytes e hash de 256 bits. A aba `USUARIOS` armazena o hash com o salt, sem
senha em texto puro. Cadastro e autenticação passam por `ServicoAutenticacao`.

`Usuario` concentra identidade e situação da conta. `Vendedor` acrescenta
matrícula; `Apoio` e `Administrador` possuem capacidades específicas de revisão
e administração. A capacidade do perfil não substitui a autorização no serviço.

`ServicoAutorizacao` relê o cadastro para conferir ID, login, perfil e situação
antes das operações protegidas.

| Operação | Vendedor | Apoio | Administrador |
|---|---|---|---|
| Consultar vendas | Próprias | Toda a equipe | Toda a equipe |
| Registrar e confirmar vendas | Próprias | Sem permissão | Permitido |
| Cadastrar produtos e gerenciar usuários | Sem permissão | Sem permissão | Permitido |
| Tratar planilhas da equipe | Sem permissão | Permitido | Permitido |

O último administrador ativo não pode ser desativado. A autodesativação com
outro administrador ativo encerra a sessão. Sugestões e pedidos do vendedor
respeitam seu escopo. A revisão exige Apoio ou Administrador e bloqueia a decisão
do próprio pedido pelo ID do solicitante.

## Identificação de contratos

O número normalizado é a chave global, independentemente da empresa. A empresa
e o cliente são conferidos antes de criar vínculos. Contratos antigos homônimos
continuam legíveis por ID, mas números ambíguos não recebem novos vínculos.
Itens independentes conservam seus próprios IDs e quantidades.

O mapeamento de identificadores externos de itens e as políticas comerciais
ainda abertas estão em [Decisões comerciais pendentes](../DECISOES_COMERCIAIS_PENDENTES.md).

Os resultados de validação estão na [auditoria](../AUDITORIA_FINAL.md).
