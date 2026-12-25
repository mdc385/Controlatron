# R-Controlatron v9.26 (Rust) - Android build script
#
# Builds three signed APKs into <repo>/release:
#   R-Controlatron-v9.26.apk         universal (arm64-v8a, armeabi-v7a)
#   R-Controlatron-v9.26-arm64.apk   arm64-v8a phones only
#   R-Controlatron-v9.26-armv7.apk   armeabi-v7a phones only
# Also builds an x86_64 emulator APK into <repo>/R-Controlatron/build
# (not a release; for testing on an x86_64 emulator only).
#
# Requirements:
#   - Android SDK with platform 35/36 and NDK
#   - JDK 17
#   - Rust with targets aarch64-linux-android, armv7-linux-androideabi,
#     x86_64-linux-android
#   - switchpad.keystore in the repository root (never committed)
#   - environment variable SWITCHPAD_KS_PASS with the keystore password
#
# Usage:
#   $env:SWITCHPAD_KS_PASS = '<password>'
#   powershell -NoProfile -ExecutionPolicy Bypass -File R-Controlatron\build.ps1

$ErrorActionPreference = 'Continue'
$HERE = Split-Path -Parent $MyInvocation.MyCommand.Path
$ROOT = Split-Path -Parent $HERE
$CRATE = Join-Path $HERE 'controlatron'
$MANIFEST = Join-Path $HERE 'AndroidManifest.xml'
$JAVA_SRCS = @(Get-ChildItem (Join-Path $HERE 'android') -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$BUILD = Join-Path $HERE 'build'
$RELEASE = Join-Path $ROOT 'release'
$RES = Join-Path $ROOT 'res'
$RESICON = Join-Path $HERE 'res-icon'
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

# ---- SDK, NDK and JDK discovery (environment first, then common paths) -----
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

$NDK = Get-ChildItem (Join-Path $SDK 'ndk') -Directory -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $NDK) { Fail 'Android NDK not found.' }
$NDK_BIN = Join-Path $NDK.FullName 'toolchains\llvm\prebuilt\windows-x86_64\bin'
if (-not (Test-Path $NDK_BIN)) { Fail "NDK clang not found: $NDK_BIN" }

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

$CARGO = Join-Path $env:USERPROFILE '.cargo\bin\cargo.exe'
if (-not (Test-Path $CARGO)) {
    $c = Get-Command cargo.exe -ErrorAction SilentlyContinue
    if ($c) { $CARGO = $c.Source } else { Fail 'cargo not found' }
}
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = Join-Path $NDK_BIN 'aarch64-linux-android29-clang.cmd'
$env:CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER = Join-Path $NDK_BIN 'armv7a-linux-androideabi29-clang.cmd'
$env:CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER = Join-Path $NDK_BIN 'x86_64-linux-android29-clang.cmd'

$aapt2 = Join-Path $BT 'aapt2.exe'
$zipalign = Join-Path $BT 'zipalign.exe'
$apksigner = Join-Path $BT 'apksigner.bat'
$javac = Join-Path $JDK 'bin\javac.exe'
$jar = Join-Path $JDK 'bin\jar.exe'
$d8 = Join-Path $BT 'd8.bat'
if (-not (Test-Path $d8)) { Fail 'd8.bat not found' }

if (Test-Path $BUILD) { Remove-Item -LiteralPath $BUILD -Recurse -Force }
New-Item -ItemType Directory -Path $BUILD -Force | Out-Null
New-Item -ItemType Directory -Path $RELEASE -Force | Out-Null

$TARGETS = @(
    @{ Triple = 'aarch64-linux-android'; Abi = 'arm64-v8a' },
    @{ Triple = 'armv7-linux-androideabi'; Abi = 'armeabi-v7a' },
    @{ Triple = 'x86_64-linux-android'; Abi = 'x86_64' }
)

Write-Host '[1/5] cargo build (release, 3 ABIs)...'
foreach ($t in $TARGETS) {
    & $CARGO build --release --manifest-path (Join-Path $CRATE 'Cargo.toml') --target $t.Triple
    if ($LASTEXITCODE -ne 0) { Fail "cargo build failed for $($t.Triple)" }
}

Write-Host '[2/5] Java bridges (javac + d8)...'
$classes = Join-Path $BUILD 'classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
& $javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath $PLATFORM -d $classes $JAVA_SRCS
if ($LASTEXITCODE -ne 0) { Fail 'javac failed' }
$dex = Join-Path $BUILD 'dex'
New-Item -ItemType Directory -Path $dex -Force | Out-Null
$classFiles = @(Get-ChildItem $classes -Recurse -Filter *.class | ForEach-Object { $_.FullName })
if ($classFiles.Count -eq 0) { Fail 'no compiled Java classes' }
& $d8 --release --min-api 29 --lib $PLATFORM --output $dex $classFiles
if ($LASTEXITCODE -ne 0) { Fail 'd8 failed' }
if (-not (Test-Path (Join-Path $dex 'classes.dex'))) { Fail 'd8 produced no classes.dex' }

Write-Host '[3/5] resources + manifest...'
$flata = Join-Path $BUILD 'res.zip'
& $aapt2 compile --dir $RES -o $flata
Check 'aapt2 compile'
$flata2 = Join-Path $BUILD 'resicon.zip'
& $aapt2 compile --dir $RESICON -o $flata2
Check 'aapt2 compile (icons)'
$base = Join-Path $BUILD 'base.apk'
$log = & $aapt2 link -o $base -I $PLATFORM --manifest $MANIFEST --min-sdk-version 28 --target-sdk-version 36 $flata $flata2 2>&1
if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail 'aapt2 link failed' }

Write-Host '[4/5] pack, align and sign 3 APKs...'
$libs = Join-Path $BUILD 'libs'
foreach ($t in $TARGETS) {
    $so = Join-Path $CRATE "target\$($t.Triple)\release\libmain.so"
    if (-not (Test-Path $so)) { Fail "missing $so" }
    $dir = Join-Path $libs "lib\$($t.Abi)"
    New-Item -ItemType Directory -Path $dir -Force | Out-Null
    Copy-Item $so (Join-Path $dir 'libmain.so') -Force
}
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Build-Apk([string]$outName, [string[]]$abis, [string]$dest = $RELEASE) {
    $apk = Join-Path $BUILD "$outName.unsigned.apk"
    Copy-Item $base $apk -Force
    $jarArgs = @('uf', $apk)
    foreach ($abi in $abis) {
        $jarArgs += @('-C', $libs, "lib/$abi/libmain.so")
    }
    $jarArgs += @('-C', $dex, 'classes.dex')
    & $jar @jarArgs | Out-Host
    if ($LASTEXITCODE -ne 0) { Fail "jar failed for $outName" }
    $aligned = Join-Path $BUILD "$outName.aligned.apk"
    & $zipalign -P 16 -f 4 $apk $aligned
    if ($LASTEXITCODE -ne 0) { Fail "zipalign failed for $outName" }
    $out = Join-Path $dest $outName
    $log = & $apksigner sign --ks $KEYSTORE --ks-pass env:SWITCHPAD_KS_PASS --key-pass env:SWITCHPAD_KS_PASS --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out $out $aligned 2>&1
    if ($LASTEXITCODE -ne 0) { $log | Write-Host; Fail "apksigner sign failed for $outName" }
    & $apksigner verify $out
    if ($LASTEXITCODE -ne 0) { Fail "apksigner verify failed for $outName" }
    $za = [System.IO.Compression.ZipFile]::OpenRead($out)
    try {
        $libEntries = @($za.Entries | Where-Object { $_.FullName -like 'lib/*' } | ForEach-Object { $_.FullName })
    } finally { $za.Dispose() }
    if ($libEntries.Count -ne $abis.Count) {
        Fail "$outName packed $($libEntries.Count) native libs, expected $($abis.Count)"
    }
    $hash = (Get-FileHash $out -Algorithm SHA256).Hash
    Write-Host "      $outName  [$($abis -join ', ')]  SHA256 $hash"
}

Build-Apk "R-Controlatron-v$VERSION.apk" @('arm64-v8a', 'armeabi-v7a')
Build-Apk "R-Controlatron-v$VERSION-arm64.apk" @('arm64-v8a')
Build-Apk "R-Controlatron-v$VERSION-armv7.apk" @('armeabi-v7a')
Build-Apk 'R-Controlatron-x86_64-test.apk' @('x86_64') $BUILD

Write-Host "[5/5] done. APKs are in $RELEASE"
