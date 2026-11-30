#!/usr/bin/env bash
# Local run without Docker. Needs JDK 21+ and Maven. Uses embedded H2 files under ./data.
set -e
cd "$(dirname "$0")/.."
mvn -q -DskipTests package
mkdir -p logs data
export JWT_SECRET="${JWT_SECRET:-dev-only-secret-change-me-before-deploying-0123456789}"
export INTERNAL_KEY="${INTERNAL_KEY:-dev-internal-key-change-me}"
start() { # name
  nohup java -jar "$1/target/$1-2.0.0.jar" > "logs/$1.log" 2>&1 &
  echo $! > "logs/$1.pid"
  echo "started $1 (pid $(cat logs/$1.pid))"
}
start market-service
start auth-service
sleep 6
start trading-service
start analytics-service
sleep 4
start api-gateway
echo
echo "Open http://localhost:8080   (services: 8081 auth, 8082 market, 8083 trading, 8084 analytics)"
echo "Logs in ./logs, stop with scripts/stop-all.sh"
