# LuxSpend — Architecture and Repository Structure

## 1. Architecture decision

Use a **modular monolith** initially: one Spring Boot API and one React application, maintained in one Git repository. Keep domains separated internally so they can be independently evolved without introducing distributed-system complexity prematurely.

```text
Browser
  React + TypeScript
       │ HTTPS / JSON REST API
       ▼
Spring Boot 4.x (Java 21)
  Security → Domain modules → Persistence
       │
       ▼
PostgreSQL

Supporting: Flyway migrations, OpenAPI, scheduled jobs, file storage (later)
```

## 2. Repository layout

```text
LuxSpend/
├── luxspend-backend/
│   ├── pom.xml
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/luxspend/backend/
│   │   │   │   ├── LuxSpendBackendApplication.java
│   │   │   │   ├── config/
│   │   │   │   ├── common/
│   │   │   │   │   ├── exception/
│   │   │   │   │   ├── response/
│   │   │   │   │   ├── security/
│   │   │   │   │   └── audit/
│   │   │   │   ├── auth/
│   │   │   │   ├── user/
│   │   │   │   ├── dashboard/
│   │   │   │   ├── transaction/
│   │   │   │   ├── account/
│   │   │   │   ├── category/
│   │   │   │   ├── subscription/
│   │   │   ├── investment/
│   │   │   │   ├── card/
│   │   │   │   ├── goal/
│   │   │   │   ├── budget/
│   │   │   │   ├── analytics/
│   │   │   │   ├── insight/
│   │   │   │   ├── notification/
│   │   │   │   ├── report/
│   │   │   │   ├── support/
│   │   │   │   └── scheduler/
│   │   │   └── resources/
│   │   │       ├── application.properties
│   │   │       └── db/migration/
│   │   └── test/
│   └── .gitignore
├── luxspend-frontend/
│   ├── package.json
│   ├── public/
│   └── src/
│       ├── app/                    # App, router, providers
│       ├── components/layout/      # Shared application shell
│       ├── features/               # Domain pages and feature helpers
│       │   ├── accounts/
│       │   ├── analytics/
│       │   ├── auth/
│       │   ├── budgets/
│       │   ├── cards/
│       │   ├── categories/
│       │   ├── dashboard/
│       │   ├── goals/
│       │   ├── help/
│       │   ├── investments/
│       │   ├── notifications/
│       │   ├── search/
│       │   ├── settings/
│       │   ├── subscriptions/
│       │   ├── support/
│       │   ├── transactions/
│       │   ├── transfers/
│       │   └── not-found/
│       ├── services/               # API client and finance API
│       ├── types/                  # Shared API/domain types
│       ├── utils/                  # Shared formatting/request helpers
│       ├── index.css
│       └── main.tsx
├── docs/
├── .github/workflows/
├── .gitignore
└── README.md
```

The current checkout has `luxspend-backend/` with a Spring Boot 4 application targeting Java 21, PostgreSQL/Flyway setup, authentication/profile APIs, accounts/categories, income/expense transactions, transfers, a dashboard summary API, manually tracked investments with valuation history, safe card metadata and due-date tracking, persisted bill/card notifications, goals with contribution history, monthly budgets, and recurring subscriptions with bill occurrences. The React frontend is organized by domain under `src/features/`; shared API access, domain types, and utilities live under `src/services/`, `src/types/`, and `src/utils/`. Keep feature-specific helpers with their owning feature and shared UI in `src/components/`. Do not create empty placeholder directories solely to match this diagram.

## 3. Backend module conventions

Organize by business capability rather than a repository-wide controller/service/repository split. A typical module can contain:

```text
transaction/
├── TransactionController.java
├── TransactionService.java
├── TransactionRepository.java
├── Transaction.java
├── dto/
├── mapper/
└── specification/
```

- **Controller:** HTTP contract, authentication context, request/response mapping; no business rules.
- **Service:** authorization checks, validation, transaction boundaries, and domain rules.
- **Repository:** persistence operations and focused aggregate queries.
- **Entity:** persistence model; do not serialize entities directly to public API responses.
- **DTO:** stable request and response contract with validation.
- **Specification/query object:** composable filters where dynamic search is needed.
- **Scheduler:** idempotent recurring work; delegate business operations to services.

Use `@Transactional` around operations that must persist multiple related changes atomically. Keep controllers thin and avoid one large service for all finance domains.

## 4. Frontend conventions

Recommended libraries:

- React + TypeScript, React Router for routes.
- TanStack Query for server state, caching, and invalidation.
- Axios for API communication.
- Zustand only for genuinely shared client-side state (for example, transient UI preferences).
- React Hook Form + Zod for forms and client validation; backend remains authoritative.
- Recharts for data visualization.
- Tailwind CSS is a styling recommendation, not a functional requirement.

Feature-first structure:

```text
src/
├── app/                 # App, router, providers
├── components/
│   ├── common/
│   ├── layout/
│   ├── charts/
│   ├── tables/
│   └── forms/
├── features/
│   ├── auth/
│   ├── dashboard/
│   ├── transactions/
│   ├── accounts/
│   ├── categories/
│   ├── investments/
│   ├── subscriptions/
│   ├── cards/
│   ├── goals/
│   ├── budgets/
│   ├── analytics/
│   ├── insights/
│   ├── notifications/
│   └── settings/
├── services/            # API client and shared API utilities
├── hooks/
├── types/
├── utils/
└── styles/
```

Build reusable sidebar, header, stat card, charts, data table, transaction form/filter, goal progress, subscription summary, notification menu, and confirmation dialog components. Include loading, error, and empty states.

## 5. Security and privacy

- Use Spring Security; use a well-reviewed JWT implementation if choosing JWT.
- Hash passwords with BCrypt or the framework's current recommended password encoder.
- Use short-lived access tokens and refresh-token rotation/revocation. Prefer secure, HttpOnly cookie storage for browser refresh credentials; document CSRF protections and deployment assumptions.
- Enforce user ownership in service/repository queries for every user-scoped entity; do not trust a user ID supplied by the browser.
- Validate request DTOs with Jakarta Validation and enforce business invariants in services.
- Use parameterized persistence queries and avoid logging credentials, tokens, full card data, or sensitive financial details.
- Require HTTPS outside local development; configure CORS to allow only intended frontend origins.
- Rate-limit authentication/reset endpoints and audit sensitive account/security changes.
- Store only safe payment-card metadata. Never store CVV, PIN, or full card number.
- Validate and restrict uploaded receipt file size/type; store files outside the public web root. Add malware scanning and signed access if attachments are enabled.
- Keep secrets in environment/secret-management configuration, not source control.

## 6. Data and API conventions

- Prefix endpoints with `/api/v1`.
- Use DTOs and a consistent error response (for example, problem details).
- Use ISO-8601 dates/timestamps and explicitly define timezone handling.
- Use `BigDecimal` / PostgreSQL `NUMERIC` for money, never binary floating point.
- Use UUID identifiers for externally addressed records.
- Paginate potentially large lists and whitelist allowed sort fields.
- Add Flyway migrations as the schema source of truth.
- Return dashboard and analytics aggregates from the backend.
- Document API operations with OpenAPI.

## 7. Operations and evolution

- Start with a single deployable backend and PostgreSQL database.
- Add application logs, health checks, and basic metrics before production.
- Use GitHub Actions for backend build/tests and frontend lint/typecheck/tests when the frontend exists.
- Consider Docker Compose for local PostgreSQL and application development.
- Do not split into microservices until team size, deployment scale, or domain boundaries justify the operational cost.
- Defer caching until measured query performance identifies a need.

