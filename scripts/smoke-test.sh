#!/usr/bin/env bash
# End-to-end check through the gateway. Usage: scripts/smoke-test.sh [http://localhost:8080]
BASE="${1:-http://localhost:8080}"
U="smoke$RANDOM"
pass=0; fail=0
check() { if [ "$2" = "$3" ]; then echo "PASS  $1"; pass=$((pass+1)); else echo "FAIL  $1 (expected $3, got $2)"; fail=$((fail+1)); fi; }
code() { curl -s -o /dev/null -w "%{http_code}" "$@"; }

check "gateway health"              "$(code $BASE/gateway/health)" 200
check "public stocks"               "$(code $BASE/api/stocks)" 200
check "portfolio needs login"       "$(code $BASE/api/me/portfolio)" 401
check "internal endpoints blocked"  "$(code $BASE/internal/quotes)" 404
REG=$(curl -s -X POST $BASE/api/auth/register -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"Passw0rd123\",\"name\":\"Smoke\"}")
TOKEN=$(echo "$REG" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
check "register returns a token"    "$([ -n "$TOKEN" ] && echo yes || echo no)" yes
AUTH="Authorization: Bearer $TOKEN"
check "weak password rejected"      "$(code -X POST $BASE/api/auth/register -H 'Content-Type: application/json' -d '{"username":"x1234","password":"short"}')" 400
check "bad login rejected"          "$(code -X POST $BASE/api/auth/login -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"wrong\"}")" 401
check "forged token rejected"       "$(code $BASE/api/me/portfolio -H 'Authorization: Bearer abc.def.ghi')" 401
check "portfolio with token"        "$(code $BASE/api/me/portfolio -H "$AUTH")" 200
check "buy TCS"                     "$(code -X POST $BASE/api/me/buy -H "$AUTH" -H 'Content-Type: application/json' -d '{"symbol":"TCS","quantity":3}')" 200
check "buy HDFCBANK"                "$(code -X POST $BASE/api/me/buy -H "$AUTH" -H 'Content-Type: application/json' -d '{"symbol":"HDFCBANK","quantity":5}')" 200
check "overspend rejected"          "$(code -X POST $BASE/api/me/buy -H "$AUTH" -H 'Content-Type: application/json' -d '{"symbol":"MARUTI","quantity":500}')" 400
check "sell too many rejected"      "$(code -X POST $BASE/api/me/sell -H "$AUTH" -H 'Content-Type: application/json' -d '{"symbol":"TCS","quantity":99}')" 400
check "sell 1 TCS"                  "$(code -X POST $BASE/api/me/sell -H "$AUTH" -H 'Content-Type: application/json' -d '{"symbol":"TCS","quantity":1}')" 200
check "risk analyzer"               "$(code $BASE/api/me/risk -H "$AUTH")" 200
check "stress tests"                "$(code $BASE/api/me/risk/stress -H "$AUTH")" 200
check "what-if"                     "$(code -X POST $BASE/api/me/whatif -H "$AUTH" -H 'Content-Type: application/json' -d '{"trades":[{"symbol":"ITC","side":"BUY","quantity":10}],"marketShockPct":-10}')" 200
check "analytics"                   "$(code $BASE/api/me/analytics -H "$AUTH")" 200
check "insights"                    "$(code $BASE/api/me/insights -H "$AUTH")" 200
check "admin route forbidden"       "$(code -X POST $BASE/api/admin/market/regime -H "$AUTH" -H 'Content-Type: application/json' -d '{"regime":"BEAR"}')" 403
echo; echo "passed=$pass failed=$fail"; [ $fail -eq 0 ]
