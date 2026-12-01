$ErrorActionPreference = 'Stop'
$raizApresentacao = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$pastaLocalApresentacao = Join-Path $raizApresentacao 'apresentacao-local'
$mavenApresentacao = Join-Path $raizApresentacao 'FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd'

function Obter-Jdk([string]$PastaJdk) {
    $candidatos = @()
    if ($PastaJdk) {
        $candidatos += $PastaJdk
    } else {
        if ($env:JAVA_HOME) { $candidatos += $env:JAVA_HOME }
        $compilador = Get-Command javac -ErrorAction SilentlyContinue
        if ($compilador) { $candidatos += Split-Path -Parent (Split-Path -Parent $compilador.Source) }
        $pastaJdks = Join-Path $env:USERPROFILE '.jdks'
        if (Test-Path -LiteralPath $pastaJdks) {
            $candidatos += Get-ChildItem -LiteralPath $pastaJdks -Directory | Select-Object -ExpandProperty FullName
        }
    }
    foreach ($candidato in $candidatos) {
        $javac = Join-Path $candidato 'bin\javac.exe'
        if (-not (Test-Path -LiteralPath $javac)) { continue }
        $versao = (& $javac -version 2>&1 | Out-String)
        if ($versao -match 'javac (\d+)' -and [int]$Matches[1] -ge 21) {
            return (Resolve-Path -LiteralPath $candidato).Path
        }
    }
    throw 'JDK 21 ou superior não localizado. Informe -PastaJdk com o caminho do JDK instalado.'
}

function Ler-Ambiente {
    $arquivo = Join-Path $pastaLocalApresentacao 'ambiente.json'
    if (-not (Test-Path -LiteralPath $arquivo)) { throw 'Execute preparar.ps1 primeiro.' }
    $ambiente = Get-Content -LiteralPath $arquivo -Encoding UTF8 -Raw | ConvertFrom-Json
    $prefixo = (Join-Path $pastaLocalApresentacao 'execucoes') + '\'
    if (-not $ambiente.Pasta.StartsWith($prefixo, [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Pasta de execução fora do material de apresentação.'
    }
    if (-not (Test-Path -LiteralPath (Join-Path $ambiente.Pasta 'pom.xml'))) {
        throw 'Cópia de execução ausente. Execute preparar.ps1 novamente.'
    }
    $env:JAVA_HOME = Obter-Jdk $ambiente.Jdk
    $env:MAVEN_OPTS = "$env:MAVEN_OPTS -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8"
    return $ambiente
}
