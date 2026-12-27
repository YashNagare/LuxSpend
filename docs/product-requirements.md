# LuxSpend — Product and Functional Requirements

## 1. Product summary

LuxSpend is a planned personal finance management application for recording and understanding a user's financial activity. It combines expense and income tracking with account balances, investments, goals, recurring bills, cards, budgets, reports, and notifications.

The supplied dashboard reference is visually inspired by a personal-finance dashboard and contains sample data. The figures and features are illustrative. This document describes intended functionality; it does not claim that the features have been implemented.

## 2. Goals and principles

- Give users a reliable, consolidated view of their finances.
- Make transaction capture, review, filtering, and correction straightforward.
- Keep account balances and financial summaries internally consistent.
- Treat financial data as private and isolate every user's records.
- Calculate summaries on the backend from canonical records.
- Deliver a useful expense-tracking MVP before expanding into advanced modules.
- Prefer manual data entry in the first version; bank and market integrations are future scope.

## 3. User roles and assumptions

- **Personal user:** manages their own accounts and financial records.
- **Support/admin role:** optional future role for operational support; access to personal financial data must be limited, authorized, and audited.
- Each financial record belongs to an authenticated user.
- A user may set a preferred currency, timezone, date format, and default account.
- Release 1 supports INR only. Store currency explicitly so additional currencies can be added later; do not silently convert or aggregate unsupported currencies.

## 4. Functional scope

### 4.1 Authentication and profile

- Register, log in, log out, and retrieve/update the current user's profile.
- Securely hash passwords.
- Support access-token and refresh-token flows, including refresh-token rotation and revocation.
- Allow users to change their password; changing it revokes all active refresh sessions.
- Defer password reset and email verification until an email delivery approach is selected. New accounts can sign in immediately.
- Active-session review and per-session revocation are later enhancements; logout revokes the current refresh session.
- Enforce authorization and user ownership on every operation.
- Two-factor authentication is a later enhancement, not an MVP dependency.

### 4.2 Dashboard

The dashboard presents a consolidated financial overview:

- **Account balance:** consolidated active-account balance, account selector, account-specific balance, and comparison with a prior period.
- **Monthly expenses:** selected-period total, previous-period comparison, trend chart, and navigation to the underlying transactions.
- **Investments:** invested amount, estimated current value, profit/loss, and portfolio trend.
- **Goals:** target, saved amount, remaining amount, and completion progress.
- **Recent transactions:** latest transactions with amount, type, category, merchant/description, date, and payment method.
- **Top categories:** category totals and percentage distribution for a selected period.
- **Subscriptions:** active recurring commitments, next due items, and monthly cost summary.
- Date/period controls should use one shared reporting period so displayed comparisons do not contradict one another.

Prefer one dashboard summary API response initially. Return only what the dashboard needs; do not download all transactions for client-side aggregation.

The initial backend summary returns active account balances, month-to-date expenses against the same elapsed dates in the previous month, a six-month expense trend, top expense categories, and the five most recent income, expense, or transfer activities. It also includes the current investment portfolio summary, up to five active goals, and active subscription count, estimated monthly cost, and up to five upcoming bills.

The backend additionally provides user-scoped period analytics, deterministic spending insights, cross-domain search, display preferences (while keeping currency/timezone fixed for Release 1), and user-only support tickets. Administrative support access, staff replies, advanced notification types, and PDF reports remain outside the current backend implementation.

### 4.3 Accounts

- Create, view, update, deactivate, and (where safe) delete bank, cash, or other financial accounts.
- Support multiple accounts and consolidated balance display.
- Store account name/nickname, institution, type, currency, opening balance, and status.
- Show account transaction history and filter transactions by account.
- Treat opening balances and transfers explicitly. Never calculate balances by summing all transaction amounts without applying transaction semantics.
- Do not imply that balances are synchronized with a bank; manual tracking is the first-release assumption.

### 4.4 Transactions: expenses, income, transfers, and investment activity

Use a shared transaction domain with explicit types rather than a table dedicated only to expenses.

**Create and manage**

- Create, view, update, and delete or archive transactions.
- Supported types: `INCOME`, `EXPENSE`, `TRANSFER`; investment activity should be linked to the investment domain and classified so it is not ordinary consumption.
- Capture amount, title/description, transaction date, category/subcategory, merchant, account, payment mode, notes, and optional receipt attachment.
- Support payment modes such as cash, UPI, card, bank transfer, and other.
- Validate amount, date, category, account ownership, and applicable type-specific fields.

**Discover and export**

- Paginate and sort transaction results.
- Search description and merchant.
- Filter by type, date range, category, subcategory, payment mode, account, and amount range.
- View transaction details and category-grouped results.
- Export CSV first; PDF statements can follow.
- Provide delete confirmation in the UI. Soft deletion or archival is preferable where historical integrity matters.

**Income**

- Record, edit, remove/archive, categorize, filter, and report income.
- Include income in cash-flow and savings calculations, but not in expense totals.

### 4.5 Categories and subcategories

- Provide user-appropriate expense and income categories and optional subcategories.
- Allow users to create and manage custom categories.
- Seed useful examples such as Food & Grocery, Shopping, Travel, Bills & Subscriptions, Salary, and Miscellaneous.
- Associate transaction types with valid categories so income and expense classifications remain meaningful.
- Do not treat investments as ordinary consumption categories in expense reports.

### 4.6 Bills and subscriptions

- Create, edit, pause, cancel, and archive recurring subscriptions.
- Store name, expected amount, currency, frequency, start date, recurrence anchor, next due date, and status.
- Support daily, weekly, monthly, quarterly, half-yearly, and yearly frequencies where appropriate.
- Track payment occurrences as bill records with `UPCOMING`, `PENDING`, `PAID`, or `OVERDUE` status.
- Show monthly/annualized cost, active count, most expensive item, and spending trend.
- Generate due dates using a scheduled process, not as a side effect of API reads. Keep one upcoming occurrence per active subscription and catch up all missed dates after scheduler downtime.
- Derive unpaid statuses from date: `UPCOMING` before the due date, `PENDING` on the due date, and `OVERDUE` after it. `PAID` is set by the payment action.
- Preserve the original monthly/yearly recurrence day when shorter months require clamping (for example, Jan 31 → Feb 28 → Mar 31).
- A bill payment requires an account and expense category and creates one linked expense transaction and ledger entry atomically. The actual paid amount may differ from the expected amount; payment date defaults to today but may be entered if not in the future.
- Identical payment retries return the existing transaction; reuse with different payment details conflicts. Bill-linked transactions cannot be edited or archived through the general transaction endpoints.
- Pausing archives the future unpaid occurrence; resuming skips paused dates and generates the next future date. Cancellation retains paid/past-due history and archives future unpaid occurrences. Editing a subscription updates its future unpaid occurrence but preserves paid and past occurrences.
- Reminders are deferred to the notification module. Automatic payment execution is out of scope.

### 4.7 Investments

- Add, update, archive/delete, and list investment positions.
- Track asset type (for example mutual fund, stock, fixed deposit, gold, cryptocurrency, recurring deposit, or other), name, purchase date, invested amount, units (optional), and manually updated current value.
- Calculate profit/loss as current value minus invested amount and ROI as profit/loss divided by invested amount, multiplied by 100.
- Show portfolio total, category distribution, performance history, and investment activity.
- Support investment transactions and optional dividend/interest records as a later increment.
- Use manual current-value updates initially. Live market prices, brokerage connections, and financial advice are not initial-release scope.

The initial backend supports INR-only, manually tracked positions with the fixed asset types `MUTUAL_FUND`, `STOCK`, `FIXED_DEPOSIT`, `GOLD`, `CRYPTOCURRENCY`, `RECURRING_DEPOSIT`, and `OTHER`. Positions are tracking-only and do not change account balances or ordinary expense totals. Invested amount must be positive; current value may be zero; optional units must be positive. Purchase and valuation dates cannot be future dates, and a valuation cannot predate purchase. Valuations accept past dates and preserve the invested amount snapshot used for historical profit/loss; a new value on the same date replaces that date's snapshot. A position can be archived while its valuation history is retained; archived positions are excluded from active portfolio totals and the dashboard includes the active portfolio summary. Investment transactions, dividends/interest, and live pricing remain later work.

### 4.8 Cards

- Store card metadata for debit and credit cards: issuer, nickname, type, optional last four digits, billing cycle, due date, credit limit, and outstanding amount.
- Show card-related transactions and spending summaries.
- Never store CVV, PIN, full card number, or other authentication secrets.
- Treat a card record as metadata; it is not a payment processor or bank connection.

The initial backend stores cards as manual INR metadata, without account/transaction linkage. Credit cards require a statement closing day, recurring due day-of-month, positive credit limit, and manually maintained nonnegative outstanding amount; the outstanding amount may exceed the limit and utilization may exceed 100%. Debit cards do not have credit-cycle, limit, or outstanding fields. The next due date is derived from the due day in `Asia/Kolkata`, clamped to the last day of shorter months and restored to the configured day in later months. Only optional last-four digits are accepted. Deleting a card archives it; bill/card due reminders are implemented, while card analytics remain future work.

### 4.9 Goals

- Create, view, update, complete, archive, and delete financial goals.
- Store name, target amount, optional target date, current status, and contribution history.
- Add and withdraw contributions with an auditable history.
- Display collected amount, remaining amount, and completion percentage.
- Notify when a goal is reached.
- Optional future feature: calculate suggested monthly savings from remaining amount and time to target.
- Goal progress is informational and does not change account balances. Saved amount is derived from contribution and withdrawal events. Contributions may exceed the target; completion is automatic at or above target and reopens if withdrawals reduce savings below target. Contribution dates are user-entered and cannot be future dates; withdrawals cannot make savings negative on the selected date. Contribution requests require an idempotency key.

### 4.10 Budgets

Recommended addition even though it is not clearly shown in the reference image:

- Create a monthly overall budget and optional category-specific limits.
- Show actual spending, remaining amount, and utilization.
- Compare budget with actual expenses for the selected period.
- Notify at a configurable threshold (for example 80%) and when a limit is exceeded.
- Ensure transfers and investment purchases are excluded from consumption budgets unless the user explicitly configures otherwise.
- The initial backend supports one informational calendar-month budget per user. Category limits are allocations within the overall limit; parent-category limits include descendant expenses, and overlapping parent/child limits are not allowed. Overspending never blocks expense entry, and deleting a budget archives it.

The initial subscriptions/bills backend supports recurring subscriptions, generated occurrences, status lifecycle, and atomic expense-linked bill payments. Persisted in-app due reminders are implemented; subscription-specific analytics remain future work.

### 4.11 Analytics and insights

**Analytics** presents measurements and comparisons:

- Monthly/yearly expenses and income-versus-expenses.
- Category, account, payment-mode, merchant, and subscription analysis.
- Savings and investment trends.
- Period presets: last 7 days, last 30 days, this month, last month, this quarter, this year, and custom range.
- Charts may include monthly bar charts, category pie/donut charts, cash-flow lines, account balance areas, and investment distributions.
- Backend returns aggregate data; React renders it.

**Insights** explain patterns in plain language:

- Highest/lowest spending category and highest spending day/month.
- Average daily/monthly expenses and savings rate.
- Month-over-month comparisons.
- Frequent merchants and subscription cost analysis.
- Rule-based unusual-spending and category-change observations.
- Start with deterministic rules and transparent period definitions. AI-generated insights are future scope.

### 4.12 Notifications

- Store and display upcoming bill, subscription renewal, credit-card due date, budget threshold, unusual-spending, and goal-completion notifications.
- List/filter notifications, show unread count, mark one/all as read, and delete/dismiss.
- Use scheduled processing with duplicate prevention.
- In-app persistence is the first release. Email, push, and WebSocket delivery can be added later with user preferences.

The initial backend persists in-app bill and credit-card due reminders only. A daily job creates reminders three days before and on the due date, using `Asia/Kolkata`; it uses stable deduplication keys. Paid bills, archived bills, paused/cancelled subscriptions, zero-outstanding cards, and archived cards suppress reminders; related unread reminders are dismissed automatically while read notifications remain in history. Overdue reminders, budget/goal notifications, preferences, email, push, and WebSocket delivery remain future work.

### 4.13 Global search

- Search transactions, merchants, categories, accounts, cards, investments, subscriptions, and goals.
- Return resource type and enough identifying context to navigate to the result.
- Begin with indexed PostgreSQL queries; add PostgreSQL full-text search if usage warrants it.
- Search is always scoped to the authenticated user.

### 4.14 Settings, help, support, and monetization

- Profile and application settings: currency, date format, timezone, theme, language, default account/payment mode, and notification preferences.
- Help center: static FAQs and short usage/security guides are sufficient initially.
- Support: allow users to submit and track a request; define handling and access controls before staff can inspect user data.
- Optional PRO tier: advanced analytics, exports, unlimited goals, and enhanced reports. Defer payment gateway, entitlement enforcement, and plan billing until product validation.

## 5. End-to-end workflows

### Add an expense

1. User submits a validated form.
2. Frontend sends an authenticated request.
3. Backend resolves the authenticated user and verifies account/category ownership.
4. Service validates business rules and persists the transaction.
5. Backend returns a transaction DTO.
6. Frontend refreshes transaction and dashboard queries.
7. Dashboard, category totals, and reports reflect the same canonical record.

### Pay a recurring bill

1. Scheduled job creates a due bill occurrence once and maintains the next upcoming occurrence.
2. The future notification module may create a reminder for the occurrence.
3. User marks it paid and selects an account and expense category.
4. Backend atomically updates bill status and creates or links one expense and ledger entry.
5. Repeated payment requests do not create duplicate bills or expenses.

### Contribute to a goal

1. User creates a contribution or withdrawal.
2. Backend validates positive amount and goal ownership.
3. Contribution history is persisted.
4. Current saved amount and progress are recalculated.
5. A goal-completed notification is created when the target is reached.

### Load the dashboard

1. Frontend requests a summary for a reporting period.
2. Security resolves the current user.
3. Backend aggregation queries calculate balances and metrics from canonical records.
4. API returns a dashboard DTO with consistent period boundaries and currency amounts.
5. Frontend renders summary cards, charts, and recent transactions.

## 6. Acceptance principles

- A user cannot read or modify another user's data by changing an identifier.
- Amounts use decimal arithmetic and are validated server-side.
- Transfers do not change net worth or count as income/expense; they move value between accounts.
- Investment purchases do not count as ordinary consumer expenses.
- Dashboard totals reconcile with the underlying filtered records and clearly state the selected period/currency.
- Repeated requests and scheduled jobs do not create duplicate financial records.
- Lists are paginated; filters, sorting, and dates have documented semantics.
- Empty states, loading states, validation errors, and API failures are represented explicitly in the UI.

## 7. Out of scope for the first release

- Automatic bank synchronization or payment execution.
- Live market prices or broker integrations.
- Tax, investment, or financial advice.
- AI-generated recommendations.
- Real-time push/WebSocket delivery.
- Paid-plan billing and payment gateway.

