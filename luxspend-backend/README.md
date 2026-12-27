# LuxSpend Backend

Spring Boot 4 application using Java 21, Maven, PostgreSQL, and Flyway.

## Start the local database

Copy `.env.example` to `.env` and set a local database password, then start PostgreSQL:

```powershell
Copy-Item .env.example .env
docker compose up -d
```

Set the matching application connection variables and a fresh signing secret in the shell where Maven runs:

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

The application requires `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and `JWT_SECRET`; it has no built-in database credentials or signing key. Startup fails if any required setting is missing. `JWT_SECRET` must be Base64 that decodes to at least 32 random bytes. `.env.example` contains placeholders for local setup only; replace them and never use them in a deployed environment.

The authentication, account, category, transaction, transfer, dashboard, investment, card, goal, budget, subscription, bill, notification, analytics, insights, search, settings, and user-only support APIs are rooted at `/api/v1`. Obtain a CSRF cookie with `GET /api/v1/auth/csrf`, then send its `XSRF-TOKEN` value in the `X-XSRF-TOKEN` header for state-changing requests. Registration and login return a short-lived access token in the response and set the rotating refresh token in an HttpOnly, Secure, SameSite cookie. The browser should keep the access token in memory and use the cookie only for refresh/logout. Password changes revoke all refresh sessions; password reset and email verification are deferred.

Transactions support paginated filtering/search at `GET /api/v1/transactions`; `GET /api/v1/transactions/export` streams all matching active transactions as a user-scoped UTF-8 CSV. Receipt attachments are not enabled; storage and upload limits must be chosen before adding them.

Interactive API documentation is available at `http://localhost:8080/swagger-ui.html`; the OpenAPI document is at `/v3/api-docs`. In Swagger UI, call `GET /api/v1/auth/csrf`, copy the `XSRF-TOKEN` cookie value into the CSRF authorization field, then register or log in. Copy the returned access token into the bearer authorization field before calling protected endpoints. State-changing requests require both authorizations.

Accounts, transactions, transfers, and dashboard values are INR-only in this release. Account balance equals opening balance plus non-archived signed ledger activity. Transactions post immediately, require an active category with a matching income/expense type, cannot be future-dated, and are archived rather than deleted. Transfers are separate records with paired debit/credit ledger entries and require an `Idempotency-Key` on creation. `Asia/Kolkata` defines today's date for transaction and transfer validation. Deleting an account or category archives it; archiving a parent category also archives its descendants. New users receive a small set of income and expense categories.

`GET /api/v1/dashboard/summary` returns active account balances, month-to-date expenses compared with the same elapsed dates in the previous month, a six-month expense trend, up to five top expense categories, five recent income/expense/transfer activities, an investment summary, up to five active goals, and active subscription count/monthly cost/upcoming bills. If the previous period has no expenses, `changePercent` is `null`. Subscription monthly cost is an informational estimate using 365 days/year and 52 weeks/year.

Period analytics are available under `/api/v1/analytics`; `from` and `to` are inclusive, the end date cannot be future-dated, and ranges are limited to five years. `/api/v1/insights` returns deterministic period observations. `/api/v1/search?q=...` performs user-scoped substring search across active financial records. `/api/v1/settings` stores theme, date format, optional default account, and default payment mode; currency/timezone remain INR and `Asia/Kolkata`. `/api/v1/support/tickets` is user-only and has no staff/admin APIs.

Unauthenticated liveness/readiness checks are available under `/actuator/health`; health details are hidden. The backend GitHub Actions workflow runs `mvn verify` with Java 21 for backend changes.

Goals are progress trackers only and do not change account balances. Contributions and withdrawals are append-only INR events with an explicit event date; withdrawals cannot make the saved balance negative as of their event date. Goal completion is derived from saved amount reaching the target, and can revert to active if a withdrawal takes it below target. Contribution requests require an `Idempotency-Key`.

Budgets use one active calendar-month limit per user. Category limits are included in, and cannot sum above, the overall limit; parent-category limits include descendant expenses and cannot overlap another configured parent/child limit. Budgets report overspending but never block expenses. Deleting a budget archives it.

Subscriptions support daily through yearly recurrence. A scheduled job maintains the next upcoming bill and catches up missed due occurrences; dates use `Asia/Kolkata`, and monthly/longer intervals return to the original day when possible. Bill status is derived from the due date until paid. Paying a bill requires an account and expense category, creates a linked expense and ledger entry atomically, and supports a different actual amount and user-entered non-future payment date. Identical retries return the existing payment; different details conflict. Pausing skips the paused period, cancellation archives future unpaid bills, and daily in-app bill/card due reminders are generated.

Investments are manual INR tracking positions. Asset types are fixed (`MUTUAL_FUND`, `STOCK`, `FIXED_DEPOSIT`, `GOLD`, `CRYPTOCURRENCY`, `RECURRING_DEPOSIT`, `OTHER`). Each position has dated valuations; a second valuation on the same date replaces that day's value and cost-basis snapshot. Positions can be archived without deleting history. Investment data does not alter account balances or ordinary expense totals; the dashboard shows active portfolio totals. Investment transactions, dividends, and live pricing are deferred.

Cards store safe metadata only. Debit cards cannot have credit-cycle/limit/outstanding fields; credit cards require a monthly statement day, due day, positive credit limit, and manually entered nonnegative outstanding amount. Over-limit balances are allowed and utilization can exceed 100%. The API stores only optional last-four digits, never full card numbers, CVV, or PIN. The next due date is calculated from the recurring due day with month-end clamping. Card balances do not link to transactions or account ledgers, and removing a card archives it.

In-app notifications are generated daily for unpaid bills and credit cards with an outstanding balance, three days before and on the due date. Duplicate reminders are prevented by a per-user key. Paying or archiving a bill, clearing a card balance, or archiving a card dismisses its unread reminders. Notifications can be listed, counted, marked read, and dismissed; email and push delivery are deferred.

Flyway owns schema changes under `src/main/resources/db/migration` in the `luxspend_app` PostgreSQL schema, which Flyway creates if needed. The JDBC connection search path and Hibernate's default schema also target `luxspend_app`; include `?currentSchema=luxspend_app` in any custom `DATABASE_URL`. Hibernate validates mappings and does not create or update the schema. Request validation errors use RFC 9457 Problem Details with an `errors` list.

Do not use example credentials outside local development. Supply database credentials and a random Base64-encoded JWT secret through environment variables in deployed environments; keep cookie security enabled and configure the exact frontend origin.
