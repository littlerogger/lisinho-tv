$adb="C:\Users\Rogger\tools-android\platform-tools\adb.exe"
# Reativa tudo que foi desativado no debloat do Fire TV
Get-Content "$PSScriptRoot\desativados.txt" | % { & $adb -s 192.168.1.12:5555 shell pm enable $_ }
