# TradeNest v2 - virtual trading platform as microservices

A Zerodha-style trading simulator (virtual money, simulated market) split into independent Spring Boot services.

```
                      Browser (static UI served by the gateway)
                                     |
                           api-gateway  :8080   JWT check, routing, rate limit, security headers
        +-------------+--------------+---------------+------------------+
        |             |              |               |
  auth-service   market-service  trading-service  analytics-service
     :8081          :8082           :8083            :8084
   users, JWT    price engine,   cash, holdings,   risk analyzer, what-if,
   rate limit    news, admin     orders, equity    trading analytics (no DB)
   [authdb]      [marketdb]      [tradingdb]
                       ^              |   ^             |
                       +-- quotes ----+   +-- portfolio/orders/equity (internal, X-Internal-Key)
```

| Service | Port | Owns | Calls |
|---|---|---|---|
| api-gateway | 8080 | frontend, routing, edge JWT validation, `/gateway/health` | all |
| auth-service | 8081 | users, BCrypt passwords, JWT issuing, login throttling | - |
| market-service | 8082 | stocks, simulated price engine, news, admin shocks | - |
| trading-service | 8083 | cash wallet, holdings, orders, brokerage, equity snapshots | market |
| analytics-service | 8084 | Risk Analyzer, What-If Simulator, Trading Analytics, insights | trading, market |

Every service has its own database (H2 files locally, PostgreSQL in Docker). Services never read each other's tables.

## Features

**Simulated market engine** (market-service): correlated geometric Brownian motion (market factor + sector factor + stock noise), regime switching (normal / bull / bear / volatile), random news that shocks a sector or the whole market, price history, an equal-weighted TradeNest index. Admins can inject events and force regimes.

**Portfolio Risk Analyzer**: annual volatility, 1-day VaR (95/99%), expected shortfall, beta, diversification ratio, effective number of bets, per-position risk contribution, sector exposure, risk score with warnings, a correlated Monte Carlo fan chart (up to 5,000 paths) and 8 preset stress tests. The analyzer assumes the same factor model the engine generates, so the numbers are internally consistent.

**What-If Simulator**: try hypothetical buys/sells (with brokerage and cash checks, sells can fund buys) and/or market and sector shocks on a *copy* of your portfolio, and compare risk before vs after using the same random seed. Nothing is executed or stored.

**Trading Analytics**: realized/unrealized P&L, win rate, profit factor, payoff ratio, expectancy, best/worst trade, max drawdown from the equity curve, fees paid, per-stock results, and coaching notes (e.g. "you win often but losses are bigger than wins").

**Security**: stateless JWT (HS256) verified at the gateway *and* again in every service; user id always comes from the token, never the URL (no cross-user access); roles (`USER`, `ADMIN`) with admin routes enforced; `/internal/**` needs a shared key and is not routable through the gateway; BCrypt; password rules; per-user and per-IP login throttling; pessimistic row lock on the cash wallet so double-clicks cannot overspend; request size limits; CSP and other security headers; generic error messages.

## Run locally (no Docker)

Needs JDK 21+ and Maven.

```bash
scripts/start-all.sh          # macOS / Linux / Git Bash
scripts\start-all.ps1         # Windows PowerShell
```

Open http://localhost:8080, register, and trade. Stop with `scripts/stop-all.sh` / `scripts\stop-all.ps1`.

Optional environment variables before starting: `ADMIN_USERNAME` + `ADMIN_PASSWORD` (creates an admin, enabling the Admin tab), `SEED_DEMO=true` (creates `demo` / `Demo@1234`).

Verify end to end: `scripts/smoke-test.sh` (20 checks through the gateway).

## Run with Docker (PostgreSQL)

```bash
cp .env.example .env          # set JWT_SECRET, INTERNAL_KEY, POSTGRES_PASSWORD
docker compose up --build
```

Then open http://localhost:8080. Direct service ports 8081-8084 are published for learning; remove those `ports:` lines for a real deployment so only the gateway is public. One `Dockerfile` builds any service: `docker build --build-arg MODULE=auth-service -t tradenest-auth .`

To deploy on a VPS, run the same compose file behind a TLS reverse proxy (Caddy/nginx) that forwards to port 8080. On PaaS hosts (Render, Railway, Fly.io) deploy each module as its own service from the same Dockerfile and set the `*_URL`, `JWT_SECRET`, `INTERNAL_KEY` and `DB_*` variables.

## Main API (all through the gateway)

| Method & path | Auth | Service |
|---|---|---|
| POST `/api/auth/register`, `/api/auth/login` | public | auth |
| GET `/api/me` | user | auth |
| GET `/api/stocks`, `/api/stocks/{symbol}`, `/api/stocks/{symbol}/history` | public | market |
| GET `/api/market/status`, `/api/market/index`, `/api/market/events` | public | market |
| POST `/api/admin/market/event`, `/api/admin/market/regime` | ADMIN | market |
| GET `/api/me/portfolio`, `/api/me/orders` | user | trading |
| POST `/api/me/buy`, `/api/me/sell` | user | trading |
| GET `/api/me/risk?horizon=21&paths=3000`, `/api/me/risk/stress` | user | analytics |
| POST `/api/me/whatif` | user | analytics |
| GET `/api/me/analytics?days=7`, `/api/me/insights` | user | analytics |
| GET `/gateway/health` | public | gateway |

Breaking change from v1: `/api/users/{id}/...` is gone. Endpoints now use the authenticated user (`/api/me/...`), which removes a whole class of authorization bugs.

## Configuration

| Variable | Default | Notes |
|---|---|---|
| `JWT_SECRET` | dev value (warns at startup) | >= 32 chars, same in every service |
| `INTERNAL_KEY` | dev value | service-to-service key |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | H2 file under `./data` | PostgreSQL URL in Docker |
| `MARKET_TICK_MS` / `MARKET_SIM_MINUTES` | 3000 / 3 | one tick = N simulated market minutes |
| `JWT_EXPIRY_MINUTES` | 120 | |

## Honest limitations / next steps

- This is an educational simulator: prices are model-generated, VaR/Monte Carlo rest on stated normality and factor assumptions, and nothing here is investment advice.
- Statutory charges (STT, GST, stamp duty) are not modelled; brokerage is 0.03% capped at 20 rupees.
- The JWT lives in `localStorage` (mitigated by a strict CSP). For production consider httpOnly cookies, refresh tokens and token revocation.
- Service-to-service calls use a shared key over plain HTTP: put services on a private network, or move to mTLS / signed service tokens.
- Natural next features: limit/stop-loss orders, watchlists, WebSocket price streaming, circuit breakers (Resilience4j) between services, Flyway migrations, Testcontainers integration tests.

## Test the microservices directly (Windows)

Start the application first with `scripts\start-all.ps1`. Then, from the project root, run:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\scripts\test-apis.ps1
```

The script checks service health, reuses or creates a local `tradenest_api_test` account, obtains its JWT automatically, and calls representative Auth, Market, Trading, and Analytics endpoints on ports 8081–8084. The token stays inside the script and is never printed. Normal JWT protection remains enabled; no Thunder Client setup or manual token copying is required. The test account is local development data.


## Independent microservice dashboards (local development)

Each backend service now serves its own small operational dashboard at its own port:

- Auth Service: http://localhost:8081 (sign in, register, inspect profile)
- Market Service: http://localhost:8082 (public quotes, market state, events)
- Trading Service: http://localhost:8083 (sign in, portfolio and orders)
- Analytics Service: http://localhost:8084 (sign in, analytics and insights)
- API Gateway: http://localhost:8080 (main TradeNest application)

The four service dashboards are static pages served by their respective Spring Boot application. Trading and analytics APIs remain protected by JWT. The local CORS allowlist is restricted to localhost/127.0.0.1 origins for development. Rebuild the jars after extracting this source archive; existing running jars will not pick up the new pages until restarted.
