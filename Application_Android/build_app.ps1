$projectDir = "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android"
$gradlew    = Join-Path $projectDir "gradlew.bat"
$logFile    = Join-Path $projectDir "build_new.log"

Write-Host "Project: $projectDir"
Write-Host "Gradlew: $gradlew"

Set-Location $projectDir

$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName         = $gradlew
$psi.Arguments        = "assembleDebug"
$psi.WorkingDirectory = $projectDir
$psi.RedirectStandardOutput = $true
$psi.RedirectStandardError  = $true
$psi.UseShellExecute        = $false

$proc = [System.Diagnostics.Process]::Start($psi)
$stdout = $proc.StandardOutput.ReadToEnd()
$stderr = $proc.StandardError.ReadToEnd()
$proc.WaitForExit()

$combined = $stdout + $stderr
$combined | Set-Content $logFile
Write-Host "Exit code: $($proc.ExitCode)"
if ($proc.ExitCode -eq 0) {
    Write-Host "BUILD SUCCEEDED"
    "BUILD_SUCCESS" | Add-Content $logFile
} else {
    Write-Host "BUILD FAILED"
    "BUILD_FAILED" | Add-Content $logFile
}
