# Build Testaron with the GNU toolchain (no Gradle, no crates).
$ErrorActionPreference = 'Stop'
$HERE = Split-Path -Parent $MyInvocation.MyCommand.Path
$gcc = $null
$cmd = Get-Command gcc.exe -ErrorAction SilentlyContinue
if ($cmd) { $gcc = $cmd.Source }
elseif ($env:MINGW_BIN) { $p = Join-Path $env:MINGW_BIN 'gcc.exe'; if (Test-Path $p) { $gcc = $p } }
if (-not $gcc) { throw 'No mingw-w64 gcc found. Install MinGW-w64 and add gcc.exe to PATH (or set MINGW_BIN).' }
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
$cargo = Join-Path $env:USERPROFILE '.cargo\bin\cargo.exe'
if (-not (Test-Path $cargo)) { $cargo = 'cargo.exe' }
$target = Join-Path $HERE 'target'
New-Item -ItemType Directory -Force -Path $target | Out-Null

# Embed the same icon the launcher uses, and give the window its icon.
$res = Join-Path $target 'Testaron.res.o'
$rc = Join-Path $target 'Testaron.rc'
$ico = (Join-Path $HERE 'icon.ico') -replace '\\','/'
Set-Content -Path $rc -Encoding ASCII -Value "1 ICON `"$ico`""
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
if ($LASTEXITCODE -ne 0) { throw 'cargo build failed' }

$exe = Join-Path $target 'release\Testaron.exe'
if (-not (Test-Path $exe)) {
    $exe = Join-Path $target 'x86_64-pc-windows-gnu\release\Testaron.exe'
}
if (-not (Test-Path $exe)) { throw 'Testaron.exe was not produced' }
Copy-Item $exe (Join-Path $HERE 'Testaron.exe') -Force
Write-Host "Built Testaron.exe with $gcc (icon: $linkIcon)"