<#
.SYNOPSIS
  Menjalankan tes unit dan instrumented di AVD, lalu menulis PASS atau FAIL.

.DESCRIPTION
  Menyalakan AVD bila belum ada emulator, menunggu sampai boot selesai, lalu menjalankan
  :app:testDebugUnitTest dan :app:connectedDebugAndroidTest. Hasil dibaca dari XML di app\build.
  Alur lengkap ada di docs\feature-workflow.md. Cara manual ada di docs\debug-avd.md.

.PARAMETER Avd
  Nama AVD yang dinyalakan bila belum berjalan. Default Pixel_8_2 (tampil sebagai "Pixel 8 (2)").

.PARAMETER Filter
  Nama kelas tes sederhana, misalnya DebtPayMonthTest. Membatasi unit dan instrumented test ke kelas itu.
  Kelas harus berada di paket com.andreas.smartmoney, atau di-set sendiri lewat argumen runner.

.PARAMETER UnitOnly
  Hanya menjalankan unit test, tanpa perangkat.

.PARAMETER BootTimeoutSec
  Batas waktu menunggu emulator muncul dan selesai boot.

.EXAMPLE
  .\scripts\test-avd.ps1
.EXAMPLE
  .\scripts\test-avd.ps1 -Filter DebtPayMonthTest
#>
param(
    [string]$Avd = "Pixel_8_2",
    [string]$Filter = "",
    [switch]$UnitOnly,
    [int]$BootTimeoutSec = 300
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# --- SDK dari local.properties (ditulis Android Studio dengan escape \: dan \\) ---
$sdkLine = Get-Content (Join-Path $root "local.properties") | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
if (-not $sdkLine) { throw "sdk.dir tidak ada di local.properties." }
$sdk = (($sdkLine -replace '^sdk\.dir=', '') -replace '\\:', ':') -replace '\\\\', '\'
$adb = Join-Path $sdk "platform-tools\adb.exe"
$emulator = Join-Path $sdk "emulator\emulator.exe"

function Get-Devices {
    # Baris seperti "emulator-5554<TAB>device". Status offline atau unauthorized tidak dihitung.
    & $adb devices | Select-String -Pattern '^(\S+)\s+device\b' | ForEach-Object { $_.Matches[0].Groups[1].Value }
}

function Get-TestSummary([string]$dir) {
    $files = Get-ChildItem -Path $dir -Filter *.xml -ErrorAction SilentlyContinue
    $summary = [pscustomobject]@{ Tests = 0; Failures = 0; Errors = 0; Files = $files.Count }
    foreach ($file in $files) {
        # Unit: root <testsuite>. Instrumented: root <testsuites> yang sudah menjumlahkan semua <testsuite>.
        # Keduanya punya atribut tests, failures, dan errors di elemen root.
        [xml]$doc = Get-Content -Raw -Path $file.FullName
        $root = $doc.DocumentElement
        $summary.Tests += [int]$root.tests
        $summary.Failures += [int]$root.failures
        $summary.Errors += [int]$root.errors
    }
    return $summary
}

$deadline = (Get-Date).AddSeconds($BootTimeoutSec)
$serial = $null

if (-not $UnitOnly) {
    $devices = @(Get-Devices)
    if ($devices.Count -gt 1) {
        throw "Ada $($devices.Count) perangkat: $($devices -join ', '). Sisakan satu saja (lihat docs\debug-avd.md bagian 3)."
    }
    if ($devices.Count -eq 0) {
        Write-Host "Belum ada perangkat. Menyalakan AVD '$Avd' (tanpa snapshot)..."
        Start-Process -FilePath $emulator -ArgumentList @("-avd", $Avd, "-no-snapshot-save") -WindowStyle Minimized
        do {
            Start-Sleep -Seconds 5
            $devices = @(Get-Devices)
        } while ($devices.Count -eq 0 -and (Get-Date) -lt $deadline)
        if ($devices.Count -eq 0) { throw "Emulator tidak muncul dalam $BootTimeoutSec detik." }
    }
    $serial = $devices[0]

    Write-Host "Menunggu $serial selesai boot..."
    do {
        Start-Sleep -Seconds 3
        $boot = ((& $adb -s $serial shell getprop sys.boot_completed) -join '').Trim()
    } while ($boot -ne '1' -and (Get-Date) -lt $deadline)
    if ($boot -ne '1') { throw "$serial belum selesai boot dalam $BootTimeoutSec detik." }
    Write-Host "$serial siap."
}

# --- Gradle: unit test dulu, lalu instrumented di AVD ---
$gradleArgs = @()
if ($Filter) { $gradleArgs += @(":app:testDebugUnitTest", "--tests", "*$Filter*") } else { $gradleArgs += ":app:testDebugUnitTest" }
if (-not $UnitOnly) {
    $gradleArgs += ":app:connectedDebugAndroidTest"
    if ($Filter) { $gradleArgs += "-Pandroid.testInstrumentationRunnerArguments.class=com.andreas.smartmoney.$Filter" }
}
$gradleArgs += "--console=plain"

Write-Host "Menjalankan: gradlew.bat $($gradleArgs -join ' ')"
& (Join-Path $root "gradlew.bat") @gradleArgs
$gradleExit = $LASTEXITCODE

$unit = Get-TestSummary (Join-Path $root "app\build\test-results\testDebugUnitTest")
$instr = if ($UnitOnly) { $null } else { Get-TestSummary (Join-Path $root "app\build\outputs\androidTest-results\connected\debug") }

Write-Host ""
Write-Host "=== Ringkasan ==="
Write-Host ("Unit test         : {0} tes, {1} gagal, {2} galat" -f $unit.Tests, $unit.Failures, $unit.Errors)
if ($instr) {
    Write-Host ("Instrumented (AVD): {0} tes, {1} gagal, {2} galat (perangkat {3})" -f $instr.Tests, $instr.Failures, $instr.Errors, $serial)
}
Write-Host "Hasil XML      : app\build\test-results\testDebugUnitTest, app\build\outputs\androidTest-results\connected\debug"

$failed = ($gradleExit -ne 0) -or ($unit.Failures + $unit.Errors -gt 0) -or ($instr -and ($instr.Failures + $instr.Errors -gt 0))
$noTests = ($unit.Tests -eq 0) -or ($instr -and $instr.Tests -eq 0)
if ($failed) {
    Write-Host "FAIL: ada tes yang gagal. Lihat output Gradle di atas, lalu XML di folder hasil." -ForegroundColor Red
    exit 1
}
if ($noTests) {
    Write-Host "FAIL: tidak ada tes yang dijalankan. Periksa -Filter atau nama kelas." -ForegroundColor Red
    exit 1
}
Write-Host "PASS: semua tes lulus$(if ($serial) { " di AVD $serial" })." -ForegroundColor Green
exit 0
