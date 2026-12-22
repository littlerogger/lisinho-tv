param(
    [string]$Ip  = $env:FIRETV_IP,                     # IP do Fire TV, ex.: 192.168.0.50
    [string]$Apk = "",                                 # vazio = usa o APK compilado ou baixa a ultima versao
    [string]$Adb = $(if ($env:ADB) { $env:ADB } else { "adb" }),
    [switch]$Limpar                                    # tambem desativa os apps da Amazon e o descanso de tela nativo (debloat)
)
# Instala o Lisinho Fire no Fire TV e ja deixa como tela inicial, num comando so:
#   .\firetv\instalar.ps1 -Ip 192.168.0.50
#   .\firetv\instalar.ps1 -Ip 192.168.0.50 -Limpar
# Antes, na TV: Configuracoes > Minha Fire TV > Opcoes do desenvolvedor > Depuracao ADB (ligada).
$ErrorActionPreference = "Continue"   # erros do adb sao tratados abaixo (o PS 5.1 trata stderr como erro)
$cfg = Join-Path $PSScriptRoot "..\config.local.ps1"
if (-not $Ip -and (Test-Path $cfg)) { . $cfg; $Ip = $env:FIRETV_IP; if ($env:ADB) { $Adb = $env:ADB } }
if (-not $Ip) { throw "Informe o IP do Fire TV: .\instalar.ps1 -Ip 192.168.0.50  (veja em Configuracoes > Minha Fire TV > Sobre > Rede)" }

if (-not (Get-Command $Adb -ErrorAction SilentlyContinue)) {
    throw "ADB nao encontrado. Baixe o Platform Tools em https://developer.android.com/tools/releases/platform-tools e rode de novo com -Adb C:\caminho\platform-tools\adb.exe"
}

$dev   = "${Ip}:5555"
$guard = "com.lisinho.fire/com.lisinho.fire.HomeGuard"
function Step($t) { Write-Host "`n> $t" -ForegroundColor Cyan }

# 1. Conecta
Step "Conectando em $dev"
& $Adb connect $dev | Out-Null
$state = (& $Adb -s $dev get-state 2>$null)
if ($state -ne "device") {
    throw "O Fire TV nao autorizou a conexao. Aceite o pedido de 'Depuracao USB/ADB' que aparece na TV (marque 'Sempre permitir') e rode de novo."
}

# 2. APK: o informado, o compilado aqui ou a ultima versao do GitHub
if (-not $Apk) {
    $local = Join-Path $PSScriptRoot "launcher\LisinhoFire.apk"
    if (Test-Path $local) { $Apk = $local }
    else {
        $Apk = Join-Path $env:TEMP "LisinhoFire.apk"
        Step "Baixando a ultima versao do GitHub"
        [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
        Invoke-WebRequest "https://github.com/littlerogger/lisinho-tv/releases/latest/download/LisinhoFire.apk" -OutFile $Apk -UseBasicParsing -ErrorAction Stop
    }
}
if (-not (Test-Path $Apk)) { throw "APK nao encontrado: $Apk" }

# 3. Instala (ou atualiza por cima)
Step "Instalando $(Split-Path $Apk -Leaf)"
$r = (& $Adb -s $dev install -r "$Apk" 2>&1) -join " "
if ($r -notmatch "Success") { throw "A instalacao falhou: $r" }

# 4. Liga o servico de acessibilidade que troca a tela da Amazon pelo Lisinho
Step "Ativando como tela inicial"
$atual = ((& $Adb -s $dev shell settings get secure enabled_accessibility_services) -join "").Trim()
if (-not $atual -or $atual -eq "null") { $novo = $guard }
elseif ($atual.Split(":") -contains $guard) { $novo = $atual }
else { $novo = "${atual}:$guard" }
& $Adb -s $dev shell settings put secure enabled_accessibility_services $novo
& $Adb -s $dev shell settings put secure accessibility_enabled 1
$conf = ((& $Adb -s $dev shell settings get secure enabled_accessibility_services) -join "")
if ($conf -notlike "*$guard*") {
    Write-Warning "Nao consegui ligar sozinho. Na TV: Configuracoes > Acessibilidade > 'Lisinho Fire - tela inicial' > Ligar."
}

# 5. Limpeza opcional
if ($Limpar) {
    Step "Desativando apps da Amazon (debloat)"
    & (Join-Path $PSScriptRoot "debloat\aplicar.ps1") -Ip $Ip -Adb $Adb
}

# 6. Abre
& $Adb -s $dev shell am start -n com.lisinho.fire/.MainActivity | Out-Null
Write-Host "`nPronto! Aperte o botao Home do controle: o Lisinho Fire abre no lugar da tela da Amazon." -ForegroundColor Green
Write-Host "Para ver a tela original da Amazon, use o botao 'Tela da Amazon' em Opcoes, no fim da lista."
