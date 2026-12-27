# LuxSpend Frontend

React and TypeScript frontend for the LuxSpend application.

## Phase 0

The current implementation provides:

- React application entry point
- React Router route shell
- TanStack Query provider
- Environment-based Axios API client
- Responsive global application styles
- Foundation and not-found pages
- Vitest and React Testing Library setup

Authentication and finance features are intentionally deferred to later phases.

## Phase 1

The current authentication shell provides registration, login, refresh/logout,
protected routes, current-user loading, and profile display-name updates.
Access tokens remain in memory; refresh credentials are HttpOnly backend cookies.

## Phase 2

The core tracker now includes dashboard summaries, account management,
category management, and income/expense transaction CRUD. Transaction results
are searchable and filterable by type, date, account, category, payment mode,
and amount. Forms use server-authoritative validation and mutations refresh
affected account, transaction, and dashboard queries.

## Phase 3 — Transfers

The Transfers page supports creating, editing, listing, and archiving transfers
between two active accounts. New transfer submissions include an
`Idempotency-Key`; the key is retained when retrying the same unchanged form
after a request failure and refreshed after a successful submission or when
the request values change. Transfer mutations refresh transfer history,
account balances, and dashboard summary data.

The Investments page supports manual INR positions, backend portfolio and
asset-type summaries, editable position metadata, archived-position history,
and dated valuation snapshots. It displays backend calculations and does not
modify account balances or ordinary expense totals.

The Goals page supports progress goals, editing and archiving, and append-only
dated contributions or withdrawals with paginated history. Contribution
requests include an idempotency key; the backend remains authoritative for
event-date withdrawal balances and goal completion.

The Subscriptions & bills page manages recurring subscriptions and due bill
occurrences, including pause/resume/cancel lifecycle actions and bill payments.
Bill payment reuses the backend's request-hash idempotency and atomically creates
the linked expense; bill date status and recurrence remain backend-authoritative.

The Cards page stores metadata only, supports debit and credit fields according
to the backend contract, displays backend-calculated due dates and utilization,
and archives cards rather than deleting them. Full card numbers, CVV, and PIN
are never requested.

The Budgets page manages one active informational budget per calendar month,
including optional expense-category allocations. It displays backend spending,
remaining balances, and utilization; overspending never blocks expense entry.

## Phase 4 — Notifications

The Notifications page displays backend-generated bill and card due reminders,
with unread counts, type filtering, pagination, mark-read actions, and dismissal.
Reminder creation and scheduling remain backend-controlled; the frontend does
not synthesize notifications.

The Transactions page also provides a backend-powered search slice for
descriptions and merchants, with the supported transaction filters and
pagination. Its CSV export includes every page matching the currently applied
filters. This is not yet cross-module global search; no global search API is
implemented in the backend. The Help & FAQ page documents current tracking
semantics and makes clear that support tickets are not yet available.

Analytics and insights are rendered from backend aggregate APIs. Global search
is user-scoped and follows backend resource links. Settings are persisted through
the backend; support tickets can be created and closed. The frontend does not
substitute mock data or calculate canonical analytics from paginated transactions.

## Phase 5 — Quality and production readiness

Feature routes are loaded on demand, with an application-level rendering
fallback and a keyboard-accessible skip link. GitHub Actions runs frontend
lint, tests, and a production build for frontend changes and pull requests.

## Setup

```powershell
npm install
Copy-Item .env.example .env
npm run dev
```

The default API origin is `http://localhost:8080/api/v1`. Override it with
`VITE_API_BASE_URL` in `.env`.

## Validation

```powershell
npm run lint
npm run test
npm run build
```
