# P3-06 - Preparação da apresentação

Preparado em 30/11/2026 a partir das sete páginas do enunciado original do professor
Jerffeson Gomes Dutra e do código atual do projeto. Os documentos desta pasta e
os scripts em `scripts/apresentacao/` são compartilhados pelo Git. As bases e os
resultados de execução ficam em `apresentacao-local/`, que continua ignorada.

## Por onde começar

1. Leia [ROTEIRO.md](ROTEIRO.md), com a sequência e as falas sugeridas.
2. Use [MATRIZ_PROFESSOR.md](MATRIZ_PROFESSOR.md) para localizar as evidências no código.
3. Revise [RISCOS.md](RISCOS.md) e [CHECKLIST_ENSAIO.md](CHECKLIST_ENSAIO.md).
4. Os scripts para reproduzir a demonstração estão em
   [scripts/apresentacao](../../scripts/apresentacao/).

O resumo dos resultados está na [auditoria](../AUDITORIA_FINAL.md#p3-06--preparação-da-apresentação).
O enunciado original e os registros completos da execução permanecem locais;
os requisitos usados no roteiro estão descritos em MATRIZ_PROFESSOR.md.

O professor não fixou duração nesse PDF. Os tempos do roteiro são uma sugestão
para ensaio e precisam ser ajustados ao tempo informado em aula.

## Onde executar

Abra a pasta do projeto no VS Code, vá a **Terminal > Novo Terminal** e selecione
**PowerShell**. A pasta atual deve conter `pom.xml`, `src`, `dados` e `FERRAMENTAS`.
Se precisar mudar de pasta, adapte somente o caminho:

```powershell
cd 'C:\caminho\para\LP2---sistema-de-vendas'
```

Digite somente os comandos dos blocos. O texto `PS C:\...>` é o prompt e não
deve ser copiado para o caminho.

## Preparar uma demonstração nova

```powershell
& .\scripts\apresentacao\preparar.ps1
```

O script procura JDK 21 ou superior em `JAVA_HOME`, no `javac` disponível e em
`.jdks` do usuário. Se precisar escolher uma instalação:

```powershell
& .\scripts\apresentacao\preparar.ps1 -PastaJdk 'C:\caminho\para\jdk-21'
```

Ele cria uma cópia em `apresentacao-local/execucoes/ensaio-...`, compila nela e gera
bases fictícias separadas para terminal e GUI. A base real, os fontes originais
e os artefatos rastreados em `target` não são usados como destino de escrita.
Na primeira execução em outro computador, o Maven pode precisar baixar dependências.

Cada preparação cria outra pasta. As demonstrações anteriores são preservadas.
`apresentacao-local/ambiente.json` aponta para a mais recente. Prepare novamente após mudar de versão
do projeto, pois a execução usa a cópia dos fontes feita naquele momento.

## Abrir e reabrir

```powershell
& .\scripts\apresentacao\abrir.ps1 gui
```

Feche a janela pelo X antes de executar outro comando no mesmo terminal.

```powershell
& .\scripts\apresentacao\abrir.ps1 terminal
```

Para demonstrar persistência, saia pela opção `0` e execute `abrir.ps1 terminal`
novamente. Reutilize essa base: não execute `preparar.ps1` entre as duas aberturas.
Use apenas um processo escritor por base. A GUI e o terminal usam bases separadas.

## Contas fictícias

Todas usam a senha `Demo123!` e armazenam apenas o hash na planilha.

| Login | Perfil | ID | Matrícula |
|---|---|---:|---|
| demo.admin | Administrador | 1 | - |
| demo.apoio | Apoio | 2 | - |
| demo.vendedor | Vendedor | 3 | DEMO-003 |
| demo.outro | Vendedor | 4 | DEMO-004 |

A base começa com três produtos e sem clientes, contratos ou vendas.
Os preços são fictícios: VIRTUA R$ 100,00, TV R$ 50,00 e Mesh R$ 20,00.
Eles não substituem a tabela comercial de comissões.

## Conferir o roteiro automaticamente

```powershell
& .\scripts\apresentacao\ensaiar.ps1 -Testes
```

Esse comando prepara outra base, executa o fluxo do terminal, encerra o processo,
reabre, confere os dados e executa os testes direcionados. Os registros ficam
na pasta `registros/` da execução. O ensaio automático termina com os dados já
alterados; execute `preparar.ps1` depois para começar a apresentação manual do zero.

Ele valida os passos técnicos. A divisão de falas, o domínio do conteúdo e o
ensaio com a equipe na máquina da apresentação continuam no checklist de ensaio.

Somente as execuções, configurações, fontes de consulta e ferramentas auxiliares
ficam em `apresentacao-local/`. As ferramentas Python usadas para ler o PDF não
são necessárias para executar os scripts de demonstração ou o projeto Java.
