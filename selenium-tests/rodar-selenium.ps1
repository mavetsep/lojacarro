# Sobe um ambiente isolado (backend com H2 em memoria + frontend em outra porta), roda os testes Selenium e derruba tudo.
# Nao toca no MySQL real, no uploads real nem nas portas 8080 / 5173.
#
# Uso (a partir da pasta selenium-tests ou da raiz):
#   .\selenium-tests\rodar-selenium.ps1                       # headless
#   .\selenium-tests\rodar-selenium.ps1 -Visivel              # mostra o navegador
#   .\selenium-tests\rodar-selenium.ps1 -Navegador edge       # chrome | edge | firefox
#   .\selenium-tests\rodar-selenium.ps1 -Teste TestDriveTest  # roda so uma classe
#   .\selenium-tests\rodar-selenium.ps1 -Teste "TestDriveTest#clienteAgendaTestDrive"  # so um metodo
#   .\selenium-tests\rodar-selenium.ps1 -SoAmbiente            # so sobe o ambiente (para rodar pelo IntelliJ)
param(
    [switch]$Visivel,
    [switch]$SoAmbiente,
    [string]$Navegador = "",
    [string]$Teste = ""
)

$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $PSScriptRoot
$pastaSelenium = Join-Path $raiz "selenium-tests"
$ambiente = Join-Path $pastaSelenium "target\ambiente"
New-Item -ItemType Directory -Force $ambiente | Out-Null

$portaApi = 8085
$portaFront = 5174
$adminEmail = "admin-selenium@teste.local"
$adminSenha = "SenhaAdmin123"

foreach ($p in @($portaApi, $portaFront)) {
    if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) {
        throw "A porta $p ja esta em uso. Feche o que esta nela e tente de novo."
    }
}

$uploads = Join-Path $ambiente "uploads"
if (Test-Path $uploads) { Remove-Item -Recurse -Force $uploads }
New-Item -ItemType Directory -Force $uploads | Out-Null

# Ambiente isolado: banco em memoria, segredo aleatorio, uploads temporarios, sem RabbitMQ.
$segredo = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 48 | ForEach-Object { [char]$_ })
$env:DB_URL = "jdbc:h2:mem:selenium;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=15000"
$env:DB_USERNAME = "sa"
$env:DB_PASSWORD = ""
$env:JWT_SECRET = $segredo
$env:SERVER_PORT = "$portaApi"
$env:UPLOADS_DIR = $uploads
$env:ADMIN_NAME = "Admin Selenium"
$env:ADMIN_EMAIL = $adminEmail
$env:ADMIN_PASSWORD = $adminSenha
$env:SPRING_RABBITMQ_LISTENER_SIMPLE_AUTO_STARTUP = "false"
$env:SPRING_RABBITMQ_LISTENER_DIRECT_AUTO_STARTUP = "false"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5174,http://127.0.0.1:5174"   # origem do frontend de teste (o navegador envia Origin nos POST)
$env:API_URL = "http://localhost:$portaApi"

$processos = @()
try {
    Write-Host "Subindo o backend (porta $portaApi, H2 em memoria)..."
    $processos += Start-Process -FilePath "cmd.exe" -PassThru -WindowStyle Hidden `
        -WorkingDirectory (Join-Path $raiz "carros-api") `
        -ArgumentList "/c", ".\mvnw.cmd -B spring-boot:run -Dspring-boot.run.useTestClasspath=true > `"$ambiente\backend.log`" 2>&1"

    Write-Host "Subindo o frontend (porta $portaFront)..."
    $processos += Start-Process -FilePath "cmd.exe" -PassThru -WindowStyle Hidden `
        -WorkingDirectory (Join-Path $raiz "frontend") `
        -ArgumentList "/c", "npm run dev -- --port $portaFront --strictPort > `"$ambiente\frontend.log`" 2>&1"

    $limite = (Get-Date).AddMinutes(4)
    foreach ($alvo in @("http://localhost:$portaApi/carros", "http://localhost:$portaFront/")) {
        while ($true) {
            try { Invoke-WebRequest -UseBasicParsing -Uri $alvo -TimeoutSec 3 | Out-Null; break } catch {}
            if ((Get-Date) -gt $limite) { throw "Tempo esgotado esperando $alvo. Veja os logs em $ambiente" }
            Start-Sleep -Seconds 2
        }
        Write-Host "Pronto: $alvo"
    }

    if ($SoAmbiente) {
        Write-Host "Ambiente no ar (API 8085, tela 5174). Rode os testes pelo IntelliJ; ENTER aqui encerra tudo."
        Read-Host | Out-Null
        $codigo = 0
        return
    }

    $args = @("-B", "-f", (Join-Path $pastaSelenium "pom.xml"), "test",
        "-Dfrontend.url=http://localhost:$portaFront", "-Dapi.url=http://localhost:$portaApi",
        "-Dadmin.email=$adminEmail", "-Dadmin.senha=$adminSenha", "-Dheadless=$(-not $Visivel)")
    if ($Navegador) { $args += "-Dnavegador=$Navegador" }
    if ($Teste) { $args += "-Dtest=$Teste" }
    & (Join-Path $raiz "carros-api\mvnw.cmd") @args
    $codigo = $LASTEXITCODE
}
finally {
    Write-Host "Encerrando backend e frontend..."
    foreach ($p in $processos) {
        if ($p -and -not $p.HasExited) { & taskkill.exe /T /F /PID $p.Id | Out-Null }
    }
}
exit $codigo
