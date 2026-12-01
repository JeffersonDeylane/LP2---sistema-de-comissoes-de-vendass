param([string]$PastaJdk)
. "$PSScriptRoot\apoio.ps1"

$jdk = Obter-Jdk $PastaJdk
$env:JAVA_HOME = $jdk
$env:MAVEN_OPTS = "$env:MAVEN_OPTS -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8"
$pasta = Join-Path $pastaLocalApresentacao ('execucoes\ensaio-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
New-Item -ItemType Directory -Path $pasta -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $raizApresentacao 'pom.xml') -Destination $pasta
Copy-Item -LiteralPath (Join-Path $raizApresentacao 'src') -Destination $pasta -Recurse
New-Item -ItemType Directory -Path (Join-Path $pasta 'dados') | Out-Null
Copy-Item -LiteralPath (Join-Path $raizApresentacao 'dados\exemplos') -Destination (Join-Path $pasta 'dados') -Recurse
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'PrepararApresentacao.java') -Destination (Join-Path $pasta 'src\main\java')
Push-Location $pasta
try {
    & $mavenApresentacao -B compile exec:java '-Dexec.mainClass=PrepararApresentacao' "-Dapresentacao.pasta=$pasta"
    if ($LASTEXITCODE -ne 0) { throw 'Não foi possível preparar a demonstração.' }
} finally {
    Pop-Location
}
$commit = git -C $raizApresentacao rev-parse --short HEAD
@{ Pasta = $pasta; Jdk = $jdk; Commit = $commit } | ConvertTo-Json |
    Set-Content -LiteralPath (Join-Path $pastaLocalApresentacao 'ambiente.json') -Encoding UTF8
Write-Host "Base nova preparada em: $pasta"
Write-Host 'Contas: demo.admin, demo.apoio, demo.vendedor e demo.outro. Senha fictícia: Demo123!'
