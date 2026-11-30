$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
$raizSistema = Split-Path -Parent $PSScriptRoot
$registro = Join-Path $raizSistema 'target\interface-inicializacao.log'

try {
    $candidatos = @($env:JAVA_HOME)
    $compilador = Get-Command javac -ErrorAction SilentlyContinue
    if ($compilador) { $candidatos += Split-Path -Parent (Split-Path -Parent $compilador.Source) }
    foreach ($pasta in @((Join-Path $env:USERPROFILE '.jdks'), (Join-Path $env:ProgramFiles 'Java'),
            (Join-Path $env:ProgramFiles 'Eclipse Adoptium'), (Join-Path $env:ProgramFiles 'Zulu'))) {
        if (Test-Path -LiteralPath $pasta) {
            $candidatos += Get-ChildItem -LiteralPath $pasta -Directory | Select-Object -ExpandProperty FullName
        }
    }
    $jdk = $null
    foreach ($candidato in $candidatos) {
        if (-not $candidato) { continue }
        $versao = Join-Path $candidato 'release'
        if ((Test-Path -LiteralPath $versao) -and (Test-Path -LiteralPath (Join-Path $candidato 'bin\javac.exe'))) {
            $conteudo = Get-Content -LiteralPath $versao -Raw
            if ($conteudo -match 'JAVA_VERSION="(\d+)' -and [int]$Matches[1] -ge 21) { $jdk = $candidato; break }
        }
    }
    if (-not $jdk) {
        $seletor = New-Object System.Windows.Forms.FolderBrowserDialog
        $seletor.Description = 'Selecione a pasta de um JDK 21 ou superior instalado.'
        if ($seletor.ShowDialog() -ne 'OK') { exit }
        $jdk = $seletor.SelectedPath
        $versao = Join-Path $jdk 'release'
        if (-not (Test-Path -LiteralPath $versao) -or -not (Test-Path -LiteralPath (Join-Path $jdk 'bin\javac.exe'))) {
            throw 'A pasta selecionada precisa conter um JDK 21 ou superior.'
        }
        $conteudo = Get-Content -LiteralPath $versao -Raw
        if ($conteudo -notmatch 'JAVA_VERSION="(\d+)' -or [int]$Matches[1] -lt 21) { throw 'Selecione um JDK 21 ou superior.' }
    }
    $env:JAVA_HOME = $jdk
    $env:MAVEN_OPTS = "$env:MAVEN_OPTS -Dfile.encoding=UTF-8"
    $pastaExecucao = Join-Path $raizSistema ('target\interface\execucao-' + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $pastaExecucao -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $raizSistema 'pom.xml'), (Join-Path $raizSistema 'src') -Destination $pastaExecucao -Recurse
    $maven = Join-Path $raizSistema 'FERRAMENTAS\apache-maven-3.10.0\bin\mvn.cmd'
    if (-not (Test-Path -LiteralPath $maven)) {
        $instalado = Get-Command mvn.cmd -ErrorAction SilentlyContinue
        if (-not $instalado) { throw 'Maven não localizado. Mantenha a pasta FERRAMENTAS do projeto ou instale o Maven.' }
        $maven = $instalado.Source
    }
    Push-Location $raizSistema
    try {
        & $maven -B -f (Join-Path $pastaExecucao 'pom.xml') compile exec:java '-Dexec.mainClass=TelaLogin' "-Dsistema.raiz=$raizSistema" "-Dsistema.base=$(Join-Path $raizSistema 'dados\BASE_GERAL.xlsx')" *> $registro
        if ($LASTEXITCODE -ne 0) { throw "Não foi possível iniciar o sistema. Confira o registro em $registro" }
    } finally { Pop-Location }
} catch {
    [System.Windows.Forms.MessageBox]::Show($_.Exception.Message, 'Sistema de vendas', 'OK', 'Error') | Out-Null
}
