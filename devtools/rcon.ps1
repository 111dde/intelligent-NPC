# Minimal Source-RCON client, dot-source this to get Connect-Rcon / Invoke-RconCommand.
# Console stdin is not forwarded to the server JVM by `gradlew runServer`, so this
# is the only way to drive a headless dev server and read back what commands said.

function Read-Exact([System.Net.Sockets.NetworkStream]$stream, [int]$count) {
    $buf = New-Object byte[] $count
    $off = 0
    while ($off -lt $count) {
        $n = $stream.Read($buf, $off, $count - $off)
        if ($n -le 0) { throw 'rcon: connection closed' }
        $off += $n
    }
    return $buf
}

function Write-RconPacket([System.Net.Sockets.NetworkStream]$stream, [int]$id, [int]$type, [string]$body) {
    $bodyBytes = [Text.Encoding]::ASCII.GetBytes($body)
    # id + type + body + two trailing nulls
    $len = 4 + 4 + $bodyBytes.Length + 2
    $buf = New-Object byte[] ($len + 4)
    [BitConverter]::GetBytes([int]$len).CopyTo($buf, 0)
    [BitConverter]::GetBytes([int]$id).CopyTo($buf, 4)
    [BitConverter]::GetBytes([int]$type).CopyTo($buf, 8)
    $bodyBytes.CopyTo($buf, 12)
    $stream.Write($buf, 0, $buf.Length)
    $stream.Flush()
}

function Read-RconPacket([System.Net.Sockets.NetworkStream]$stream) {
    $len = [BitConverter]::ToInt32((Read-Exact $stream 4), 0)
    $payload = Read-Exact $stream $len
    $bodyLen = [Math]::Max(0, $len - 4 - 4 - 2)
    [pscustomobject]@{
        Id   = [BitConverter]::ToInt32($payload, 0)
        Type = [BitConverter]::ToInt32($payload, 4)
        Body = [Text.Encoding]::ASCII.GetString($payload, 8, $bodyLen)
    }
}

function Connect-Rcon([string]$Password, [int]$Port = 25575, [int]$TimeoutMs = 120000) {
    $sw = [Diagnostics.Stopwatch]::StartNew()
    while ($sw.Elapsed.TotalMilliseconds -lt $TimeoutMs) {
        try {
            $client = New-Object System.Net.Sockets.TcpClient
            $client.Connect('127.0.0.1', $Port)
            $stream = $client.GetStream()
            $stream.ReadTimeout = 30000
            $stream.WriteTimeout = 30000

            Write-RconPacket $stream 1 3 $Password
            # The server may send an empty RESPONSE_VALUE first; skip it.
            $auth = Read-RconPacket $stream
            if ($auth.Type -eq 0 -and $auth.Id -eq -1) { $auth = Read-RconPacket $stream }
            if ($auth.Id -eq -1) { throw 'rcon: authentication failed' }
            return $client
        } catch {
            if ($client) { $client.Close() }
            Start-Sleep -Milliseconds 500
        }
    }
    throw "rcon: port $Port not reachable within $TimeoutMs ms"
}

$script:RconSeq = 2

function Invoke-RconCommand([System.Net.Sockets.TcpClient]$Client, [string]$Command) {
    $stream = $Client.GetStream()
    $script:RconSeq++
    Write-RconPacket $stream $script:RconSeq 2 $Command
    $resp = Read-RconPacket $stream
    if ($resp.Body -match '\x00') { $resp.Body = $resp.Body.Substring(0, $resp.Body.IndexOf([char]0)) }
    # Strip the section-sign colour codes the server embeds in feedback.
    return ($resp.Body -replace [char]0xA7 + '.', '').Trim()
}

function Disconnect-Rcon([System.Net.Sockets.TcpClient]$Client) {
    if ($Client) { try { $Client.Close() } catch {} }
}
