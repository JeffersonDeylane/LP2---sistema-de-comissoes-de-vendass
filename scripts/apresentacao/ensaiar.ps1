param([string]$PastaJdk, [switch]$Testes)
& "$PSScriptRoot\preparar.ps1" -PastaJdk $PastaJdk
. "$PSScriptRoot\apoio.ps1"
$ambiente = Ler-Ambiente
New-Item -ItemType Directory -Path (Join-Path $ambiente.Pasta 'registros') -Force | Out-Null

function Executar-Etapa([string]$Nome, [string[]]$Entradas, [int]$ErrosEsperados) {
    $preferencia = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $saida = @($Entradas | & $mavenApresentacao -B exec:java '-Dexec.mainClass=Main' '-Dexec.args=terminal/base.xlsx terminal/vendas.xlsx' 2>&1 | ForEach-Object { "$_" })
        $codigo = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $preferencia
    }
    $saida | Set-Content -LiteralPath (Join-Path $ambiente.Pasta "registros\$Nome.txt") -Encoding UTF8
    $quantidadeErros = [regex]::Matches(($saida -join "`n"), 'Erro:').Count
    if ($codigo -ne 0 -or $quantidadeErros -ne $ErrosEsperados) {
        throw "Resultado inesperado em $Nome. Consulte registros\$Nome.txt."
    }
    Write-Host "Etapa conferida: $Nome"
}

Push-Location $ambiente.Pasta
try {
    Executar-Etapa 'fluxo' @(
        '1', 'demo.vendedor', 'Demo123!', '12',
        '6', 'CLI-DEMO', 'Cliente demonstracao', '8', '1', 'RDT', '000001',
        '9', 'RDT', 's', '1', '000001', 'RDT', '1', '1', '2', '1', '0', '10', '1', '11',
        '17', '18', '21', '1', 'ATIVO', 'false', '20', 'entradas/comissao.csv', '22',
        '5', '1', 'demo.apoio', 'Demo123!',
        '16', '1', '1', 'INSTALADA', 'Salto invalido',
        '16', '1', '1', 'AGENDADA', 'Agendamento', '16', '1', '1', 'INSTALADA', 'Instalacao', '15', '1',
        '23', '1', 'n', 'Contrato mantido', '23', '2', 's', 'Comissao conferida',
        '16', '1', '2', 'CANCELADA', 'Cancelamento TV', '15', '1',
        '5', '1', 'demo.vendedor', 'Demo123!', '21', '1', 'REATIVACAO_ITEM', '2',
        '5', '1', 'demo.apoio', 'Demo123!', '23', '3', 's', 'Reativacao conferida', '15', '1',
        '19', '1', 'Mudanca cancelada', '18',
        '20', 'entradas/contrato-novo.csv', 'n', '20', 'entradas/contrato-novo.csv', 'n', '3', '0'
    ) 2
    Executar-Etapa 'reabertura' @('1', 'demo.admin', 'Demo123!', '12', '11', '15', '1', '22', '18', '0') 0
    & $mavenApresentacao -B exec:java '-Dexec.mainClass=PrepararApresentacao' "-Dapresentacao.pasta=$($ambiente.Pasta)" '-Dapresentacao.verificar=true'
    if ($LASTEXITCODE -ne 0) { throw 'A conferência dos dados persistidos falhou.' }
    if ($Testes) {
        & $mavenApresentacao -B '-Dtest=RepositorioVendasExcelTest,ReaberturaSistemaTest,RegrasComerciaisTest,FluxoInterfaceTest' '-Dmaven.test.failure.ignore=false' test
        if ($LASTEXITCODE -ne 0) { throw 'Falha nos testes direcionados.' }
    }
    Write-Host "Ensaio técnico concluído. Registros em $($ambiente.Pasta)\registros"
} finally {
    Pop-Location
}
