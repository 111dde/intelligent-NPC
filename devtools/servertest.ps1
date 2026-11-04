$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'D:\JDK21'
$env:PATH = "D:\JDK21\bin;$env:PATH"
$proj = 'D:\workspace\Mods'
$log  = Join-Path $proj 'servertest.log'

$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName               = Join-Path $proj 'gradlew.bat'
$psi.Arguments              = 'runServer -I init.gradle --console=plain'
$psi.WorkingDirectory       = $proj
$psi.UseShellExecute        = $false
$psi.RedirectStandardInput  = $true
$psi.RedirectStandardOutput = $true
$psi.CreateNoWindow         = $true

$p = [System.Diagnostics.Process]::Start($psi)
$sb = New-Object System.Text.StringBuilder
$sw = [Diagnostics.Stopwatch]::StartNew()
$sent = $false
$reader = $p.StandardOutput.ReadLineAsync()

while ($sw.Elapsed.TotalSeconds -lt 420) {
    if ($reader.IsCompleted) {
        $line = $reader.Result
        if ($null -eq $line) { break }
        [void]$sb.AppendLine($line)
        if ($line -match 'Done \(') {
            $sent = $true
            $p.StandardInput.WriteLine('summon ollamanpc:ai_npc 0 100 0')
            $p.StandardInput.WriteLine('data get entity @e[type=ollamanpc:ai_npc,limit=1]')
            $p.StandardInput.WriteLine('list')
            $p.StandardInput.Flush()
            Start-Sleep -Seconds 4
            $p.StandardInput.WriteLine('stop')
            $p.StandardInput.Flush()
        }
        $reader = $p.StandardOutput.ReadLineAsync()
    } else {
        Start-Sleep -Milliseconds 40
    }
    if ($p.HasExited -and $reader.IsCompleted -and $null -eq $reader.Result) { break }
}
if (-not $p.HasExited) { try { $p.Kill() } catch {} }
[IO.File]::WriteAllText($log, $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))
Write-Output "server test finished, sent-commands=$sent, log=$log"
