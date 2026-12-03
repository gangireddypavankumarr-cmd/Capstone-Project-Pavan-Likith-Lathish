$p   = "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Backend\FarmerSeedAdvisory"
$log = "$p\build_backend.log"

$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName         = "cmd.exe"
$psi.Arguments        = "/c `"$p\mvnw.cmd`" compile -q"
$psi.WorkingDirectory = $p
$psi.RedirectStandardOutput = $true
$psi.RedirectStandardError  = $true
$psi.UseShellExecute        = $false

Write-Host "Compiling backend in: $p"
$proc = [System.Diagnostics.Process]::Start($psi)
$out  = $proc.StandardOutput.ReadToEnd()
$err  = $proc.StandardError.ReadToEnd()
$proc.WaitForExit()

($out + "`n" + $err) | Set-Content $log
if ($proc.ExitCode -eq 0) {
    Write-Host "BACKEND BUILD SUCCEEDED"
    "BACKEND_BUILD_SUCCESS" | Add-Content $log
} else {
    Write-Host "BACKEND BUILD FAILED"
    "BACKEND_BUILD_FAILED (exit $($proc.ExitCode))" | Add-Content $log
}
