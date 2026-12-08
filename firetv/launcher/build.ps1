# Compila o Lisinho Fire sem Gradle (aapt2 + javac + d8 + apksigner)
$ErrorActionPreference = "Stop"
$here  = $PSScriptRoot
$sdk   = "C:\Users\Rogger\Clone moises\.tools\android-sdk"
$bt    = "$sdk\build-tools\36.1.0"
$jar   = "$sdk\platforms\android-36\android.jar"
$jdk   = "C:\Users\Rogger\Clone moises\.tools\jdk-21.0.13+9"
$env:JAVA_HOME = $jdk; $env:Path = "$jdk\bin;$env:Path"
$out   = "$here\build"

Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory "$out\classes","$out\dex" | Out-Null

& "$bt\aapt2.exe" compile --dir "$here\res" -o "$out\res.zip"
if ($LASTEXITCODE) { throw "aapt2 compile falhou" }
& "$bt\aapt2.exe" link -o "$out\base.apk" --manifest "$here\AndroidManifest.xml" -I $jar `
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
