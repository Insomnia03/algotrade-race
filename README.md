# AlgoTrade Race

Full-stack algorithmic trading platform built with Spring Boot microservices, React dashboard, Zerodha Kite market data, and Kotak Neo order execution.

## Architecture

- **auth-service (8081)** — Spring Security 7, stateless JWT, RBAC, user registration/login
- **api-gateway (8080)** — Spring Cloud Gateway, JWT validation, correlation ID, CORS, routing
- **market-service (8082)** — NSE universe sync, volume/ATR precompute, screening pipeline, signal decisions, MIS limit entry orders
- **trading-service (8083)** — Kotak position reconciliation, KiteTicker WebSocket, trailing stop, target1/2/3 partial exits, execution audit
- **ui-dashboard (5173)** — React + Vite + Tailwind, Redux Toolkit, Auth Context, HttpOnly cookies, operations console
- **MySQL (3306)** — shared `algotrade_db`

## Data flow

1. Market Service syncs instruments from CSV universe via Zerodha Kite.
2. Precomputes volume averages and ATR from historical candles.
3. Scheduler runs at 5-minute boundaries (09:35–15:00 IST).
4. Screening pipeline filters symbols: volume → price action → veto → FVG/VWAP/EMA → position gate.
5. Accepted signals place **MIS limit** entry orders via Kotak Neo (DEMO mock mode by default).
6. Trading Service reads Kotak positions every 5s, subscribes KiteTicker WebSocket for active symbols.
7. On each tick: updates trailing stop (favorable direction only), checks targets/stop, places Kotak MIS limit exits.
8. Exit split: 1/3 at Target1, 1/3 at Target2, remaining at Target3; all remaining on stop/trailing hit.
9. Exit events written to `execution_audit` as new rows (async).

## Tech stack

- Java 17, Spring Boot 4, Spring Security 7, Spring Cloud Gateway
- Spring Data JPA, Hibernate, MySQL
- Zerodha Kite Connect SDK 4.0.1
- Kotak Neo REST API (java.net.http.HttpClient)
- React 18, Vite, Tailwind CSS, Redux Toolkit, Axios, React Router
- Maven, Docker, JUnit, Mockito

## Security

- Stateless JWT stored in HttpOnly cookies
- RBAC roles: GUEST, USER, PREMIUM_USER, ADMIN, TESTER
- API Gateway validates JWT and propagates identity headers
- Vite proxy used in local dev to avoid cross-origin cookie issues

## Running locally

```bash
# MySQL
cd infrastructure && docker compose up -d

# services
cd services/auth-service && ./mvnw spring-boot:run
cd services/market-service && ./mvnw spring-boot:run
cd services/trading-service && ./mvnw spring-boot:run
cd services/api-gateway && ./mvnw spring-boot:run

# UI
cd ui-dashboard && npm run dev