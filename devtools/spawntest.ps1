# Headless dedicated-server probe for the unique-companion spawn + damage rules.
#   powershell -ExecutionPolicy Bypass -File devtools\spawntest.ps1 -World spawntest -Tag run1
param(
    [string]$World = 'spawntest',
    [string]$Tag = 'run1'
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'rcon.ps1')

$env:JAVA_HOME = 'D:\JDK21'
$env:PATH = "D:\JDK21\bin;$env:PATH"
$proj = 'D:\workspace\Mods'
$rconPassword = 'ollamatest'
$rconPort = 25575
$outLog = Join-Path $proj "spawntest-$Tag.log"
$consoleLog = Join-Path $proj "spawntest-$Tag.console.txt"
$results = Join-Path $proj "spawntest-$Tag.results.txt"

# Point the server at the world under test and open RCON.
$props = Join-Path $proj 'run\server.properties'
$lines = [IO.File]::ReadAllLines($props)
$lines = $lines | ForEach-Object {
    if ($_ -match '^level-name=') { "level-name=$World" }
    elseif ($_ -match '^enable-rcon=') { 'enable-rcon=true' }
    elseif ($_ -match '^rcon\.password=') { "rcon.password=$rconPassword" }
    elseif ($_ -match '^rcon\.port=') { "rcon.port=$rconPort" }
    else { $_ }
}
[IO.File]::WriteAllLines($props, $lines)

if (Test-Path $consoleLog) { Remove-Item $consoleLog -Force }
if (Test-Path $outLog) { Remove-Item $outLog -Force }

$proc = Start-Process -FilePath (Join-Path $proj 'gradlew.bat') `
    -ArgumentList 'runServer', '--console=plain' `
    -WorkingDirectory $proj -PassThru -NoNewWindow `
    -RedirectStandardOutput $consoleLog

$script:Findings = New-Object System.Collections.Generic.List[string]
function Note([string]$text) {
    [void]$script:Findings.Add($text)
    Write-Output $text
}

# The redirect target stays open for writing, so it has to be opened shared.
function Read-Shared([string]$Path) {
    if (-not (Test-Path $Path)) { return '' }
    try {
        $fs = New-Object IO.FileStream($Path, [IO.FileMode]::Open, [IO.FileAccess]::Read, [IO.FileShare]::ReadWrite)
        $sr = New-Object IO.StreamReader($fs)
        $text = $sr.ReadToEnd()
        $sr.Close()
        return $text
    } catch {
        return ''
    }
}

# Wait for the server to finish starting.
$sw = [Diagnostics.Stopwatch]::StartNew()
$started = $false
while ($sw.Elapsed.TotalSeconds -lt 300) {
    if ((Read-Shared $consoleLog) -match 'Done \(') { $started = $true; break }
    if ($proc.HasExited) { throw "server process exited before reaching Done; see $consoleLog" }
    Start-Sleep -Milliseconds 500
}
if (-not $started) { throw "server never reached Done; see $consoleLog" }
if ($sw.Elapsed.TotalSeconds -ge 300) { throw "server never reached Done; see $consoleLog" }
Note "server up after $([int]$sw.Elapsed.TotalSeconds)s"

# The spawner decides a little after startup (it waits for chunk loading), so the
# first probe has to come after that or it races an empty world.
Start-Sleep -Seconds 30

$rcon = Connect-Rcon -Password $rconPassword -Port $rconPort

function Probe([string]$command) {
    $result = Invoke-RconCommand $rcon $command
    Note "  $command`n    -> $result"
}

Note '--- identity / count ---'
Probe 'scoreboard objectives remove npccount'
Probe 'scoreboard objectives add npccount dummy'
Probe 'scoreboard players set #total npccount 0'
Probe 'execute as @e[type=ollamanpc:ai_npc] run scoreboard players add #total npccount 1'
Probe 'scoreboard players get #total npccount'
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] Pos'
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] PersistenceRequired'
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] Health'

# 100 raw damage per hit, spaced past the 20-tick invulnerability window.
Note '--- damage floor ---'
Probe 'damage @e[type=ollamanpc:ai_npc,limit=1] 100 minecraft:generic'
Start-Sleep -Seconds 2
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] Health'
Probe 'damage @e[type=ollamanpc:ai_npc,limit=1] 100 minecraft:generic'
Start-Sleep -Seconds 2
Probe 'damage @e[type=ollamanpc:ai_npc,limit=1] 100 minecraft:generic'
Start-Sleep -Seconds 2
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] Health'
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] DeathTime'
Probe 'execute if entity @e[type=ollamanpc:ai_npc] run say STILL_ALIVE'

# Mob damage uses its own multiplier (0.4 by default), unlike the 0.15 environment one.
Note '--- mob damage multiplier ---'
Probe 'data merge entity @e[type=ollamanpc:ai_npc,limit=1] {Health:20.0f}'
Probe 'summon minecraft:pig 5 142 1'
Probe 'damage @e[type=ollamanpc:ai_npc,limit=1] 10 minecraft:mob_attack by @e[type=pig,limit=1]'
Start-Sleep -Seconds 2
Probe 'data get entity @e[type=ollamanpc:ai_npc,limit=1] Health'

Note '--- save ---'
Probe 'save-all'
Start-Sleep -Seconds 2

[IO.File]::WriteAllText($results, ($script:Findings -join "`r`n"), (New-Object System.Text.UTF8Encoding($false)))

# stop closes the connection, so it gets no reply.
Invoke-RconCommand $rcon 'stop' | Out-Null
Disconnect-Rcon $rcon

$proc | Wait-Process -Timeout 90 -ErrorAction SilentlyContinue
if (-not $proc.HasExited) { try { taskkill /F /T /PID $proc.Id 2>&1 | Out-Null } catch {} }

# The Minecraft server is a child JVM of the gradle process. Killing gradle does
# not always reap it, and a survivor keeps the world's session.lock - which makes
# the next run fail with "another program has locked part of this file".
$stray = Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -like '*fml.modFolders*' }
foreach ($p in $stray) {
    Note "reaping stray server pid $($p.ProcessId)"
    taskkill /F /T /PID $p.ProcessId 2>&1 | Out-Null
}

# Mirror the server console next to the results so failures can be diagnosed.
Copy-Item $consoleLog $outLog -Force -ErrorAction SilentlyContinue
Write-Output "world=$World tag=$Tag results=$results console=$outLog"
