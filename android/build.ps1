$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$root=Split-Path $PSScriptRoot
if(!$env:JAVA_HOME){throw "Set JAVA_HOME to an installed JDK (21 recommended)."}
if(!$env:ANDROID_HOME){$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"}
$bin="$env:JAVA_HOME\bin"; $bt="$env:ANDROID_HOME\build-tools\36.1.0"
$platform="$env:ANDROID_HOME\platforms\android-36\android.jar"
foreach($d in 'out','out\classes','out\dex'){New-Item -ItemType Directory -Force $d|Out-Null}
& "$bt\aapt2.exe" compile --dir res -o out\res.zip
if($LASTEXITCODE){throw 'resource compilation failed'}
& "$bt\aapt2.exe" link -I $platform --manifest AndroidManifest.xml -o out\unsigned.apk out\res.zip
if($LASTEXITCODE){throw 'resource link failed'}
$java=Get-ChildItem src -Filter '*.java' -Recurse | Select-Object -ExpandProperty FullName
& "$bin\javac.exe" -encoding UTF-8 --release 8 -cp $platform -d out\classes $java
if($LASTEXITCODE){throw 'Java compilation failed'}
& "$bin\jar.exe" cf out\classes.jar -C out\classes .
if($LASTEXITCODE){throw 'jar failed'}
& "$bt\d8.bat" --lib $platform --min-api 26 --output out\dex out\classes.jar
if($LASTEXITCODE){throw 'D8 failed'}
& "$bin\jar.exe" uf out\unsigned.apk -C out\dex classes.dex
if($LASTEXITCODE){throw 'DEX insertion failed'}
& "$bt\zipalign.exe" -f 4 out\unsigned.apk out\aligned.apk
if($LASTEXITCODE){throw 'Zip alignment failed'}
New-Item -ItemType Directory -Force (Join-Path $root 'dist') | Out-Null
if(!$env:CIRCUITPAD_KEYSTORE){
    Copy-Item -LiteralPath 'out\aligned.apk' -Destination (Join-Path $root 'dist\CircuitPad-0.5.16-unsigned.apk') -Force
    return
}
if(!$env:CIRCUITPAD_KEY_ALIAS -or !$env:CIRCUITPAD_STOREPASS -or !$env:CIRCUITPAD_KEYPASS){ throw 'Set the signer alias and both password environment variables.' }
$file=Join-Path $root 'dist\CircuitPad-0.5.16.apk'
& "$bt\apksigner.bat" sign --ks $env:CIRCUITPAD_KEYSTORE --ks-key-alias $env:CIRCUITPAD_KEY_ALIAS --ks-pass env:CIRCUITPAD_STOREPASS --key-pass env:CIRCUITPAD_KEYPASS --out $file out\aligned.apk
if($LASTEXITCODE){throw 'APK signing failed'}
& "$bt\apksigner.bat" verify --verbose $file
if($LASTEXITCODE){throw 'APK verification failed'}