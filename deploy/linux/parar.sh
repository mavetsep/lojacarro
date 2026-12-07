#!/usr/bin/env bash
# Encerra SOMENTE os processos iniciados pelo iniciar.sh (pids guardados em logs/pids).
cd "$(dirname "$0")"
[ -f logs/pids ] || { echo "Nada para parar."; exit 0; }
while read -r pid; do kill "$pid" 2>/dev/null && echo "Encerrado pid $pid"; done < logs/pids
rm -f logs/pids
