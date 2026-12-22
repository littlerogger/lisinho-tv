param(
    [string]$Ip  = $env:FIRETV_IP,                     # ex.: 192.168.0.50
    [string]$Adb = $(if ($env:ADB) { $env:ADB } else { "adb" })
)
# Reativa tudo que foi desativado no debloat do Fire TV (lista em desativados.txt)
# e religa o descanso de tela nativo
$cfg = Join-Path $PSScriptRoot "..\..\config.local.ps1"
if (-not $Ip -and (Test-Path $cfg)) { . $cfg; $Ip = $env:FIRETV_IP; if ($env:ADB) { $Adb = $env:ADB } }
if (-not $Ip) { throw "Informe o IP do Fire TV: .\restaurar.ps1 -Ip 192.168.0.50" }
$dev = "${Ip}:5555"
& $Adb connect $dev | Out-Null
Get-Content "$PSScriptRoot\desativados.txt" | ForEach-Object { $_.Trim() } | Where-Object { $_ } |
    ForEach-Object { & $Adb -s $dev shell pm enable $_ }
& $Adb -s $dev shell settings put secure screensaver_enabled 1
