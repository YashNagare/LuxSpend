# LuxSpend — REST API Outline

## 1. Contract conventions

- Base path: `/api/v1`
- Transport: HTTPS, JSON.
- Authentication: authenticated routes use the configured Spring Security token/cookie mechanism.
- Use request/response DTOs; never expose JPA entities.
- Use UUIDs in path parameters.
- Use ISO-8601 dates (`YYYY-MM-DD`) and timestamps with explicit timezone.
- Use decimal JSON numbers for money and include currency where values may differ.
- Paginated lists should return items plus page metadata.
- Validate all input on the server and return field-level validation errors.
- Suggested error format: RFC 9457 Problem Details (`application/problem+json`) with stable error codes.

The endpoint list is a proposed contract, not an existing API. Exact DTO schemas should be settled as each module is implemented.

## 2. Authentication and profile

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/auth/register` | Register user |
| `POST` | `/auth/login` | Authenticate and issue session/token |
| `POST` | `/auth/refresh` | Rotate/refresh credentials |
| `POST` | `/auth/logout` | Revoke current refresh session |
| `POST` | `/auth/forgot-password` | Request reset flow |
| `POST` | `/auth/reset-password` | Complete reset with one-time token |
| `GET` | `/users/me` | Get current user's profile |
| `PUT` | `/users/me` | Update profile |
| `PUT` | `/users/me/password` | Change password |
| `GET` | `/users/me/sessions` | List active sessions (later) |
| `DELETE` | `/users/me/sessions/{id}` | Revoke session (later) |

For browser clients, authentication returns a short-lived access token in the response body and stores the rotating refresh token in an HttpOnly, Secure, SameSite cookie. Obtain a CSRF token before state-changing requests and send it in `X-XSRF-TOKEN`. The initial access-token lifetime is 15 minutes and refresh sessions have a fixed 30-day expiry. Password changes revoke refresh sessions; already-issued access tokens expire naturally. Password reset and email verification are deferred.

## 3. Dashboard

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/dashboard/summary` | Main dashboard aggregate |
| `GET` | `/dashboard/balance` | Balance by account and consolidated totals |
| `GET` | `/dashboard/monthly-expenses` | Expense trend for a period |
| `GET` | `/dashboard/top-categories` | Category totals and shares |
| `GET` | `/dashboard/recent-transactions?limit=5` | Latest activity |
| `GET` | `/dashboard/investments` | Investment summary |
| `GET` | `/dashboard/goals` | Goal progress summaries |
| `GET` | `/dashboard/subscriptions` | Recurring cost and upcoming bills |

Prefer `/dashboard/summary` for the first dashboard render and avoid making many serial calls. Additional endpoints can support individually refreshed widgets.

The initial backend endpoint is `GET /api/v1/dashboard/summary`. It returns active account balances and their consolidated total, month-to-date expense totals compared with the same elapsed dates in the previous month (clamped to that month's last day), a six-month monthly expense trend, up to five current-period expense categories with percentages of total expenses, and the five most recent income, expense, or transfer activities. It also includes the active investment portfolio summary, up to five active goals ordered by target date, and an active subscription summary with up to five upcoming unpaid bills. The default period uses `Asia/Kolkata`. If previous-period expenses are zero, `changePercent` is `null`.

Subscription monthly cost is an estimate normalized from active subscription amounts using 365 days/year and 52 weeks/year; longer frequencies are divided into their equivalent number of months. It is not a prediction of actual bill payments.

## 4. Transactions

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/transactions` | Create income or expense |
| `GET` | `/transactions` | Paginated, filtered list |
| `GET` | `/transactions/{id}` | Read one transaction |
| `PUT` | `/transactions/{id}` | Replace/update transaction |
| `DELETE` | `/transactions/{id}` | Archive/delete according to retention rules |
| `GET` | `/transactions/export?...` | Stream a filtered UTF-8 CSV statement |
| `POST` | `/transactions/{id}/attachments` | Upload receipt (when enabled) |
| `DELETE` | `/transactions/{id}/attachments/{attachmentId}` | Remove receipt |

Example list query:

```text
GET /api/v1/transactions?type=EXPENSE&categoryId={uuid}
  &from=2026-12-01&to=2026-12-31&page=0&size=20
  &sort=transactionDate,desc
```

Supported filters include type, date range, category (including subcategory IDs), account, payment mode, merchant/description query, and minimum/maximum amount. Validate page size and whitelist sort properties.

CSV export accepts the same filters and `sort` parameter as the list endpoint but ignores pagination, streams all matching active transactions in stable pages, and scopes rows to the authenticated user. Columns include transaction ID, type, date, amount, currency, description, merchant, account/category IDs, payment mode, notes, and creation timestamp. Fields are quoted and formula-like values are escaped for spreadsheet safety. Receipt attachment routes remain planned and are not available until storage and upload limits are selected.

## 5. Finance modules

| Domain | Example endpoints |
|---|---|
| Accounts | `GET/POST /accounts`, `GET/PUT/DELETE /accounts/{id}`; use `GET /transactions?accountId={id}` for paginated account history |
| Categories | `GET/POST /categories`, `PUT/DELETE /categories/{id}`; `parentId` supports same-owner, same-type subcategories |
| Cards | `GET/POST /cards`, `GET/PUT/DELETE /cards/{id}` |
| Investments | `GET/POST /investments`, `GET /investments/summary`, `GET/PUT/DELETE /investments/{id}`, `GET/POST /investments/{id}/valuations` |
| Goals | `GET/POST /goals`, `GET/PUT/DELETE /goals/{id}`, `GET/POST /goals/{id}/contributions` |
| Subscriptions | `GET/POST /subscriptions`, `GET/PUT/DELETE /subscriptions/{id}`, `PATCH /subscriptions/{id}/status` |
| Bills | `GET /bills?from=...&to=...`, `GET /bills/{id}`, `POST /bills/{id}/payment`, `DELETE /bills/{id}` |
| Budgets | `GET /budgets?monthStart=...`, `POST /budgets`, `GET/PUT/DELETE /budgets/{id}` |

For actions such as contributions, transfers, and bill payments, use explicit action endpoints and transactional service methods rather than allowing clients to mutate derived totals directly.

Subscriptions accept `name`, expected `amount`, `frequency` (`DAILY`, `WEEKLY`, `MONTHLY`, `QUARTERLY`, `HALF_YEARLY`, `YEARLY`), `startDate`, and `firstDueDate`. Lists are paginated and user-scoped. The daily scheduler maintains one next upcoming bill per active subscription and creates every missed occurrence after downtime. Unpaid bill statuses are derived in `Asia/Kolkata`: `UPCOMING` before due date, `PENDING` on the due date, and `OVERDUE` after it. Monthly and longer recurrence dates return to the original day when possible.

`PATCH /subscriptions/{id}/status` accepts `ACTIVE`, `PAUSED`, or `CANCELLED`. Pausing archives the future unpaid occurrence; resuming skips paused dates. Cancellation preserves paid/past-due history and archives future unpaid occurrences. Updating an active subscription changes its future unpaid occurrence but not paid/past occurrences.

`POST /bills/{id}/payment` requires `accountId` and `categoryId`; optional `amount` overrides the expected amount, optional `paymentDate` defaults to today and cannot be future-dated, and optional `paymentMode` is copied to the expense. Payment atomically creates one linked `EXPENSE` transaction and debit ledger entry. Identical retries return the original bill/transaction response; different request details for an already-paid bill return `409 Conflict`. Linked payment transactions cannot be edited or archived through the general transaction API, and archiving a paid bill does not archive its expense. Daily in-app bill/card due reminders are implemented.

Investments are tracking-only INR positions and do not affect account balances or ordinary expenses. `POST /investments` accepts `assetType`, `name`, `purchaseDate`, positive `investedAmount`, optional positive `units`, `currentValue` (zero or greater), and `valuationDate`. Purchase and valuation dates cannot be future-dated; a valuation cannot predate purchase. `PUT /investments/{id}` updates position metadata and invested amount without rewriting valuation history. `DELETE` archives the position; `includeArchived=true` includes archived positions in the paginated list, and archived valuation history remains readable.

`GET /investments/summary` returns active-position invested/current totals, profit/loss, ROI, and asset-type breakdown. `GET /investments/{id}/valuations` returns paginated dated valuation history. `POST /investments/{id}/valuations` accepts a non-future `valuationDate`, a nonnegative `currentValue`, and optional positive `investedAmount` for the historical cost basis (defaults to the position's current invested amount). A valuation cannot predate purchase. At most one valuation is kept per position/date; posting again for that date replaces its value and cost-basis snapshot. Position and historical snapshot ROI are calculated against their respective invested amounts. `roiPercent` is `null` for an empty portfolio, and the dashboard includes the active portfolio summary. Investment transactions, dividends/interest, and live pricing are deferred.

Cards use `GET/POST /cards`, `GET/PUT/DELETE /cards/{id}`. Lists are paginated and accept `includeArchived=true`; DELETE archives the record. Requests accept `issuer`, `nickname`, `cardType` (`DEBIT` or `CREDIT`), and optional four-digit `lastFourDigits`. Credit cards require `billingCycleDay` (statement closing day), `dueDayOfMonth`, positive `creditLimit`, and nonnegative `outstandingAmount`; debit cards must omit those credit-only fields. Over-limit outstanding amounts are allowed. Responses calculate the next due date in `Asia/Kolkata`, clamping days 29-31 to month-end while preserving the original configured day, and return utilization percentage for credit cards. Card data does not link to account balances or transactions. Never send or store a full card number, CVV, or PIN. Reminders and card analytics are deferred.

## 6. Analytics, insights, and notifications

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/analytics/overview?from=...&to=...` | Income, expenses, savings, comparison |
| `GET` | `/analytics/categories?from=...&to=...` | Category breakdown |
| `GET` | `/analytics/cash-flow?from=...&to=...&interval=month` | Time series |
| `GET` | `/analytics/accounts?from=...&to=...` | Account analysis |
| `GET` | `/analytics/payment-modes?from=...&to=...` | Payment mode distribution |
| `GET` | `/analytics/subscriptions?from=...&to=...` | Recurring costs |
| `GET` | `/insights?from=...&to=...` | Rule-based observations |
| `GET` | `/notifications` | Paginated notification list |
| `GET` | `/notifications/unread-count` | Unread count |
| `PATCH` | `/notifications/{id}/read` | Mark one read |
| `POST` | `/notifications/read-all` | Mark all read |
| `DELETE` | `/notifications/{id}` | Dismiss/delete |

The initial notification types are `BILL_DUE_SOON`, `BILL_DUE_TODAY`, `CARD_DUE_SOON`, and `CARD_DUE_TODAY`. A daily scheduler creates bill/card reminders three days before and on the due date using `Asia/Kolkata`; credit-card reminders are skipped when the manually tracked outstanding balance is zero. Notifications are deduplicated per user and referenced bill/card. Paying or archiving a bill, changing its future due date, archiving/pausing/cancelling its subscription, clearing a card balance, changing the card due day, or archiving a card dismisses related unread notifications. Read notifications remain in history. `GET /notifications?type=...` paginates and filters active notifications by default; `includeDismissed=true` includes dismissed history. `GET /notifications/unread-count` returns `{ "count": n }`; read-all and dismiss endpoints return `204 No Content`. Overdue, budget, and goal notifications and external delivery are deferred.

Analytics responses should contain aggregates and series, not all source transactions. All endpoints must apply user scope and consistent period/timezone rules.

The initial backend provides the overview, category, monthly cash-flow, account, payment-mode, and merchant endpoints above. Analytics requires an inclusive `from`/`to` range, rejects future end dates, and limits ranges to five years. Comparison windows are the immediately preceding window with the same number of days; percentage change is `null` when the previous total is zero. Breakdown lists are paginated. Merchant analysis is expense-only; cash-flow and other breakdowns include both income and expenses.

`GET /insights?from=...&to=...` currently returns deterministic average-daily-spend, top-expense-category, 20%-or-greater expense increase, and net-savings-rate observations when their source data is available. It does not use AI or infer financial advice.

In the initial implementation, account/category DELETE operations archive records rather than physically deleting them. Account currency is INR-only for Release 1; balances are derived from opening balance and non-archived account ledger entries. Negative opening balances are allowed for bank/other accounts but not cash. Opening balances are editable only before any ledger activity exists. Archiving a parent category also archives all descendants, and a category's type cannot change after transactions reference it.

Income/expense transaction create/update accepts only income and expense entries. Amounts are positive magnitudes, an active category matching the transaction type is required, and dates after the current `Asia/Kolkata` date are rejected. Deleting a transaction archives it; archived transactions are excluded from account balances and transaction lists. Account balances are opening balances plus signed, non-archived ledger entries.

## 7. Transfers

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/transfers` | Create an atomic transfer between two accounts |
| `GET` | `/transfers` | List the authenticated user's transfers |
| `GET` | `/transfers/{transferId}` | Read one transfer |
| `PUT` | `/transfers/{transferId}` | Update the transfer and its ledger entries atomically |
| `DELETE` | `/transfers/{transferId}` | Archive the transfer and both ledger entries atomically |

Transfer creation requires an `Idempotency-Key` header. Retrying the same key with the same request returns the existing transfer; a different request with that key returns `409 Conflict`. Transfers require distinct active accounts owned by the authenticated user, use positive INR amounts, and cannot be future-dated in `Asia/Kolkata`. Their paired debit/credit ledger entries affect account balances but are excluded from income and expense totals.

## 8. Goals and contributions

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/goals` | Paginated list of the authenticated user's goals |
| `POST` | `/goals` | Create a goal |
| `GET` | `/goals/{goalId}` | Read goal and derived progress |
| `PUT` | `/goals/{goalId}` | Update name, target, or target date |
| `DELETE` | `/goals/{goalId}` | Archive a goal without deleting its history |
| `GET` | `/goals/{goalId}/contributions` | Paginated append-only event history |
| `GET` | `/goals/{goalId}/contributions/{contributionId}` | Read one event |
| `POST` | `/goals/{goalId}/contributions` | Add a contribution or withdrawal |

Goal contribution requests require an `Idempotency-Key` header and a `type` of `CONTRIBUTION` or `WITHDRAWAL`. An identical retry returns the original event; reusing the key with a different request returns `409 Conflict`. Events require a positive INR amount and user-entered date no later than today in `Asia/Kolkata`. A withdrawal is rejected if the balance as of its event date would become negative. Events are informational and do not alter account balances. Goal progress is derived from contribution totals; overfunding is allowed, completion is automatic at the target, and a withdrawal below target returns the goal to active.

## 9. Budgets

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/budgets?monthStart=YYYY-MM-01` | Read the active budget and spending for one calendar month |
| `POST` | `/budgets` | Create the user's budget for a month |
| `GET` | `/budgets/{budgetId}` | Read budget limits and actual spending |
| `PUT` | `/budgets/{budgetId}` | Replace the overall limit and category allocations |
| `DELETE` | `/budgets/{budgetId}` | Archive the budget while retaining history |

`monthStart` must be the first day of a month. Only one active budget is allowed per user/month. Category limits are optional portions of the overall limit; their total cannot exceed it. Limits require active expense categories, include spending from descendants, and cannot overlap a parent with a child limit. Actual spending includes non-archived expenses for the month. Overspending is informational and does not prevent transaction creation; remaining amount may be negative and utilization may exceed 100%.

## 10. Settings, support, reports

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/settings` | Read current user's preferences |
| `PUT` | `/settings` | Update preferences |
| `GET/POST` | `/support/tickets` | List/create support requests |
| `GET` | `/support/tickets/{id}` | View own request |
| `POST` | `/support/tickets/{id}/close` | Close own request |
| `GET` | `/reports` | List available/generated reports (later) |
| `POST` | `/reports` | Request a report export (later) |

Settings currently allow theme, date display format, an optional active default account, and default payment mode. Currency remains INR and timezone remains `Asia/Kolkata` for this release. An unset settings row returns `SYSTEM` theme and ISO date defaults without writing during a read.

Support endpoints expose only the requesting user's tickets. Ticket creation opens a request; the user may list/read/close only their own tickets. Staff replies, assignment, and administrative access are intentionally not exposed until a separately authorized and audited support role is designed.

`GET /api/v1/search?q=...` searches active transactions, accounts, categories, investments, goals, subscriptions, and cards for the authenticated user. Query length is 2-100 characters, results are paginated, and ordering is fixed to newest dated result then title. This is a literal substring search, not PostgreSQL full-text ranking.

The backend also exposes `/actuator/health` and its liveness/readiness probes without authentication for deployment health checks. Health details remain hidden; other actuator endpoints are not exposed.

## 11. Example dashboard response

Illustrative only; final field names and types are to be agreed during implementation:

```json
{
  "period": {
    "from": "2026-12-01",
    "to": "2026-12-31",
    "currency": "INR"
  },
  "accountBalances": [],
  "totalBalance": "898450.00",
  "monthlyExpenses": {
    "amount": "24093.00",
    "changePercent": -2.0
  },
  "investmentSummary": {
    "investedAmount": "145555.00",
    "currentValue": "150000.00"
  },
  "goals": [],
  "recentTransactions": [],
  "topCategories": [],
  "monthlyExpenseTrend": [],
  "subscriptions": []
}
```

In a real response, avoid returning sample values as defaults. Define whether decimal values are represented as JSON numbers or strings consistently across the API and frontend.

## 12. API implementation notes

- Derive the current user from the authenticated principal, not a request-supplied `userId`.
- Ensure reads and writes are ownership-scoped before returning details or applying changes.
- Use `201 Created` for creation, `204 No Content` where a successful operation has no body, and standard 4xx/5xx responses.
- Use idempotency or natural uniqueness for operations that may be retried, especially bill payments and scheduled work.
- Document authentication, validation errors, pagination, sorting, and examples in OpenAPI.

