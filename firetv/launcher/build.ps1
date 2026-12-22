# Compila o Lisinho Fire sem Gradle (aapt2 + javac + d8 + apksigner)
$ErrorActionPreference = "Stop"
$here  = $PSScriptRoot
$cfg = Join-Path $PSScriptRoot "..\..\config.local.ps1"
if (Test-Path $cfg) { . $cfg }          # caminhos locais (não vai para o Git)
if (-not $env:ANDROID_HOME) { throw "Defina ANDROID_HOME (pasta do Android SDK) ou crie config.local.ps1 a partir de config.example.ps1" }
if (-not $env:JAVA_HOME)    { throw "Defina JAVA_HOME (pasta do JDK 21) ou crie config.local.ps1 a partir de config.example.ps1" }
$sdk   = $env:ANDROID_HOME
$bt    = "$sdk\build-tools\36.1.0"
$jar   = "$sdk\platforms\android-36\android.jar"
$jdk   = $env:JAVA_HOME
$env:Path = "$jdk\bin;$env:Path"
$out   = "$here\build"

Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory "$out\classes","$out\dex" | Out-Null

& "$bt\aapt2.exe" compile --dir "$here\res" -o "$out\res.zip"
if ($LASTEXITCODE) { throw "aapt2 compile falhou" }
& "$bt\aapt2.exe" link -o "$out\base.apk" --manifest "$here\AndroidManifest.xml" -I $jar -A "$here\assets" `
    --min-sdk-version 25 --target-sdk-version 25 "$out\res.zip"
if ($LASTEXITCODE) { throw "aapt2 link falhou" }

$src = Get-ChildItem "$here\src" -Recurse -Filter *.java | ForEach-Object FullName
& javac --release 8 -cp $jar -encoding UTF-8 -nowarn -Xlint:-options -d "$out\classes" $src
if ($LASTEXITCODE) { throw "javac falhou" }

& jar cf "$out\classes.jar" -C "$out\classes" .
& "$bt\d8.bat" --release --min-api 25 --lib $jar --output "$out\dex" "$out\classes.jar"
if ($LASTEXITCODE) { throw "d8 falhou" }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::Open("$out\base.apk", "Update")
[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$out\dex\classes.dex", "classes.dex") | Out-Null
$zip.Dispose()

& "$bt\zipalign.exe" -f 4 "$out\base.apk" "$out\aligned.apk"

$ks = "$here\..\..\tvbox\lisinho.keystore"   # mesma chave da versão TV Box (gerada por tvbox\build.ps1)
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:lisinho --key-pass pass:lisinho `
    --out "$here\LisinhoFire.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw "apksigner falhou" }
Write-Host "OK -> $here\LisinhoFire.apk"
