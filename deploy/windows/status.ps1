# Mostra o estado do LojaCarro: processos, portas, MySQL, RabbitMQ e respostas HTTP.
. (Join-Path $PSScriptRoot 'comum.ps1')
$cfg = Ler-Configuracao
$portaCarros = [int](Obter $cfg 'CARROS_PORT' '8080'); $portaLogs = [int](Obter $cfg 'LOGS_PORT' '8081'); $portaFront = [int](Obter $cfg 'FRONTEND_PORT' '8090')
function Linha($nome, $ok, $detalhe) { Write-Host ('{0,-34} {1}  {2}' -f $nome, $(if ($ok) { 'OK    ' } else { 'FALHA ' }), $detalhe) -ForegroundColor $(if ($ok) { 'Green' } else { 'Red' }) }

Write-Host '== Processos' -ForegroundColor Cyan
$lista = Ler-Processos
if ($lista.Count -eq 0) { Write-Host 'Nenhum processo registrado (rode .\iniciar.ps1).' }
foreach ($p in $lista) { Linha $p.nome (Esta-Vivo $p.pid) "pid $($p.pid), porta $($p.porta)" }

Write-Host '== Servicos externos' -ForegroundColor Cyan
$dbHost = Obter $cfg 'DB_HOST' 'localhost'; $dbPorta = [int](Obter $cfg 'DB_PORT' '3306')
$mqHost = Obter $cfg 'RABBITMQ_HOST' 'localhost'; $mqPorta = [int](Obter $cfg 'RABBITMQ_PORT' '5672')
Linha "MySQL ${dbHost}:${dbPorta}" (Testar-Tcp $dbHost $dbPorta) "banco $(Obter $cfg 'DB_NAME' 'paulo')"
Linha "RabbitMQ ${mqHost}:${mqPorta}" (Testar-Tcp $mqHost $mqPorta) "filas $(Obter $cfg 'RABBITMQ_FILA_LOGS' 'paulo.lojacarro.logs')"

Write-Host '== Respostas HTTP' -ForegroundColor Cyan
$s = Http-Status "http://localhost:$portaCarros/carros";  Linha "carros-api GET /carros" ($s -eq 200) "status $s (esperado 200)"
$s = Http-Status "http://localhost:$portaLogs/logs";      Linha "logs-api GET /logs (sem token)" ($s -eq 401) "status $s (esperado 401: so ADMIN)"
$s = Http-Status "http://localhost:$portaFront/";         Linha "frontend" ($s -eq 200) "status $s (esperado 200)"
Write-Host "Logs de execucao: $(Join-Path $Raiz 'logs')"
