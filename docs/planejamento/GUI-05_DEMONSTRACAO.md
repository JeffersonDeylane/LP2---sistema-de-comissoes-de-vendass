# GUI-05 — Demonstração da interface

A demonstração usa as telas existentes e uma cópia da base fictícia, sem alterar
`dados/BASE_GERAL.xlsx` nem a base de exemplo. É necessário ter JDK 21 ou superior
configurado.

No VS Code, abra a pasta do projeto e acesse **Terminal > Novo Terminal**.
Selecione **PowerShell** como terminal e confira se ele está na raiz do projeto,
a pasta que contém `pom.xml`, `src`, `dados` e `FERRAMENTAS`.
Também é possível usar o PowerShell fora do VS Code. Se precisar mudar de pasta,
substitua o caminho abaixo pelo local onde você salvou o projeto:

```powershell
cd 'C:\caminho\para\LP2---sistema-de-vendas'
```

Execute o bloco abaixo nesse terminal. Mantenha-o aberto durante a demonstração,
pois a etapa de reabertura reutiliza a variável `$baseDemonstracao`:

```powershell
$pastaDemonstracao = Join-Path 'target' ('gui-05-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $pastaDemonstracao | Out-Null
$baseDemonstracao = Join-Path $pastaDemonstracao 'BASE_GERAL.xlsx'
Copy-Item -LiteralPath 'dados/exemplos/BASE_GERAL_EXEMPLO.xlsx' -Destination $baseDemonstracao
& '.\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd' compile exec:java '-Dexec.mainClass=TelaLogin' "-Dexec.args=$baseDemonstracao"
```

As três contas da cópia usam a senha fictícia `Exemplo123!`.

| Passo | Resultado esperado |
|---|---|
| Entrar com `exemplo.vendedor` | Perfil Vendedor, com Minhas vendas e sem Usuários. Minha conta mostra a matrícula `EX-002`. |
| Sair da conta e entrar com `exemplo.apoio` | Login limpo, perfil Apoio, com Revisão e sem Usuários. |
| Sair da conta e entrar com `exemplo.admin` | Perfil Administrador e acesso à página Usuários. |
| Em Usuários, clicar em Novo e cadastrar nome `Vendedor novo`, login `vendedor.novo`, perfil VENDEDOR, matrícula `GUI-005` e senha fictícia `Nova123!` | Mensagem “Usuário cadastrado.” e nova conta na tabela. |
| Fechar a janela pelo X e executar novamente o comando abaixo | Novo login usando a mesma cópia da base. |
| Entrar com `exemplo.admin` e abrir Usuários | Conta `vendedor.novo` recuperada com nome, perfil, situação e matrícula. |
| Sair e entrar com `vendedor.novo` e `Nova123!` | Login aceito como Vendedor, com matrícula `GUI-005` e sem acesso a Usuários. |

Para reabrir, feche a janela do sistema pelo X e execute somente o comando abaixo
no mesmo terminal PowerShell, ainda na raiz do projeto. Não repita o bloco de
preparação, pois ele cria outra cópia da base:

```powershell
& '.\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd' compile exec:java '-Dexec.mainClass=TelaLogin' "-Dexec.args=$baseDemonstracao"
```

## Verificação automatizada

[FluxoInterfaceTest](../../src/test/java/FluxoInterfaceTest.java) copia a mesma
base para um diretório temporário e executa três cenários pelas telas Swing:

- Login dos três perfis, gestão disponível somente ao administrador e logout limpo.
- Cadastro dos três perfis, fechamento das janelas e reabertura por `TelaLogin.main`,
  com novos serviços e repositórios, recuperando os dados e autenticando as novas contas.
- Edição, desativação e reativação, conferindo os dados e o bloqueio de login após reabrir.

Para acompanhar a execução, use também o PowerShell na raiz do projeto.
O comando abaixo faz pausas de 800 milissegundos antes das ações e depois dos
resultados, permitindo ver os formulários preenchidos e as mensagens:

```powershell
& '.\FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd' '-Dtest=FluxoInterfaceTest' '-DpausaDemonstracao=800' test
```

Para mudar a velocidade, ajuste `800` para outro valor em milissegundos. Sem
`-DpausaDemonstracao`, os testes rodam sem pausas extras, inclusive na suíte completa.
As pausas ocorrem na execução dos testes, mantendo a interface responsiva.

Os testes precisam de ambiente gráfico; em modo headless, são ignorados.
Eles recriam as telas e os serviços na mesma JVM. A reabertura em outro processo
fica descrita no roteiro manual acima.

Em 29/11/2026, os três testes passaram, sem falhas, erros ou ignorados, com alvo
Java 21. A suíte completa apresentou 139 testes antes e 142 depois, com a mesma
falha em `AutorizacaoProcessamentoTest.contasAtivasDosTresPerfisPodemProcessar`
(linha 27) nas duas execuções. Os testes das telas passaram nas duas execuções.
