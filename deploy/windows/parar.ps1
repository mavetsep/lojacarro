# Encerra SOMENTE os processos iniciados pelo iniciar.ps1 desta pasta (PIDs em dados\processos.json).
. (Join-Path $PSScriptRoot 'comum.ps1')
$lista = Ler-Processos
if ($lista.Count -eq 0) { Write-Host 'Nada para parar.'; return }
foreach ($p in $lista) {
    if (Esta-Vivo $p.pid) { Stop-Process -Id $p.pid -Force -ErrorAction SilentlyContinue; Write-Host "Encerrado: $($p.nome) (pid $($p.pid))" }
    else { Write-Host "Ja estava parado: $($p.nome)" }
}
Remove-Item $ArquivoPids -Force -ErrorAction SilentlyContinue
