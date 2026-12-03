$p   = "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android"
$log = "$p\build_new.log"

$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName         = "cmd.exe"
$psi.Arguments        = "/c `"$p\gradlew.bat`" assembleDebug"
$psi.WorkingDirectory = $p
$psi.RedirectStandardOutput = $true
$psi.RedirectStandardError  = $true
$psi.UseShellExecute        = $false

Write-Host "Starting build in: $p"
$proc = [System.Diagnostics.Process]::Start($psi)
$out  = $proc.StandardOutput.ReadToEnd()
$err  = $proc.StandardError.ReadToEnd()
$proc.WaitForExit()

($out + "`n" + $err) | Set-Content $log

if ($proc.ExitCode -eq 0) {
    "BUILD_SUCCESS" | Add-Content $log
    Write-Host "BUILD SUCCEEDED"
} else {
    "BUILD_FAILED (exit $($proc.ExitCode))" | Add-Content $log
    Write-Host "BUILD FAILED"
}
