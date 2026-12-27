# LuxSpend

LuxSpend is a planned personal finance management application. This repository is organized as a single Git repository containing separate backend and frontend applications:

```text
LuxSpend/
├── luxspend-backend/       # Java 21, Spring Boot 4.x, Maven
├── luxspend-frontend/      # React, TypeScript, npm
├── docs/                   # Product, architecture, data, API, and delivery docs
├── .github/                # Optional CI workflows and repository templates
├── .gitignore
└── README.md
```

The backend now includes PostgreSQL/Flyway foundations, authentication/profile APIs, user-owned accounts/categories, income/expense transactions, transfers, an aggregate dashboard summary, manually tracked investments with valuation history, safe card metadata and due-date tracking, in-app bill/card notifications, goals with contribution history, monthly budgets, and recurring subscriptions with bill occurrences. The frontend and remaining finance capabilities are planned; the dashboard reference image is not evidence that those features have already been implemented.

## Documentation

- [Product and functional requirements](docs/product-requirements.md)
- [Architecture and repository structure](docs/architecture.md)
- [Data model and financial rules](docs/data-model.md)
- [REST API outline](docs/api-design.md)
- [Delivery roadmap and quality plan](docs/roadmap.md)
- [LuxSpend Backend Developer custom agent](.github/agents/luxspend-backend.agent.md)
- [LuxSpend Frontend Developer custom agent](.github/agents/luxspend-frontend.agent.md)

## Recommended product direction

Build a secure, multi-user personal finance manager as a **modular monolith** with a REST API. Start with authentication, accounts, categories, income and expenses, then build dashboard summaries from persisted transactions. Investments, cards, reporting, notifications, and advanced insights can follow in staged releases.

## Technology

| Area | Planned technology |
|---|---|
| Backend | Java 21, Spring Boot 4.x, Spring Security, Spring Data JPA, Hibernate |
| Database | PostgreSQL, Flyway migrations |
| Frontend | React, TypeScript, React Router |
| Frontend data and forms | TanStack Query, Axios, React Hook Form, Zod |
| Charts and styling | Recharts; Tailwind CSS (recommended) |
| API documentation | OpenAPI / Swagger |
| Testing | JUnit, Mockito, Spring integration tests, Testcontainers, Vitest, React Testing Library |
| Build and automation | Maven, npm, GitHub Actions (recommended) |

Confirm library versions against Spring Boot 4.x compatibility before adding dependencies.

## Local development

Backend:

```shell
cd luxspend-backend
mvn spring-boot:run
```

Start PostgreSQL with `luxspend-backend/compose.yaml`, configure database and JWT environment variables, then run `mvn spring-boot:run` from `luxspend-backend/`. See the [backend README](luxspend-backend/README.md) for setup details. The first dashboard summary is available at `GET /api/v1/dashboard/summary`; the frontend and additional dashboard widgets remain planned work.

## Scope note

The reference dashboard shows example account, expense, investment, goal, subscription, category, notification, and recent transaction summaries. It does not establish that authentication, persistence, transaction CRUD, bank integrations, live market pricing, notification delivery, or exports exist. The documents distinguish the visible concept from recommended product scope.
