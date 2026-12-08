# Copie este arquivo para config.local.ps1 e ajuste os caminhos.
# O config.local.ps1 fica fora do Git (.gitignore).
$env:ANDROID_HOME = "C:\caminho\para\android-sdk"    # com build-tools 36.1.0 e platforms\android-36
$env:JAVA_HOME    = "C:\caminho\para\jdk-21"
$env:ADB          = "adb"                             # ou o caminho completo do adb.exe
$env:FIRETV_IP    = "192.168.0.50"                    # IP do Fire TV na sua rede
