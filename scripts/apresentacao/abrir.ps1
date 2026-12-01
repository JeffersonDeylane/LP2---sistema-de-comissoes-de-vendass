param([ValidateSet('terminal', 'gui')][string]$Modo = 'terminal')
. "$PSScriptRoot\apoio.ps1"
$ambiente = Ler-Ambiente
Push-Location $ambiente.Pasta
try {
    if ($Modo -eq 'gui') {
        & $mavenApresentacao -q -B exec:java '-Dexec.mainClass=TelaLogin' '-Dexec.args=gui/base.xlsx'
    } else {
        & $mavenApresentacao -q -B exec:java '-Dexec.mainClass=Main' '-Dexec.args=terminal/base.xlsx terminal/vendas.xlsx'
    }
    if ($LASTEXITCODE -ne 0) { throw 'A aplicação encerrou com erro.' }
} finally {
    Pop-Location
}
