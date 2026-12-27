# LuxSpend — Delivery Roadmap and Quality Plan

## 1. Release strategy

Deliver a reliable expense tracker in increments. Keep features behind coherent domain boundaries and avoid building all modules at once.

### Release 1 — Core tracker

- Repository and local development setup.
- PostgreSQL configuration and Flyway migrations.
- Authentication, profile, and user data isolation.
- Accounts and categories.
- Income/expense transactions with CRUD, validation, pagination, filtering, and search.
- Dashboard summary with account balance, monthly expense comparison, six-month trend, category distribution, recent transactions, investment summary, active goals, and subscription summary (backend implemented).
- Responsive React/TypeScript shell, navigation, transaction forms, and useful loading/error/empty states.
- Basic automated tests and OpenAPI documentation.

**Exit criteria:** a user can securely sign in, record and correct transactions, and see dashboard totals that reconcile with those transactions.

### Release 2 — Broader personal finance

- Transfers with consistent two-account accounting (backend implemented).
- Investments with manual valuations and performance calculations (backend implemented, including dashboard summary; investment transactions remain deferred).
- Goals and contribution history (backend implemented).
- Subscription/bill recurrence, due tracking, and atomic expense-linked payments (backend implemented); in-app due reminders are implemented.
- Card metadata and due-date tracking (backend implemented; due reminders are implemented; payment linkage and card analytics remain deferred).
- Budgets (backend implemented); threshold alerts remain future work.

**Exit criteria:** recurring and multi-record workflows are idempotent, account/expense semantics are documented, and all user-owned data remains isolated.

### Release 3 — Insights and reporting

- Analytics APIs for overview, category/account/payment-mode/merchant breakdowns, and monthly cash flow (initial backend endpoints implemented; subscription/investment trend analysis remains).
- Rule-based insights for average daily spending, top expense category, significant expense increases, and savings rate (initial backend rules implemented).
- Global user-scoped substring search across core finance modules (backend implemented; full-text ranking remains optional).
- CSV exports; PDF report generation if needed.
- Persisted in-app bill/card due reminders and notification history (backend implemented); preferences and other notification types remain future work.
- Support tickets and static help center.

### Release 4 — Production hardening and optional expansion

- Backend CI, required environment configuration, and public health/readiness probes (implemented).
- Deployment automation, metrics, backup/restore rehearsal, retention, and recovery procedures.
- Performance tuning based on representative data and query plans.
- Email/push notification delivery if product needs it.
- Optional PRO entitlements/payment gateway after validating business requirements.
- Bank feeds, live prices, or integrations only after separate security and vendor analysis.

## 2. Suggested implementation sequence

1. Confirm domain rules: supported currency behavior, account balance definition, transfer representation, deletion policy, and token storage.
2. Establish backend/frontend build, local PostgreSQL, environment configuration, migrations, and API error conventions.
3. Implement auth and ownership-aware user/account/category foundations.
4. Implement transaction model and tests before dashboard metrics.
5. Build transaction pages and dashboard from the same API/domain semantics.
6. Add secondary modules one at a time, beginning with budgets, subscriptions, investments, or cards based on user priority.
7. Add exports, insights, and production features after real workflows are stable.

## 3. Testing strategy

### Backend

- Unit tests for calculation and domain rules (transfers, expense classification, goal progress, ROI, comparisons).
- Service tests for authorization, validation, and transactional workflows.
- Repository tests for filtering and aggregate queries.
- Spring integration tests for HTTP contracts, authentication, and error mapping.
- PostgreSQL Testcontainers for database behavior and migration verification.
- Tests that explicitly ensure one user cannot access another user's account, transaction, goal, attachment, or notification.
- Idempotency tests for repeated bill generation/payment and scheduler retries.

### Frontend

- Vitest and React Testing Library for components, forms, and page states.
- Test form validation and important interactions (create/edit/filter/delete confirmation).
- Test API error/loading/empty states.
- Test that query invalidation refreshes affected dashboard and transaction views.
- Add end-to-end browser tests for core flows when the app is runnable.

### Quality gates

- Backend: Maven compile/test, formatter/linter if adopted, dependency/security scanning.
- Frontend: lint, TypeScript typecheck, unit tests, production build.
- CI: run relevant checks on pull requests; do not publish secrets in logs.
- SonarQube is optional; adopt it when a maintained project quality gate is useful.

## 4. Delivery and operations recommendations

- Use environment-specific configuration and keep credentials out of Git.
- Add a `.env.example` containing variable names and safe placeholders only.
- Local development can use Docker Compose for PostgreSQL, but production secrets and deployment topology should be managed separately.
- Apply migrations automatically in controlled deployment steps; test upgrades from a clean database.
- Back up PostgreSQL and practice restore procedures before production use.
- Add structured logs, health/readiness endpoints, error monitoring, and basic latency/database metrics.
- Define retention and deletion behavior for financial records, attachments, audit logs, and support tickets.

## 5. Decisions to confirm before implementation

These are product decisions, not implementation details to silently assume:

- Is LuxSpend personal-only, or should household/shared accounts be supported later?
- Is the first release INR-only, or should multiple currencies and conversion be supported immediately?
- Should account balance be derived from opening balance plus transactions, manually maintained, or both with reconciliation?
- Which soft-delete/retention rules apply to financial records?
- Should refresh credentials use secure HttpOnly cookies or an alternate client storage strategy?
- Are receipt attachments required for the MVP, and what storage provider/limits apply?
- Should budget management be included in the first release or follow the core dashboard?

### Confirmed initial authentication decisions

- Browser refresh credentials use an HttpOnly, Secure, SameSite cookie with CSRF protection.
- Access tokens expire after 15 minutes; refresh tokens rotate and expire 30 days after the session starts.
- Password changes revoke every active refresh session; existing access tokens remain valid until their 15-minute expiry.
- New accounts can sign in immediately; email verification and password reset are deferred until an email delivery approach is selected.

### Confirmed accounts and categories decisions

- Release 1 is INR-only; multi-currency conversion is not enabled.
- Account balances derive from opening balance plus non-archived account ledger activity, including transfer legs.
- Bank/other account opening balances may be negative; cash opening balances must be nonnegative.
- Opening balances may be edited only before an account has ledger activity; this is enforced for transactions and transfers.
- Accounts/categories are archived rather than deleted once referenced; archiving a parent category also archives its descendants.
- Manually entered income/expense transactions post immediately, require an active matching category, and cannot be future-dated; Release 1 uses `Asia/Kolkata` for "today".
- Posted transactions are archived on deletion and excluded from balances/totals; pending transaction status remains deferred.

### Confirmed transfer decisions

- A transfer is a dedicated record with two ledger entries: a debit from the source and a credit to the destination.
- The transfer and both ledger entries are created, updated, or archived atomically.
- Transfer creation requires an `Idempotency-Key`; an identical retry returns the original transfer, while a different request with the same key is rejected.
- Transfers are not income or expenses and do not change consolidated balance when both ledger legs are included.

### Confirmed dashboard decisions

- The initial dashboard compares current month-to-date expenses with the same elapsed dates in the previous month (clamped to month-end), using `Asia/Kolkata`.
- If the previous period has no expenses, the percentage change is unavailable (`null`).
- The five latest dashboard activities include income, expenses, and transfers.

### Confirmed goal decisions

- Goals track progress only and do not change account balances.
- Saved amount is derived from append-only contributions and withdrawals. Contributions may exceed the target; completion is automatic at/above target and reopens if a withdrawal takes saved amount below target.
- Withdrawals cannot make the saved balance negative as of the selected event date; event dates are user-entered but cannot be future-dated in `Asia/Kolkata`.
- Goal contribution/withdrawal POST requests require an `Idempotency-Key`; identical retries return the original event, and mismatched reuse is rejected.

### Confirmed budget decisions

- Each user has at most one active overall budget per calendar month; it may contain optional category limits.
- Category limits are allocations within the overall budget and their sum cannot exceed its limit. Parent-category limits include descendant expenses, but parent and child cannot both have limits in the same budget.
- Budgets are informational and never block expense transactions. Overspending is shown as a negative remaining amount and a percentage above 100%.
- Removing a budget archives it; category allocations and historical spending remain available.

### Confirmed investment decisions

- The first investment release uses manual INR-only positions with fixed asset types plus `OTHER`; investment records do not affect account balances or ordinary expense totals.
- Preserve valuation history, allow past valuation dates, and keep only the latest valuation per position/date. Each snapshot stores its invested-amount basis so historical profit/loss remains stable when the current cost basis changes.
- Archive positions without deleting their valuation history and exclude archived positions from active portfolio totals.

### Confirmed card decisions

- Card balances are manually maintained metadata and are not linked to transactions or account balances.
- Credit cards track both statement closing and recurring due days; due days 29-31 clamp to shorter months and return to the configured day in later months.
- Credit limit and outstanding amount apply only to credit cards. Outstanding may exceed the limit. Debit cards omit all credit-only fields.
- Cards are archived rather than deleted, and only optional last-four digits may be stored.

### Confirmed notification decisions

- Persist in-app bill and credit-card due reminders only. Create reminders three days before and on the due date, in `Asia/Kolkata`.
- Skip paid bills and credit cards with zero outstanding. Dismiss unread reminders when bills/cards are archived, subscriptions are paused/cancelled, bills are paid, or card outstanding is cleared; preserve read history.
- Deduplicate scheduled reminders. Overdue, budget/goal, email, push, and WebSocket notifications remain deferred.

## 6. Suggested scope discipline

The source analysis proposes a wide feature set. To keep delivery realistic:

- Treat authentication, accounts, categories, transactions, and a consistent dashboard as the essential first release.
- Build investments, recurring bills, cards, and budgets after the core accounting model is stable.
- Make analytics and insights consumers of the same canonical transaction data.
- Defer payment gateways, bank connectivity, live investment prices, AI insights, and real-time notifications.
- Avoid premature microservices, caching, and complex state management.

