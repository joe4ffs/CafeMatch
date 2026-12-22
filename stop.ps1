# Stops the CafeMatch servers (backend on 8080, frontend on 3000), however they were started.

foreach ($port in 8080, 3000) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if (-not $conns) {
        Write-Host "Nothing running on port $port."
        continue
    }
    foreach ($id in ($conns.OwningProcess | Sort-Object -Unique)) {
        # Stop the whole tree (the Java/Node server and the shell that launched it).
        & taskkill /PID $id /T /F | Out-Null
        Write-Host "Stopped the server on port $port."
    }
}
