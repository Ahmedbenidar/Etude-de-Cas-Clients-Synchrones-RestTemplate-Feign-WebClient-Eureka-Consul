# Demarre la pile de services dans l'ordre : discovery -> voiture -> client.
# Usage : .\start_all.ps1 -Mode eureka|consul
param(
    [ValidateSet('eureka', 'consul')]
    [string]$Mode = 'eureka'
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$logs = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logs | Out-Null

function Wait-Port {
    param([int]$Port, [int]$TimeoutSec = 90)
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        $hit = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
        if ($hit) { return $true }
        Start-Sleep -Milliseconds 700
    }
    return $false
}

function Start-Svc {
    param([string]$Name, [string]$Jar, [int]$Port, [string[]]$ExtraArgs)
    $errPath = Join-Path $logs "$Name.err"
    $outPath = Join-Path $logs "$Name.out"
    Remove-Item $errPath, $outPath -ErrorAction SilentlyContinue

    $argList = @('-jar', $Jar)
    if ($ExtraArgs) { $argList += $ExtraArgs }

    $p = Start-Process -FilePath 'java' -ArgumentList $argList -WindowStyle Hidden `
        -RedirectStandardError $errPath -RedirectStandardOutput $outPath -PassThru
    Write-Host "[$Name] PID $($p.Id) en cours de demarrage sur le port $Port..." -NoNewline
    if (Wait-Port -Port $Port) {
        Write-Host " OK"
        return $p
    }
    Write-Host " ECHEC"
    if (Test-Path $errPath) { Get-Content $errPath -Tail 25 }
    throw "Le service $Name n'a pas ouvert le port $Port."
}

if ($Mode -eq 'eureka') {
    Write-Host '=== Mode EUREKA ==='
    Start-Svc -Name 'eureka-server' -Jar (Join-Path $root 'eureka-server\target\eureka-server-1.0.0.jar') -Port 8761 | Out-Null
    Start-Sleep -Seconds 5
    Start-Svc -Name 'service-voiture' -Jar (Join-Path $root 'service-voiture\target\service-voiture-1.0.0.jar') -Port 8083 | Out-Null
    Start-Svc -Name 'service-client' -Jar (Join-Path $root 'service-client\target\service-client-1.0.0.jar') -Port 8084 | Out-Null
    Write-Host 'Eureka UI     : http://localhost:8761'
} else {
    Write-Host '=== Mode CONSUL ==='
    Start-Svc -Name 'service-voiture' -Jar (Join-Path $root 'service-voiture\target\service-voiture-1.0.0.jar') -Port 8083 -ExtraArgs @('--spring.profiles.active=consul') | Out-Null
    Start-Svc -Name 'service-client' -Jar (Join-Path $root 'service-client\target\service-client-1.0.0.jar') -Port 8084 -ExtraArgs @('--spring.profiles.active=consul') | Out-Null
    Write-Host 'Consul UI     : http://localhost:8500'
}

Write-Host ''
Write-Host 'Voiture  : http://localhost:8083/api/cars/byClient/1'
Write-Host 'Client   : http://localhost:8084/api/clients/1/car/{rest|feign|webclient}'
