<div align="center">

# ✦ LuxSpend / Backend

### The rules and data layer behind a clearer financial picture.

Spring Boot REST API for the LuxSpend personal finance platform.

[![Backend CI](https://github.com/YashNagare/LuxSpend/actions/workflows/backend.yml/badge.svg)](https://github.com/YashNagare/LuxSpend/actions/workflows/backend.yml)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.0-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3+-C71A36?logo=apachemaven&logoColor=white)

[Start locally](#-run-locally) · [API surface](#-api-at-a-glance) · [Domain rules](#-financial-domain)

</div>

---

## ◈ System profile

| Layer | Implementation |
|:--|:--|
| Runtime | Java 21 · Spring Boot 4 · Maven |
| API | REST / JSON under `/api/v1` · OpenAPI / Swagger UI |
| Persistence | PostgreSQL 17 · Spring Data JPA · Flyway |
| Security | Spring Security · short-lived access tokens · rotating HttpOnly refresh cookies · CSRF |
| Quality | JUnit and Spring Boot tests · GitHub Actions `mvn verify` |

The backend is a modular monolith. It owns user-scoped data, financial validation, balances, aggregates, and scheduled bill/reminder behavior. Flyway owns schema changes; Hibernate validates mappings and does not create or update the schema.

## ◈ Run locally

Requirements: Java 21, Maven, and Docker Compose.

### 1. Start PostgreSQL

From this directory:

```powershell
Copy-Item .env.example .env
```

Set a local `POSTGRES_PASSWORD` in `.env`, then launch the database:

```powershell
docker compose up -d
```

### 2. Configure and run the API

Run these commands in the same PowerShell session. The signing key below is generated locally; the application requires a Base64 value representing at least 32 random bytes.

```powershell
$env:DATABASE_URL = "jdbc:postgresql://localhost:5432/LuxSpend?currentSchema=luxspend_app"
$env:DATABASE_USERNAME = "luxspend"
$env:DATABASE_PASSWORD = "<the POSTGRES_PASSWORD from .env>"
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$bytes = New-Object byte[] 32
$rng.GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()
$env:FRONTEND_ORIGIN = "http://localhost:5173"
$env:AUTH_COOKIE_SECURE = "true"
mvn spring-boot:run
```

The app intentionally has no built-in database credentials or JWT signing key; startup fails when required settings are missing. `.env.example` is for local setup only. Replace its placeholders and never reuse local secrets in a deployed environment.

## ◈ API at a glance

| Area | Resource |
|:--|:--|
| Authentication & profile | `/auth`, `/users/me` |
| Accounts, categories & transactions | `/accounts`, `/categories`, `/transactions` |
| Transfers & dashboard | `/transfers`, `/dashboard/summary` |
| Investments, goals & budgets | `/investments`, `/goals`, `/budgets` |
| Subscriptions, bills & cards | `/subscriptions`, `/bills`, `/cards` |
| Notifications & discovery | `/notifications`, `/analytics`, `/insights`, `/search` |
| Preferences & support | `/settings`, `/support/tickets` |

Interactive documentation: [`http://localhost:8080/swagger-ui.html`](http://localhost:8080/swagger-ui.html)

OpenAPI document: [`http://localhost:8080/v3/api-docs`](http://localhost:8080/v3/api-docs)

### Authentication and CSRF

Call `GET /api/v1/auth/csrf` to obtain the `XSRF-TOKEN` cookie. Send its value in `X-XSRF-TOKEN` for state-changing requests. Registration and login return a short-lived access token and set a rotating refresh token in an HttpOnly, Secure, SameSite cookie. The browser should keep the access token in memory and use the refresh cookie only for refresh/logout. State-changing requests require both authorizations. Password changes revoke refresh sessions; password reset and email verification are not implemented.

For Swagger UI, obtain the CSRF cookie first, copy its value into the CSRF authorization field, then register or log in and set the returned access token as bearer authorization.

### Operational endpoints

- Liveness/readiness are available under `/actuator/health`; health details are hidden.
- Prometheus metrics are available under `/actuator/prometheus`.
- HTTP requests emit JSON logs with method, route, status, duration, and `X-Correlation-ID`.
- Security events log registration, login, refresh, logout, and password-change outcomes without passwords or tokens.
- Scheduled subscription and notification jobs log success/failure with their run date.
- API problem responses include `correlationId` when a correlation ID is available.
- Request validation errors use RFC 9457 Problem Details with an `errors` list.
- Database migrations live in `src/main/resources/db/migration`. Flyway creates and manages the `luxspend_app` PostgreSQL schema. Custom `DATABASE_URL` values must include `?currentSchema=luxspend_app`.

## ◈ Financial domain

| Capability | Contract |
|:--|:--|
| **Ledger** | Accounts, transactions, transfers, and dashboard values are INR-only. Balance is opening balance plus non-archived signed ledger activity. Transactions post immediately, require an active category with a matching type, cannot be future-dated, and are archived rather than deleted. `Asia/Kolkata` defines today for transaction and transfer validation. |
| **Transfers** | Stored as transfer records with paired debit/credit ledger entries. Creation requires an `Idempotency-Key`. |
| **Dashboard** | Returns active account balances, month-to-date expense comparison, six-month trend, top expense categories, recent activity, investment summary, active goals, and subscription/bill summaries. A missing previous-period baseline yields `changePercent: null`. |
| **Transactions & export** | `GET /api/v1/transactions` supports paginated filtering/search. `/transactions/export` streams all matching active transactions as user-scoped UTF-8 CSV. Receipt uploads are not enabled. |
| **Investments** | Manual INR positions with fixed asset types and dated valuation snapshots. A second snapshot on the same date replaces that day's value and cost basis. Archived positions retain history; investments do not change account balances or ordinary expense totals. Live pricing, dividends, and investment transactions are not implemented. |
| **Goals** | Progress trackers do not affect account balances. Dated contributions/withdrawals are append-only and idempotent; withdrawals cannot make the saved balance negative as of the event date. Completion follows saved amount and may revert after a withdrawal. |
| **Budgets** | One active informational budget per calendar month. Category allocations are included in the overall limit; parent/child category allocations cannot overlap. Overspending is reported, never blocked. |
| **Subscriptions & bills** | Recurrences range daily through yearly. A scheduled job maintains upcoming occurrences and catches up missed due dates using `Asia/Kolkata`; monthly/longer intervals return to the original day when possible. Bill payment atomically creates a linked expense and ledger entry, supports idempotent retries, and can use a different actual amount. |
| **Cards & reminders** | Cards store safe metadata only, including optional last-four digits—never full card numbers, CVV, or PIN. Card data does not link to the transaction ledger. Daily in-app reminders are generated for unpaid bills and credit cards with outstanding balances, three days before and on the due date. Email/push delivery is not implemented. |
| **Analytics & settings** | Analytics date bounds are inclusive, cannot end in the future, and are limited to five years. Search is user-scoped. Settings include theme, date format, optional default account, and default payment mode; currency/timezone remain INR and `Asia/Kolkata`. Support tickets are user-only; there are no staff/admin APIs. |

## ◈ Verify

```powershell
mvn --batch-mode --no-transfer-progress verify
```

`verify` runs the JUnit suite, generates the JaCoCo report at `target/site/jacoco/`, and fails if total line coverage falls below 80%. GitHub Actions runs this verification with Java 21 for backend changes and pull requests.

## ◈ Related docs

- [Repository overview](../README.md)
- [Frontend guide](../luxspend-frontend/README.md)
- [Architecture](../docs/architecture.md)
- [Data model and financial rules](../docs/data-model.md)
- [REST API outline](../docs/api-design.md)
