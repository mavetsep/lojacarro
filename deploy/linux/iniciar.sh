#!/usr/bin/env bash
# Inicia logs-api e carros-api em segundo plano, somente com os processos do SEU usuario.
# Uso: ./iniciar.sh   (na mesma pasta de carros-api.jar, logs-api.jar e ambiente.env)
set -euo pipefail
cd "$(dirname "$0")"
[ -f ambiente.env ] || { echo "Crie o ambiente.env a partir do ambiente.exemplo.env"; exit 1; }
set -a; . ./ambiente.env; set +a
mkdir -p logs "${UPLOADS_DIR}"
command -v java >/dev/null || { echo "Java nao encontrado"; exit 1; }
java -version 2>&1 | head -1

porta_livre() { ! (ss -ltn 2>/dev/null || netstat -ltn) | grep -q ":$1 "; }
for p in "$LOGS_PORT" "$CARROS_PORT"; do porta_livre "$p" || { echo "Porta $p ocupada. Troque em ambiente.env"; exit 1; }; done
[ -f logs/pids ] && while read -r pid; do kill -0 "$pid" 2>/dev/null && { echo "Ja ha processos rodando (pid $pid). Rode ./parar.sh"; exit 1; }; done < logs/pids

nohup java -jar logs-api.jar --server.port="$LOGS_PORT" > logs/logs-api.log 2>&1 &
echo $! > logs/pids
for i in $(seq 1 60); do grep -q "Started LogsApplication" logs/logs-api.log && break; sleep 1; done
nohup java -jar carros-api.jar --server.port="$CARROS_PORT" > logs/carros-api.log 2>&1 &
echo $! >> logs/pids
for i in $(seq 1 60); do grep -q "Started CarrosApplication" logs/carros-api.log && break; sleep 1; done
echo "logs-api: porta $LOGS_PORT | carros-api: porta $CARROS_PORT"
echo "Acompanhe: tail -f logs/carros-api.log logs/logs-api.log"
