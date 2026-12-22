param(
    [string]$Ip  = $env:FIRETV_IP,                     # ex.: 192.168.0.50
    [string]$Adb = $(if ($env:ADB) { $env:ADB } else { "adb" })
)
# Desativa no Fire TV os apps da Amazon listados em debloat-lista.txt
# (propaganda, rastreamento, tutoriais) e desliga o descanso de tela nativo, que entrava por
# cima do modo ambiente do Lisinho. Nada e apagado: para voltar, rode restaurar.ps1.
$ErrorActionPreference = "Continue"   # erros do adb sao tratados abaixo (o PS 5.1 trata stderr como erro)
$cfg = Join-Path $PSScriptRoot "..\..\config.local.ps1"
if (-not $Ip -and (Test-Path $cfg)) { . $cfg; $Ip = $env:FIRETV_IP; if ($env:ADB) { $Adb = $env:ADB } }
if (-not $Ip) { throw "Informe o IP do Fire TV: .\aplicar.ps1 -Ip 192.168.0.50" }
$dev = "${Ip}:5555"

& $Adb connect $dev | Out-Null
if ((& $Adb -s $dev get-state 2>$null) -ne "device") {
    throw "O Fire TV ($dev) nao respondeu. Ligue a Depuracao ADB e aceite o pedido que aparece na TV."
}

$lista = Get-Content "$PSScriptRoot\debloat-lista.txt" |
    ForEach-Object { $_.Trim() } | Where-Object { $_ -and -not $_.StartsWith("#") }
$saida = "$PSScriptRoot\desativados.txt"
$feitos = @()
if (Test-Path $saida) { $feitos = @(Get-Content $saida | ForEach-Object { $_.Trim() } | Where-Object { $_ }) }

$ok = 0
foreach ($p in $lista) {
    $r = (& $Adb -s $dev shell pm disable-user --user 0 $p 2>&1) -join " "
    if ($r -match "disabled") {
        Write-Host "  desativado  $p"
        if ($feitos -notcontains $p) { $feitos += $p }
        $ok++
    } else {
        Write-Host "  ignorado    $p  (nao existe neste aparelho)" -ForegroundColor DarkGray
    }
}
$feitos | Set-Content -Encoding ASCII $saida

# Descanso de tela nativo: com ele desligado, a TV parada apaga em vez de mostrar as fotos da Amazon
& $Adb -s $dev shell settings put secure screensaver_enabled 0
if (((& $Adb -s $dev shell settings get secure screensaver_enabled) -join "").Trim() -eq "0") {
    Write-Host "  desligado   descanso de tela do Fire TV"
} else {
    Write-Warning "Nao consegui desligar o descanso de tela do Fire TV."
}
Write-Host "Pronto: $ok apps desativados. Para desfazer: .\restaurar.ps1 -Ip $Ip" -ForegroundColor Green
