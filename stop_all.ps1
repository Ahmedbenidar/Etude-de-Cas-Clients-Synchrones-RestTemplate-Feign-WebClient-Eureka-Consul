# Arrete les processus java lances par start_all.ps1 (par PID, pas par nom).
$ports = 8761, 8083, 8084, 8500
foreach ($port in $ports) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    foreach ($c in $conns) {
        try {
            Stop-Process -Id $c.OwningProcess -Force -ErrorAction Stop
            Write-Host "Port $port : PID $($c.OwningProcess) arrete"
        } catch {
            Write-Host "Port $port : impossible d'arreter le PID $($c.OwningProcess)"
        }
    }
}
Write-Host 'Termine.'
