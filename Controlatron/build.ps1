# Controlatron v9.26 (normal Android / Java edition) - build script
#
# Pure Java app: all UI, HID and settings are Java (android.jar only), no
# native libraries. NativeCore.java loads the optional controlatron_core
# library when present and falls back to the Java implementation otherwise.
#
# Builds one signed APK into <repo>/release:
#   Controlatron-v9.26.apk   universal (pure Java, every ABI)
#
# Requirements:
#   - Android SDK with platform 35/36 (build-tools: aapt2, d8, zipalign, apksigner)
#   - JDK 17
#   - switchpad.keystore in the repository root (never committed)
#   - environment variable SWITCHPAD_KS_PASS with the keystore password
#
# Usage:
#   $env:SWITCHPAD_KS_PASS = '<password>'
#   powershell -NoProfile -ExecutionPolicy Bypass -File Controlatron\build.ps1

$ErrorActionPreference = 'Continue'
$HERE = Split-Path -Parent $MyInvocation.MyCommand.Path
$ROOT = Split-Path -Parent $HERE
$MANIFEST = Join-Path $HERE 'AndroidManifest.xml'
$JAVA_SRCS = @(Get-ChildItem (Join-Path $HERE 'src') -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$PACKER = Join-Path $HERE 'tools\ApkPacker.java'
$BUILD = Join-Path $HERE 'build'
$RELEASE = Join-Path $ROOT 'release'
$RES = Join-Path $ROOT 'res'
$RESICON = Join-Path $HERE 'res-icon'
$ASSETS = Join-Path $ROOT 'assets'
$KEYSTORE = Join-Path $ROOT 'switchpad.keystore'
$VERSION = '9.26'

function Fail($msg) { Write-Host "FAILED: $msg"; exit 1 }
function Check([string]$what) {
    if ($LASTEXITCODE -ne 0) { throw "$what failed with exit code $LASTEXITCODE" }
}

if (-not $env:SWITCHPAD_KS_PASS) {
    Fail 'Set SWITCHPAD_KS_PASS to the keystore password before building.'
}
if (-not (Test-Path $KEYSTORE)) {
    Fail "Keystore not found: $KEYSTORE (keep it local, never commit it)."
}

# ---- SDK and JDK discovery (environment first, then common paths) ----------
$SDK = $null
foreach ($p in @($env:ANDROID_SDK_ROOT, $env:ANDROID_HOME,
        (Join-Path $env:LOCALAPPDATA 'Android\Sdk'),
        'C:\Android\sdk',
        (Join-Path $ROOT 'sdk'))) {
    if ($p -and (Test-Path (Join-Path $p 'platforms'))) { $SDK = $p; break }
}
if (-not $SDK) { Fail 'Android SDK not found. Set ANDROID_SDK_ROOT.' }

$BT = Get-ChildItem (Join-Path $SDK 'build-tools') -Directory |
    Where-Object { Test-Path (Join-Path $_.FullName 'aapt2.exe') } |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $BT) { Fail 'No build-tools with aapt2.exe' }
$BT = $BT.FullName

$PLATFORM = Join-Path $SDK 'platforms\android-35\android.jar'
if (-not (Test-Path $PLATFORM)) {
    $latest = Get-ChildItem (Join-Path $SDK 'platforms') -Directory |
        Sort-Object Name -Descending | Select-Object -First 1
    if (-not $latest) { Fail 'No Android platform installed.' }
    $PLATFORM = Join-Path $latest.FullName 'android.jar'
}

$JDK = $null
foreach ($p in @($env:JAVA_HOME,
        (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr'),
        'C:\Program Files\Java\jdk-17',
        'C:\Program Files\Eclipse Adoptium\jdk-17')) {
    if ($p -and (Test-Path (Join-Path $p 'bin\java.exe'))) { $JDK = $p; break }
}
if (-not $JDK) { Fail 'JDK 17 not found. Set JAVA_HOME.' }
$env:JAVA_HOME = $JDK
$env:PATH = (Join-Path $JDK 'bin') + ';' + $env:PATH

$aapt2 = Join-Path $BT 'aapt2.exe'
$zipalign = Join-Path $BT 'zipalign.exe'
$apksigner = Join-Path $BT 'apksigner.bat'
$javac = Join-Path $JDK 'bin\javac.exe'
$jar = Join-Path $JDK 'bin\jar.exe'
$java = Join-Path $JDK 'bin\java.exe'
$d8 = Join-Path $BT 'd8.bat'
if (-not (Test-Path $d8)) { Fail 'd8.bat not found' }

if (Test-Path $BUILD) { Remove-Item -LiteralPath $BUILD -Recurse -Force }
foreach ($d in @($BUILD, (Join-Path $BUILD 'gen'), (Join-Path $BUILD 'classes'), (Join-Path $BUILD 'dex'), (Join-Path $BUILD 'tools'), (Join-Path $BUILD 'extra'), $RELEASE)) {
    New-Item -ItemType Directory -Path $d -Force | Out-Null
}

Write-Host '[1/6] resources + manifest...'
$flata = Join-Path $BUILD 'res.zip'
$log = & $aapt2 compile --dir $RES -o $flata 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'aapt2 compile failed' }
$flata2 = Join-Path $BUILD 'resicon.zip'
$log = & $aapt2 compile --dir $RESICON -o $flata2 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'aapt2 compile (icons) failed' }
$base = Join-Path $BUILD 'base.apk'
$gen = Join-Path $BUILD 'gen'
$log = & $aapt2 link -o $base -I $PLATFORM --manifest $MANIFEST --java $gen --min-sdk-version 28 --target-sdk-version 36 $flata $flata2 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'aapt2 link failed' }

Write-Host '[2/6] compile Java...'
$classes = Join-Path $BUILD 'classes'
$rJava = Get-ChildItem $gen -Recurse -Filter R.java | ForEach-Object { $_.FullName }
$log = & $javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath $PLATFORM -d $classes ($JAVA_SRCS + $rJava) 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'javac failed' }

Write-Host '[3/6] dex...'
$classesJar = Join-Path $BUILD 'classes.jar'
$log = & $jar cf $classesJar -C $classes . 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'jar failed' }
$dex = Join-Path $BUILD 'dex'
$log = & $d8 --release --lib $PLATFORM --min-api 28 --output $dex $classesJar 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'd8 failed' }
if (-not (Test-Path (Join-Path $dex 'classes.dex'))) { Fail 'd8 produced no classes.dex' }

Write-Host '[4/6] pack assets + dex...'
$tooldir = Join-Path $BUILD 'tools'
$log = & $javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d $tooldir $PACKER 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'ApkPacker compile failed' }
$extra = Join-Path $BUILD 'extra'
Copy-Item (Join-Path $dex 'classes.dex') (Join-Path $extra 'classes.dex') -Force
if (Test-Path $ASSETS) {
    $assetDst = Join-Path $extra 'assets'
    New-Item -ItemType Directory -Path $assetDst -Force | Out-Null
    foreach ($ext in @('*.ttf', '*.otf')) {
        Get-ChildItem $ASSETS -Filter $ext | Copy-Item -Destination $assetDst -Force
    }
}
$unsigned = Join-Path $BUILD 'unsigned.apk'
$log = & $java -cp $tooldir ApkPacker $base $unsigned $extra 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'ApkPacker failed' }

Write-Host '[5/6] align, sign and verify...'
$aligned = Join-Path $BUILD 'aligned.apk'
$log = & $zipalign -P 16 -f 4 $unsigned $aligned 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'zipalign failed' }
$outName = "Controlatron-v$VERSION.apk"
$out = Join-Path $RELEASE $outName
$log = & $apksigner sign --ks $KEYSTORE --ks-pass env:SWITCHPAD_KS_PASS --key-pass env:SWITCHPAD_KS_PASS --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out $out $aligned 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'apksigner sign failed' }
& $apksigner verify $out
if ($LASTEXITCODE -ne 0) { Fail 'apksigner verify failed' }
$hash = (Get-FileHash $out -Algorithm SHA256).Hash
Write-Host "[6/6] done. $outName  SHA256 $hash"
