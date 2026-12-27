# LuxSpend — Data Model and Financial Rules

## 1. Modeling principles

- Every user-owned row is scoped to an owner, directly or through a parent with an enforced ownership check.
- Use UUID primary keys for externally addressable records.
- Store money as `NUMERIC(19,2)` (or a suitable precision/scale for the supported currencies) and map to Java `BigDecimal`.
- Store transaction date as `DATE`; store event/audit timestamps as `TIMESTAMPTZ`/`Instant`. Interpret user-facing periods with the user's timezone.
- Use Flyway versioned migrations. Avoid relying on Hibernate schema auto-update outside local experimentation.
- Prefer status/archival fields for financial history; define deletion behavior and referential integrity explicitly.
- Add indexes based on actual query patterns and verify with `EXPLAIN ANALYZE`.

## 2. Core tables

| Table | Purpose and key data |
|---|---|
| `users` | Profile, email, password hash, status, created/updated timestamps |
| `roles`, `user_roles` | Optional role-based authorization |
| `refresh_tokens` | Hashed/revocable refresh token metadata, expiry, user/session |
| `user_settings` | Currency, timezone, date format, theme, defaults, notification preferences |
| `accounts` | User-owned bank/cash accounts, institution/nickname, type, currency, opening balance, status |
| `categories` | User-defined or seeded categories, applicable transaction type, optional parent |
| `transactions` | Canonical income and expense entries; amount, date, account, category, merchant, notes, status |
| `transfers` | One user-owned movement between two distinct accounts |
| `account_ledger_entries` | Signed account activity for income, expenses, and transfer legs |
| `transfer_idempotency` | Per-user idempotency keys and request hashes for transfer creation |
| `transaction_attachments` | Private receipt metadata/storage key, type, size |
| `cards` | Safe card metadata only; issuer, nickname, type, last four (optional), limit/outstanding, cycle/due date |
| `investments` | Investment position metadata, asset type, invested amount, current value, units and dates |
| `investment_transactions` | Buy/sell/interest/dividend events associated with an investment/account as applicable |
| `goals` | User-owned savings target and optional target date; status is derived from progress |
| `goal_contributions` | Append-only, dated contribution/withdrawal history for a goal |
| `goal_contribution_idempotency` | Per-user idempotency keys and request hashes for goal events |
| `subscriptions` | Recurring provider, amount, cadence, next billing date, status |
| `bills` | Individual due occurrences/payment status linked to a subscription |
| `budgets` | User-owned calendar-month overall spending limit |
| `budget_category_limits` | Optional expense-category allocations within a budget |
| `notifications` | User, type, message/reference, created/read/dismissed state, deduplication key |
| `user_settings` | User display preferences and optional user-owned defaults |
| `support_tickets` | User-submitted support requests and status; access-controlled |
| `audit_logs` | Selected security and sensitive domain events; avoid storing unnecessary financial detail |

This is a recommended logical model, not a complete existing schema. Current migrations also create dedicated `transfers`, `account_ledger_entries`, `investments`, `investment_valuations`, `cards`, `goals`, `goal_contributions`, `goal_contribution_idempotency`, `subscriptions`, `bills`, and `notifications` tables. Other entities are added incrementally as their features are implemented.

## 3. Important relationships

```text
User 1 ── * Account
User 1 ── * Category
User 1 ── * Transaction
Account 1 ── * Transaction
Category 1 ── * Transaction (optional)
User 1 ── * Transfer
Transfer 1 ── 2 AccountLedgerEntry (one debit and one credit)
Transaction 1 ── 1 AccountLedgerEntry
Transaction 1 ── * Attachment
User 1 ── * Card
User 1 ── * Investment 1 ── * InvestmentTransaction
User 1 ── * Goal 1 ── * GoalContribution
User 1 ── * GoalContributionIdempotency
User 1 ── * Subscription 1 ── * Bill
Bill 0..1 ── 1 ExpenseTransaction (the linked payment)
User 1 ── * Budget 1 ── * BudgetCategory
User 1 ── * Notification
```

Transfers use a dedicated record and exactly two ledger entries: one debit from the source account and one credit to the destination. Both entries must be created, updated, or archived atomically. Validate both active accounts belong to the authenticated user. Transfers are not income or expenses.

## 4. Transaction shape

Suggested transaction fields:

| Field | Suggested type | Notes |
|---|---|---|
| `id` | UUID | Primary key |
| `user_id` | UUID | Owner; required |
| `account_id` | UUID | Account affected; required except where domain rules allow otherwise |
| `category_id` | UUID | Optional/required based on type and product rules |
| `transfer_id` | UUID | Not used for income/expense transactions; transfers have a dedicated record |
| `type` | Enum/string | `INCOME`, `EXPENSE`, `TRANSFER` |
| `amount` | NUMERIC(19,2) | Positive magnitude; direction comes from type/leg |
| `currency` | CHAR(3) | ISO currency code; avoid silent cross-currency sums |
| `description` | VARCHAR | User-visible title |
| `merchant` | VARCHAR | Optional searchable merchant |
| `transaction_date` | DATE | User-facing financial date |
| `payment_mode` | Enum/string | Cash, UPI, card, bank transfer, other |
| `notes` | TEXT | Optional |
| `status` | Enum/string | For example posted, pending, archived |
| `created_at`, `updated_at` | TIMESTAMPTZ | Audit timestamps |

Investment activity should be modeled in the investment domain and linked to cash movement as appropriate; it must not be added to consumer expense totals by default.

## 5. Financial calculation rules

Define these rules once in backend domain/query logic and reuse them across dashboard, reports, and exports:

- **Expense total:** sum posted `EXPENSE` transactions in the selected date range and currency.
- **Income total:** sum posted `INCOME` transactions in the selected date range and currency.
- **Net savings / cash flow:** income minus expenses. State explicitly whether investment contributions are excluded or separately shown.
- **Account balance:** opening balance plus signed, non-archived account ledger entries. Income and transfer credits increase balances; expenses and transfer debits decrease them. Opening balance may be changed only before any ledger activity exists.
- **Consolidated balance:** sum eligible active-account balances only when currencies match; otherwise convert using an explicitly defined exchange-rate source or show per-currency totals.
- **Transfer:** not income or expense; does not change consolidated net worth when both legs are accounted for.
- **Investment P/L:** current value minus invested amount.
- **Investment ROI:** `(current value - invested amount) / invested amount * 100`; guard against zero invested amount.
- **Goal progress:** `saved amount / target amount * 100`; target must be positive, and overfunding is shown without capping progress.
- **Goal remaining:** `max(target amount - saved amount, 0)`.
- **Budget utilization:** eligible expenses divided by budget limit times 100; handle zero/missing budget.
- **Subscription annualized cost:** normalize cadence to annual and divide for monthly estimate. Preserve original cadence and amount.
- **Dashboard subscription monthly estimate:** daily amounts use 365 days/year and weekly amounts use 52 weeks/year; monthly, quarterly, half-yearly, and yearly amounts are divided by 1, 3, 6, and 12 respectively. Round each cadence aggregate to two decimal places before summing. This estimate is informational and does not change bill or expense records.
- **Period comparison:** compare equivalent date ranges and use one source of truth for the displayed percentage. The initial dashboard compares month-to-date with the same dates in the previous month (clamped to month-end); when the prior amount is zero, percentage change is unavailable (`null`).

Goal saved amount is the sum of contributions minus withdrawals. It does not affect account balances. Contributions may exceed the target and progress is not capped; status is `COMPLETED` when saved amount is at least the target, `ACTIVE` below it, and `ARCHIVED` when archived. A withdrawal must not make the date-scoped saved amount negative.

Subscription recurrence uses the initial due date as an immutable calendar anchor. Month-based recurrence dates are calculated from that anchor so a short month does not permanently shift later dates. The scheduler maintains one upcoming bill, catches up missed occurrences, and relies on a unique active `(subscription_id, due_date)` constraint for retry safety. Bill unpaid status is derived from due date in `Asia/Kolkata`; payment atomically creates a standard expense transaction and its debit ledger entry, then links the transaction to the bill. A unique transaction link and bill row lock make payment retries safe. Expected and paid amounts are stored separately. Pausing or cancellation archives future unpaid bill rows; resume selects the next anchored date after today rather than generating paused-period bills. Archiving a paid occurrence never archives or reverses its linked expense. Paid and past-due occurrences remain historical records.

Investments are INR-only tracking positions and do not affect account ledgers or ordinary expense totals. Each position requires a positive invested amount and has dated valuation snapshots that store both current value and the invested amount used for that snapshot's P/L and ROI. Current position P/L uses its current invested amount and latest valuation. At most one valuation exists per position/date; a same-date update replaces the snapshot. Valuation dates may be backdated but cannot precede purchase or be future-dated. Archiving a position preserves snapshots and excludes it from active portfolio aggregates.

Cards are INR-only metadata and do not affect account ledgers. Debit cards have no credit-cycle fields. Credit cards require statement and due days from 1 to 31, a positive limit, and a nonnegative manually tracked outstanding amount; exceeding the limit is valid. Next due date is derived using the `Asia/Kolkata` current date; days 29-31 clamp to month-end and return to the configured day in following months. Only last four digits may be stored. Archiving preserves the card metadata.

Notifications reference one bill or card and are scoped to the same owner through composite foreign keys. A unique `(user_id, deduplication_key)` constraint prevents duplicate scheduled reminders. Read and dismissal timestamps preserve notification history; domain events dismiss only unread reminders when they become stale.

User settings are one row per user; theme/date format are display preferences, while Release 1 currency and timezone remain fixed to INR and `Asia/Kolkata`. An optional default account must belong to the same user. Support tickets are user-owned, retain their original text and timestamps, and are accessible only through self-service APIs; staff access is not implemented.

Budgets use calendar-month expense totals. Category limits are portions of the overall amount; their sum cannot exceed it. Parent-category limits include descendant expenses, and a budget cannot configure limits for both a category and one of its descendants. Overspending is recorded and reported but never blocks an expense.

The analysis' sample dashboard numbers (for example, ₹8,98,450 balance and ₹24,093 monthly expenses) are reference values only and must not be seeded as real user data.

## 6. Recurrence, idempotency, and consistency

- Transfer creation requires an `Idempotency-Key`; an identical retry returns the original transfer, while reuse with a different request returns a conflict.
- Create or update the transfer and its paired ledger entries in one database transaction. Archiving a transfer archives both entries together.
- Goal contributions and withdrawals are append-only, lock the goal while validating/saving, and require an `Idempotency-Key` to prevent duplicate events on retries.

- A scheduler should create bill occurrences based on due dates and recurrence rules, not on API reads.
- Give each occurrence a stable uniqueness constraint (for example subscription plus scheduled due date).
- Use an idempotency key or unique bill/payment relationship to prevent duplicate expense creation on retries.
- Update bill status and create/link a payment transaction in one database transaction.
- Use database constraints for invariants that must hold under concurrency.
- Prefer storing auditable goal contribution events and deriving the saved total, or update an aggregate atomically with the event. Do not allow the displayed aggregate to drift silently.

## 7. Indexing and integrity

Potential starting indexes (refine from query plans):

```sql
CREATE INDEX idx_transactions_user_date
    ON transactions (user_id, transaction_date DESC);

CREATE INDEX idx_transactions_user_type_date
    ON transactions (user_id, type, transaction_date DESC);

CREATE INDEX idx_transactions_user_category_date
    ON transactions (user_id, category_id, transaction_date DESC);

CREATE INDEX idx_bills_status_due_date
    ON bills (status, due_date);
```

Also consider unique constraints for normalized user email, recurring bill occurrence keys, and transfer references. Use foreign keys and check constraints where practical. Indexes must align with query predicates and not be copied blindly.

