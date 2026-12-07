<#
  Simula no Windows o ambiente do servidor do professor, usando os artefatos FINAIS
  (carros-api.jar, logs-api.jar e frontend.zip), sem IntelliJ e sem "npm run dev".

  Uso (PowerShell):
    .\deploy\simulacao-local.ps1 iniciar     # sobe logs-api, carros-api e o frontend
    .\deploy\simulacao-local.ps1 status      # mostra o que esta rodando
    .\deploy\simulacao-local.ps1 parar       # encerra SOMENTE os processos iniciados por este script

  Pre-requisitos locais (so nesta simulacao): MySQL do XAMPP ligado (banco "paulo", usuario "aluno")
  e RabbitMQ em localhost:5672 (usuario "aluno"). Na AWS esses dois ja existem no servidor.

  As senhas e o JWT_SECRET ficam em D:\Simulacao-LojaCarro\ambiente.local.ps1 (gerado na primeira
  execucao, fora do repositorio). Nada e gravado nas variaveis de ambiente globais do Windows.
#>
param(
    [Parameter(Position = 0)][ValidateSet('iniciar', 'status', 'parar')][string]$Acao = 'iniciar',
    [string]$Artefatos = 'D:\Entrega-Final-LojaCarro\artefatos',
    [string]$Pasta = 'D:\Simulacao-LojaCarro',
    [int]$PortaCarros = 8080,
    [int]$PortaLogs = 8081,
    [int]$PortaFrontend = 5180,
    [string]$Banco = 'paulo'
)
$ErrorActionPreference = 'Stop'
$pidArquivo = Join-Path $Pasta 'processos.json'

function Porta-Ocupada([int]$porta) {
    [bool](Get-NetTCPConnection -State Listen -LocalPort $porta -ErrorAction SilentlyContinue)
}
function Esperar-Porta([int]$porta, [int]$segundos, [string]$nome) {
    for ($i = 0; $i -lt $segundos; $i++) {
        if (Porta-Ocupada $porta) { return }
        Start-Sleep 1
    }
    throw "$nome nao respondeu na porta $porta em $segundos s. Veja os logs em $Pasta\logs"
}
function Testar-Tcp([string]$servidor, [int]$porta) {
    try { $c = New-Object Net.Sockets.TcpClient; $c.Connect($servidor, $porta); $c.Close(); $true } catch { $false }
}

if ($Acao -eq 'status') {
    if (-not (Test-Path $pidArquivo)) { 'Nenhum processo registrado.'; return }
    foreach ($p in (Get-Content $pidArquivo -Raw | ConvertFrom-Json)) {
        $vivo = Get-Process -Id $p.pid -ErrorAction SilentlyContinue
        '{0,-10} pid {1,-6} porta {2,-5} {3}' -f $p.nome, $p.pid, $p.porta, ($(if ($vivo) { 'rodando' } else { 'parado' }))
    }
    return
}

if ($Acao -eq 'parar') {
    if (-not (Test-Path $pidArquivo)) { 'Nada para parar.'; return }
    foreach ($p in (Get-Content $pidArquivo -Raw | ConvertFrom-Json)) {
        if (Get-Process -Id $p.pid -ErrorAction SilentlyContinue) {
            Stop-Process -Id $p.pid -Force
            "Encerrado: $($p.nome) (pid $($p.pid))"
        }
    }
    Remove-Item $pidArquivo -Force
    return
}

# ---------------- iniciar ----------------
Write-Host '== Verificando dependencias' -ForegroundColor Cyan
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java nao encontrado no PATH.' }
$versaoJava = (& cmd /c 'java -version 2>&1' | Select-Object -First 1)
Write-Host "Java: $versaoJava (os JARs exigem Java 17 ou superior)"
foreach ($arq in 'carros-api.jar', 'logs-api.jar', 'frontend.zip') {
    if (-not (Test-Path (Join-Path $Artefatos $arq))) { throw "Artefato nao encontrado: $Artefatos\$arq" }
}
if (-not (Testar-Tcp 'localhost' 3306)) { throw 'MySQL nao responde em localhost:3306. Inicie o MySQL no XAMPP.' }
if (-not (Testar-Tcp 'localhost' 5672)) { throw 'RabbitMQ nao responde em localhost:5672. Inicie o RabbitMQ local.' }
foreach ($porta in $PortaCarros, $PortaLogs, $PortaFrontend) {
    if (Porta-Ocupada $porta) { throw "A porta $porta ja esta em uso por outro processo. Use -PortaCarros/-PortaLogs/-PortaFrontend para trocar." }
}
if ((Test-Path $pidArquivo) -and ((Get-Content $pidArquivo -Raw | ConvertFrom-Json) | Where-Object { Get-Process -Id $_.pid -ErrorAction SilentlyContinue })) {
    throw 'Ja existe uma simulacao em andamento. Rode "parar" antes.'
}

foreach ($d in 'jars', 'uploads', 'logs', 'frontend') { New-Item -ItemType Directory -Force (Join-Path $Pasta $d) | Out-Null }

# Segredos locais: criados uma vez, fora do Git.
$ambiente = Join-Path $Pasta 'ambiente.local.ps1'
if (-not (Test-Path $ambiente)) {
    $bytes = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $jwt = [Convert]::ToBase64String($bytes)
    $senhaAdm = 'Adm' + [Convert]::ToBase64String($bytes[0..8]).Replace('+', 'a').Replace('/', 'b').Replace('=', '') + '9'
    @"
`$env:JWT_SECRET = '$jwt'
`$env:ADMIN_NAME = 'Paulo'
`$env:ADMIN_EMAIL = 'paulo@lojacarro.com'
`$env:ADMIN_PASSWORD = '$senhaAdm'
"@ | Set-Content $ambiente -Encoding UTF8
    Write-Host "Segredos locais criados em $ambiente" -ForegroundColor Yellow
}
. $ambiente

# Mesmas variaveis que serao usadas na AWS (somente neste processo).
$env:DB_URL = "jdbc:mysql://localhost:3306/$Banco"
$env:DB_USERNAME = 'aluno'; $env:DB_PASSWORD = '12345'
$env:RABBITMQ_HOST = 'localhost'; $env:RABBITMQ_PORT = '5672'
$env:RABBITMQ_USERNAME = 'aluno'; $env:RABBITMQ_PASSWORD = '12345'
$env:RABBITMQ_FILA_LOGS = 'paulo.lojacarro.logs'; $env:RABBITMQ_FILA_ADM = 'paulo.lojacarro.adm'
$env:UPLOADS_DIR = (Join-Path $Pasta 'uploads').Replace('\', '/')
$env:CORS_ALLOWED_ORIGINS = "http://127.0.0.1:$PortaFrontend,http://localhost:$PortaFrontend"

Copy-Item (Join-Path $Artefatos 'carros-api.jar') (Join-Path $Pasta 'jars') -Force
Copy-Item (Join-Path $Artefatos 'logs-api.jar') (Join-Path $Pasta 'jars') -Force
Remove-Item (Join-Path $Pasta 'frontend\*') -Recurse -Force -ErrorAction SilentlyContinue
Expand-Archive (Join-Path $Artefatos 'frontend.zip') (Join-Path $Pasta 'frontend') -Force
# Endereco publico das APIs (o navegador acessa por aqui). Na AWS, troque pelo IP/dominio do servidor.
@"
window.LOJACARRO_CONFIG = {
  API_URL: "http://127.0.0.1:$PortaCarros",
  LOGS_URL: "http://127.0.0.1:$PortaLogs"
}
"@ | Set-Content (Join-Path $Pasta 'frontend\config.js') -Encoding UTF8

$registro = @()
function Iniciar-Processo($nome, $arquivo, $argumentos, $porta, $log) {
    $p = Start-Process -FilePath $arquivo -ArgumentList $argumentos -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $Pasta "logs\$log.out.log") -RedirectStandardError (Join-Path $Pasta "logs\$log.err.log")
    $script:registro += [pscustomobject]@{ nome = $nome; pid = $p.Id; porta = $porta }
    ConvertTo-Json -InputObject @($script:registro) | Set-Content $pidArquivo
}

Write-Host '== Iniciando logs-api' -ForegroundColor Cyan
Iniciar-Processo 'logs-api' 'java' @('-jar', (Join-Path $Pasta 'jars\logs-api.jar'), "--server.port=$PortaLogs") $PortaLogs 'logs-api'
Esperar-Porta $PortaLogs 90 'logs-api'
Write-Host '== Iniciando carros-api' -ForegroundColor Cyan
Iniciar-Processo 'carros-api' 'java' @('-jar', (Join-Path $Pasta 'jars\carros-api.jar'), "--server.port=$PortaCarros") $PortaCarros 'carros-api'
Esperar-Porta $PortaCarros 90 'carros-api'
Write-Host '== Publicando o frontend (servidor estatico)' -ForegroundColor Cyan
Iniciar-Processo 'frontend' 'python' @('-m', 'http.server', "$PortaFrontend", '--bind', '127.0.0.1', '--directory', (Join-Path $Pasta 'frontend')) $PortaFrontend 'frontend'
Esperar-Porta $PortaFrontend 20 'frontend'

Write-Host ''
Write-Host "Frontend : http://127.0.0.1:$PortaFrontend" -ForegroundColor Green
Write-Host "carros-api: http://127.0.0.1:$PortaCarros  (Swagger: /swagger-ui/index.html)" -ForegroundColor Green
Write-Host "logs-api : http://127.0.0.1:$PortaLogs/logs (somente ADMIN)" -ForegroundColor Green
Write-Host "RabbitMQ painel (local): http://127.0.0.1:15672" -ForegroundColor Green
Write-Host "Administrador: $env:ADMIN_EMAIL  (senha em $ambiente)" -ForegroundColor Green
Write-Host "Logs de execucao: $Pasta\logs   |   Para encerrar: .\deploy\simulacao-local.ps1 parar"
