<#
  Inicia o LojaCarro no Windows: logs-api, carros-api e o frontend (servidor estatico).
  Use na pasta onde estao carros-api.jar, logs-api.jar, frontend.zip e configuracao.env:
      powershell -ExecutionPolicy Bypass -File .\iniciar.ps1
  Nao cria conteineres, nao instala nada e nao altera usuarios nem bancos do MySQL/RabbitMQ.
  -SemVerificarRede : nao testa se MySQL/RabbitMQ respondem antes de iniciar.
#>
param([switch]$SemVerificarRede)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'comum.ps1')

function Falhar($mensagem) { Write-Host "ERRO: $mensagem" -ForegroundColor Red; exit 1 }
try {
    $cfg = Ler-Configuracao
    Write-Host '== Verificando o ambiente' -ForegroundColor Cyan
    $java = Localizar-Java $cfg
    Write-Host "Java: $($java.Texto)"
    foreach ($arq in 'carros-api.jar', 'logs-api.jar', 'frontend.zip') {
        if (-not (Test-Path (Join-Path $Raiz $arq))) { Falhar "Arquivo nao encontrado na pasta: $arq" }
    }

    $portaCarros = [int](Obter $cfg 'CARROS_PORT' '8080'); $portaLogs = [int](Obter $cfg 'LOGS_PORT' '8081')
    $portaFront = [int](Obter $cfg 'FRONTEND_PORT' '8090')
    foreach ($p in $portaCarros, $portaLogs, $portaFront) {
        if (Porta-Ocupada $p) { Falhar "A porta $p ja esta em uso. Mude CARROS_PORT, LOGS_PORT ou FRONTEND_PORT em configuracao.env (e os enderecos FRONTEND_*_URL)." }
    }
    if ((Obter $cfg 'FRONTEND_ESCUTA' 'local') -eq 'todos') {
        $admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
        if (-not $admin) { Falhar 'FRONTEND_ESCUTA=todos exige abrir o PowerShell como administrador (o Windows nao deixa um usuario comum abrir o site para a rede). Abra como administrador ou use FRONTEND_ESCUTA=local.' }
    }
    if (Ler-Processos | Where-Object { Esta-Vivo $_.pid }) { Falhar 'O LojaCarro ja esta em execucao. Rode .\parar.ps1 antes.' }

    # Segredo do JWT: se estiver vazio, e gerado uma vez e gravado no arquivo de configuracao.
    $jwt = Obter $cfg 'JWT_SECRET'
    if ($jwt -eq '') {
        $b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
        $jwt = [Convert]::ToBase64String($b)
        $texto = [IO.File]::ReadAllText($ArquivoConfig)
        if ($texto -match '(?m)^JWT_SECRET=.*$') { $texto = [regex]::Replace($texto, '(?m)^JWT_SECRET=.*$', ('JWT_SECRET=' + $jwt)) } else { $texto += "`r`nJWT_SECRET=$jwt`r`n" }
        [IO.File]::WriteAllText($ArquivoConfig, $texto, (New-Object Text.UTF8Encoding $false))
        $cfg['JWT_SECRET'] = $jwt
        Write-Host 'JWT_SECRET estava vazio: foi gerado e gravado em configuracao.env.' -ForegroundColor Yellow
    }
    if ($jwt.Length -lt 32) { Falhar 'JWT_SECRET precisa ter pelo menos 32 caracteres.' }
    if ((Obter $cfg 'ADMIN_EMAIL') -ne '' -and (Obter $cfg 'ADMIN_PASSWORD') -eq '') { Falhar 'Preencha ADMIN_PASSWORD (ou deixe ADMIN_EMAIL vazio para nao criar administrador).' }

    $dbHost = Obter $cfg 'DB_HOST' 'localhost'; $dbPorta = [int](Obter $cfg 'DB_PORT' '3306')
    $mqHost = Obter $cfg 'RABBITMQ_HOST' 'localhost'; $mqPorta = [int](Obter $cfg 'RABBITMQ_PORT' '5672')
    if (-not $SemVerificarRede) {
        if (-not (Testar-Tcp $dbHost $dbPorta)) { Falhar "O MySQL nao responde em ${dbHost}:${dbPorta}. Confira DB_HOST e DB_PORT em configuracao.env e se o MySQL esta ligado." }
        if (-not (Testar-Tcp $mqHost $mqPorta)) { Falhar "O RabbitMQ nao responde em ${mqHost}:${mqPorta}. Confira RABBITMQ_HOST e RABBITMQ_PORT em configuracao.env e se o RabbitMQ esta ligado." }
        Write-Host "MySQL ${dbHost}:${dbPorta} e RabbitMQ ${mqHost}:${mqPorta} respondem."
    }

    # Pastas de trabalho (relativas a esta pasta)
    foreach ($d in 'dados', 'logs') { New-Item -ItemType Directory -Force (Join-Path $Raiz $d) | Out-Null }
    $uploads = Obter $cfg 'UPLOADS_DIR' '.\dados\fotos'
    if (-not [IO.Path]::IsPathRooted($uploads)) { $uploads = Join-Path $Raiz $uploads }
    New-Item -ItemType Directory -Force $uploads | Out-Null
    $cfg['UPLOADS_DIR'] = $uploads.Replace('\', '/')

    # Frontend: extrai o ZIP e grava o config.js com os enderecos que o NAVEGADOR usa para chegar nas APIs.
    $pastaFront = Join-Path $Raiz 'frontend'
    New-Item -ItemType Directory -Force $pastaFront | Out-Null
    Expand-Archive -Path (Join-Path $Raiz 'frontend.zip') -DestinationPath $pastaFront -Force
    $urlApi = (Obter $cfg 'FRONTEND_API_URL' "http://localhost:$portaCarros").TrimEnd('/')
    $urlLogs = (Obter $cfg 'FRONTEND_LOGS_URL' "http://localhost:$portaLogs").TrimEnd('/')
    $conteudo = "window.LOJACARRO_CONFIG = {`r`n  API_URL: `"$urlApi`",`r`n  LOGS_URL: `"$urlLogs`"`r`n}`r`n"
    [IO.File]::WriteAllText((Join-Path $pastaFront 'config.js'), $conteudo, (New-Object Text.UTF8Encoding $false))

    # Variaveis de ambiente lidas pelos JARs (valem so para os processos filhos deste script).
    # Chaves vazias nao sao exportadas (e eliminam um valor herdado), para valer o padrao interno do JAR.
    foreach ($k in $cfg.Keys) {
        if ($cfg[$k] -ne '') { Set-Item -Path "Env:$k" -Value $cfg[$k] } else { Remove-Item -Path "Env:$k" -ErrorAction SilentlyContinue }
    }
    $env:SPRING_RABBITMQ_LISTENER_SIMPLE_AUTO_STARTUP = 'true'; $env:SPRING_RABBITMQ_LISTENER_DIRECT_AUTO_STARTUP = 'true'
    if (-not $cfg.Contains('CORS_ALLOWED_ORIGINS') -or $cfg['CORS_ALLOWED_ORIGINS'] -eq '') {
        $env:CORS_ALLOWED_ORIGINS = "http://localhost:$portaFront,http://127.0.0.1:$portaFront"
    }

    $registro = @()
    function Iniciar([string]$nome, [string]$arquivo, $argumentos, [int]$porta, [string]$log) {
        $p = Start-Process -FilePath $arquivo -ArgumentList $argumentos -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput (Join-Path $Raiz "logs\$log.log") -RedirectStandardError (Join-Path $Raiz "logs\$log.erro.log")
        $script:registro += [pscustomobject]@{ nome = $nome; pid = $p.Id; porta = $porta }
        ConvertTo-Json -InputObject @($script:registro) | Set-Content $ArquivoPids -Encoding UTF8
        for ($i = 0; $i -lt 120; $i++) {
            if ($p.HasExited) {
                Write-Host "--- ultimas linhas de logs\$log.log ---" -ForegroundColor Yellow
                Get-Content (Join-Path $Raiz "logs\$log.log") -Tail 15 -ErrorAction SilentlyContinue
                Get-Content (Join-Path $Raiz "logs\$log.erro.log") -Tail 5 -ErrorAction SilentlyContinue
                throw "$nome encerrou ao iniciar. Veja o log acima e a secao 'Problemas comuns' do LEIA-ME.txt."
            }
            if (Porta-Ocupada $porta) { return }
            Start-Sleep 1
        }
        throw "$nome nao abriu a porta $porta em 120 segundos. Veja logs\$log.log."
    }

    Write-Host '== Iniciando logs-api' -ForegroundColor Cyan
    $env:SERVER_PORT = "$portaLogs"
    Iniciar 'logs-api' $java.Exe @('-jar', (Join-Path $Raiz 'logs-api.jar')) $portaLogs 'logs-api'
    Write-Host '== Iniciando carros-api' -ForegroundColor Cyan
    $env:SERVER_PORT = "$portaCarros"
    Iniciar 'carros-api' $java.Exe @('-jar', (Join-Path $Raiz 'carros-api.jar')) $portaCarros 'carros-api'
    Write-Host '== Iniciando o frontend' -ForegroundColor Cyan
    $escuta = Obter $cfg 'FRONTEND_ESCUTA' 'local'
    Iniciar 'frontend' 'powershell.exe' @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', (Join-Path $Raiz 'servidor-frontend.ps1'), '-Pasta', $pastaFront, '-Porta', $portaFront, '-Escuta', $escuta) $portaFront 'frontend'

    Write-Host ''
    Write-Host "Frontend  : http://localhost:$portaFront" -ForegroundColor Green
    Write-Host "carros-api: http://localhost:$portaCarros   (Swagger: /swagger-ui/index.html)" -ForegroundColor Green
    Write-Host "logs-api  : http://localhost:$portaLogs/logs   (somente administrador)" -ForegroundColor Green
    Write-Host "O navegador usa: API $urlApi | LOGS $urlLogs  (config.js)"
    if ((Obter $cfg 'ADMIN_EMAIL') -ne '') { Write-Host "Administrador: $(Obter $cfg 'ADMIN_EMAIL')" }
    Write-Host 'Para ver o estado: .\status.ps1   |   Para encerrar: .\parar.ps1'
}
catch {
    Write-Host "ERRO: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host 'Encerrando o que ja tinha sido iniciado...' -ForegroundColor Yellow
    & (Join-Path $PSScriptRoot 'parar.ps1')
    exit 1
}
