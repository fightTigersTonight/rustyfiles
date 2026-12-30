param(
    [string]$NdkPath = "",
    [ValidateSet("debug", "release")]
    [string]$Profile = "release"
)

$ErrorActionPreference = "Stop"

$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$Manifest = Join-Path $RepoRoot "crates\rf-android\Cargo.toml"
$TargetTriple = "aarch64-linux-android"
$ApiLevel = 26

if ([string]::IsNullOrWhiteSpace($NdkPath)) {
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_NDK_HOME) -and (Test-Path $env:ANDROID_NDK_HOME)) {
        $NdkPath = $env:ANDROID_NDK_HOME
    } elseif (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME) -and (Test-Path (Join-Path $env:ANDROID_HOME "ndk"))) {
        $NdkPath = Get-ChildItem (Join-Path $env:ANDROID_HOME "ndk") -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
    } elseif (Test-Path "D:\Android\Sdk\ndk\27.1.12297006") {
        $NdkPath = "D:\Android\Sdk\ndk\27.1.12297006"
    } elseif (Test-Path "D:\Android\Sdk\ndk") {
        $NdkPath = Get-ChildItem "D:\Android\Sdk\ndk" -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
    }
}

if ([string]::IsNullOrWhiteSpace($NdkPath) -or -not (Test-Path $NdkPath)) {
    throw "Android NDK not found. Pass -NdkPath or set ANDROID_NDK_HOME / ANDROID_HOME."
}

$ToolchainBin = Join-Path $NdkPath "toolchains\llvm\prebuilt\windows-x86_64\bin"
$ClangExe = Join-Path $ToolchainBin "clang.exe"
$ClangCmd = Join-Path $ToolchainBin "aarch64-linux-android$ApiLevel-clang.cmd"
$ClangxxCmd = Join-Path $ToolchainBin "aarch64-linux-android$ApiLevel-clang++.cmd"
$ArExe = Join-Path $ToolchainBin "llvm-ar.exe"

if (-not (Test-Path $ClangCmd)) {
    throw "NDK clang wrapper not found at $ClangCmd"
}

Write-Host "Using NDK: $NdkPath"

# Add NDK bin to PATH for any sub-tools.
$env:PATH = "$ToolchainBin;$env:PATH"
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $ClangCmd
# cc-rs / ring handle clang.exe with --target reliably on Windows.
$env:CC_aarch64_linux_android = $ClangExe
$env:CXX_aarch64_linux_android = $ClangxxCmd
$env:CFLAGS_aarch64_linux_android = "--target=aarch64-linux-android$ApiLevel"
$env:AR_aarch64_linux_android = $ArExe
$env:RANLIB_aarch64_linux_android = Join-Path $ToolchainBin "llvm-ranlib.exe"

$CargoArgs = @("build", "--manifest-path", $Manifest, "--target", $TargetTriple)
if ($Profile -eq "release") {
    $CargoArgs += "--release"
}

Write-Host "Running: cargo $($CargoArgs -join ' ')"
& cargo @CargoArgs
if ($LASTEXITCODE -ne 0) {
    throw "cargo build failed with exit code $LASTEXITCODE"
}

$SoSrc = Join-Path $RepoRoot "crates\rf-android\target\$TargetTriple\$Profile\librf_android.so"
$JniDir = Join-Path $PSScriptRoot "app\src\main\jniLibs\arm64-v8a"
$SoDst = Join-Path $JniDir "librf_android.so"
New-Item -ItemType Directory -Force -Path $JniDir | Out-Null
Copy-Item -Force -Path $SoSrc -Destination $SoDst
Write-Host "Copied $SoSrc -> $SoDst ($((Get-Item $SoDst).Length) bytes)"

$OutDir = Join-Path $PSScriptRoot "app\src\main\java"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
Write-Host "Generating Kotlin UniFFI bindings..."
& cargo run --manifest-path $Manifest -p rf-android-bindgen --bin uniffi-bindgen -- generate `
    --library $SoSrc `
    --language kotlin `
    --out-dir $OutDir
if ($LASTEXITCODE -ne 0) {
    throw "uniffi-bindgen failed with exit code $LASTEXITCODE"
}

$StripExe = Join-Path $ToolchainBin "llvm-strip.exe"
if (Test-Path $StripExe) {
    & $StripExe --strip-unneeded $SoDst
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Stripped unneeded symbols from $SoDst ($((Get-Item $SoDst).Length) bytes)"
    }
}

Write-Host "Done."
