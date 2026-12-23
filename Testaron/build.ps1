# Build Testaron with the GNU toolchain (gcc.exe) when it is available, or with
# MSVC (Visual Studio 2022) through stable-x86_64-pc-windows-msvc when it is not.
# No Gradle, no crates.
#
# Usage:
#   powershell -NoProfile -ExecutionPolicy Bypass -File Testaron\build.ps1
#   $env:TESTARON_VCVARS = '<path to vcvars64.bat>' (optional, MSVC fallback)
param([string]$MsvcVcvars = $env:TESTARON_VCVARS)
$ErrorActionPreference = 'Stop'
$HERE = Split-Path -Parent $MyInvocation.MyCommand.Path
$target = Join-Path $HERE 'target'
New-Item -ItemType Directory -Force -Path $target | Out-Null
$cargo = Join-Path $env:USERPROFILE '.cargo\bin\cargo.exe'
if (-not (Test-Path $cargo)) { $cargo = 'cargo.exe' }

# Embed the same icon the launcher uses, and give the window its icon.
$res = Join-Path $target 'Testaron.res.o'
$rc = Join-Path $target 'Testaron.rc'
$ico = (Join-Path $HERE 'icon.ico') -replace '\\', '/'
Set-Content -Path $rc -Encoding ASCII -Value "1 ICON `"$ico`""

$gcc = $null
$cmd = Get-Command gcc.exe -ErrorAction SilentlyContinue
if ($cmd) { $gcc = $cmd.Source }
elseif ($env:MINGW_BIN) { $p = Join-Path $env:MINGW_BIN 'gcc.exe'; if (Test-Path $p) { $gcc = $p } }

if ($gcc) {
    $bin = Split-Path $gcc
    $env:PATH = $bin + ';' + $env:PATH
    $env:CARGO_TARGET_X86_64_PC_WINDOWS_GNU_LINKER = $gcc
    $selfContained = Join-Path $env:USERPROFILE '.rustup\toolchains\stable-x86_64-pc-windows-gnu\lib\rustlib\x86_64-pc-windows-gnu\lib\self-contained'
    $sysLib = Join-Path (Split-Path $bin) 'x86_64-w64-mingw32\lib'
    foreach ($lib in @('libgcc.a', 'libgcc_eh.a')) {
        $dst = Join-Path $sysLib $lib
        $src = Join-Path $selfContained $lib
        if ((Test-Path $sysLib) -and -not (Test-Path $dst) -and (Test-Path $src)) { Copy-Item $src $dst -Force }
    }
    $windres = Join-Path $bin 'windres.exe'
    $linkIcon = $false
    if (Test-Path $windres) {
        & $windres -i $rc -o $res --input-format=rc --output-format=coff
        $linkIcon = ($LASTEXITCODE -eq 0) -and (Test-Path $res)
    }
    if ($linkIcon) {
        & $cargo '+stable-x86_64-pc-windows-gnu' rustc --release --bin Testaron --manifest-path (Join-Path $HERE 'Cargo.toml') -- -C "link-arg=$res"
    } else {
        & $cargo '+stable-x86_64-pc-windows-gnu' build --release --manifest-path (Join-Path $HERE 'Cargo.toml')
    }
    if ($LASTEXITCODE -ne 0) { throw 'cargo build failed (GNU toolchain)' }
    Write-Host "Built Testaron.exe with $gcc"
} else {
    if (-not $MsvcVcvars) {
        foreach ($p in @(
            'C:\Program Files\Microsoft Visual Studio\2022\Community\VC\Auxiliary\Build\vcvars64.bat',
            'C:\Program Files\Microsoft Visual Studio\2022\Professional\VC\Auxiliary\Build\vcvars64.bat',
            'C:\Program Files\Microsoft Visual Studio\2022\Enterprise\VC\Auxiliary\Build\vcvars64.bat',
            'C:\Program Files (x86)\Microsoft Visual Studio\2022\BuildTools\VC\Auxiliary\Build\vcvars64.bat')) {
            if (Test-Path $p) { $MsvcVcvars = $p; break }
        }
    }
    if (-not $MsvcVcvars) {
        $vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio\Installer\vswhere.exe'
        if (Test-Path $vswhere) {
            $inst = & $vswhere -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath 2>$null
            if ($inst) {
                $cand = Join-Path $inst 'VC\Auxiliary\Build\vcvars64.bat'
                if (Test-Path $cand) { $MsvcVcvars = $cand }
            }
        }
    }
    if (-not $MsvcVcvars -or -not (Test-Path $MsvcVcvars)) {
        throw 'No mingw-w64 gcc found and no Visual Studio C++ tools found. Put gcc.exe on PATH (or set MINGW_BIN), or install VS C++ tools (or set TESTARON_VCVARS to vcvars64.bat).'
    }
    $cmdFile = Join-Path $target 'msvc-build.cmd'
    $resO = Join-Path $target 'Testaron.res'
    $toml = Join-Path $HERE 'Cargo.toml'
    $lines = @(
        '@echo off',
        "call `"$MsvcVcvars`" >nul",
        "rc.exe /nologo /fo `"$resO`" `"$rc`" >nul 2>&1",
        "if errorlevel 1 goto plain",
        "`"$cargo`" +stable-x86_64-pc-windows-msvc rustc --release --bin Testaron --manifest-path `"$toml`" -- -C `"link-arg=$resO`"",
        "if errorlevel 1 exit /b 1",
        "goto done",
        ':plain',
        "`"$cargo`" +stable-x86_64-pc-windows-msvc build --release --manifest-path `"$toml`"",
        "if errorlevel 1 exit /b 1",
        ':done'
    )
    Set-Content -Path $cmdFile -Encoding ASCII -Value $lines
    & cmd.exe /c $cmdFile
    if ($LASTEXITCODE -ne 0) { throw 'cargo build failed (MSVC toolchain)' }
    $m = if (Test-Path $resO) { 'with icon' } else { 'no icon' }
    Write-Host "Built Testaron.exe with MSVC ($m)"
}

$exe = Join-Path $target 'release\Testaron.exe'
if (-not (Test-Path $exe)) {
    $exe = Join-Path $target 'x86_64-pc-windows-gnu\release\Testaron.exe'
}
if (-not (Test-Path $exe)) { throw 'Testaron.exe was not produced' }
Copy-Item $exe (Join-Path $HERE 'Testaron.exe') -Force
