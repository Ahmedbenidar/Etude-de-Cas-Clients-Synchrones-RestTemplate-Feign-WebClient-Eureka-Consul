# Genere les captures PNG reelles dans docs\ via Edge headless.
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$docs = Join-Path $root 'docs'
New-Item -ItemType Directory -Force -Path $docs | Out-Null
$edge = 'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
if (-not (Test-Path $edge)) { $edge = 'C:\Program Files\Microsoft\Edge\Application\msedge.exe' }

function Shot {
    param([string]$Url, [string]$Out, [int]$Height = 900)
    $tmp = Join-Path $env:TEMP ("shot-" + [guid]::NewGuid().ToString('N') + ".png")
    Remove-Item $tmp -ErrorAction SilentlyContinue
    $eargs = @(
        '--headless=new', '--disable-gpu', '--no-sandbox', '--hide-scrollbars',
        '--force-device-scale-factor=2', "--window-size=1400,$Height",
        '--virtual-time-budget=8000', "--screenshot=$tmp", $Url
    )
    Start-Process -FilePath $edge -ArgumentList $eargs -Wait `
        -RedirectStandardError (Join-Path $env:TEMP 'edge.err') `
        -RedirectStandardOutput (Join-Path $env:TEMP 'edge.out') | Out-Null
    if (Test-Path $tmp) {
        Move-Item -Force $tmp (Join-Path $docs $Out)
        Write-Host "OK   $Out"
    } else {
        Write-Host "ECHEC $Out"
    }
}

switch ($args[0]) {
    'eureka' {
        Shot -Url 'http://localhost:8761' -Out '01-eureka-dashboard.png' -Height 780
        Shot -Url 'http://localhost:8761/eureka/apps' -Out '02-eureka-apps-json.png' -Height 700
    }
    'endpoints' {
        Shot -Url 'http://localhost:8084/api/clients/1/car/rest' -Out '03-endpoint-rest.png' -Height 420
        Shot -Url 'http://localhost:8084/api/clients/1/car/feign' -Out '04-endpoint-feign.png' -Height 420
        Shot -Url 'http://localhost:8084/api/clients/1/car/webclient' -Out '05-endpoint-webclient.png' -Height 420
        Shot -Url 'http://localhost:8083/api/cars/byClient/1' -Out '06-service-voiture-direct.png' -Height 320
    }
    'consul' {
        Shot -Url 'http://localhost:8500/ui/dc1/services' -Out '07-consul-services.png' -Height 820
        Shot -Url 'http://localhost:8500/v1/catalog/services' -Out '08-consul-catalog-json.png' -Height 400
    }
    'consul-endpoints' {
        Shot -Url 'http://localhost:8084/api/clients/1/car/rest' -Out '09-consul-endpoint-rest.png' -Height 420
        Shot -Url 'http://localhost:8084/api/clients/1/car/feign' -Out '10-consul-endpoint-feign.png' -Height 420
        Shot -Url 'http://localhost:8084/api/clients/1/car/webclient' -Out '11-consul-endpoint-webclient.png' -Height 420
    }
    default { Write-Host 'Usage: capture_shots.ps1 eureka|endpoints|consul|consul-endpoints' }
}
