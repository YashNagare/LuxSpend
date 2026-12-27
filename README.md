<div align="center">

# ✦ LuxSpend

### Your financial life, brought into focus.

An evolving personal finance workspace for tracking money with clarity — from everyday spending to long-term goals.

[![Backend CI](https://github.com/YashNagare/LuxSpend/actions/workflows/backend.yml/badge.svg)](https://github.com/YashNagare/LuxSpend/actions/workflows/backend.yml)
[![Frontend CI](https://github.com/YashNagare/LuxSpend/actions/workflows/frontend.yml/badge.svg)](https://github.com/YashNagare/LuxSpend/actions/workflows/frontend.yml)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.0-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-149ECA?logo=react&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)

[Explore the product](#-the-product) · [Run locally](#-get-started) · [Read the docs](#-project-docs)

</div>

---

## ◈ The product

LuxSpend is a multi-user personal finance application built around a simple idea: a useful picture of your finances starts with data you can trust. It brings accounts, transactions, budgets, goals, subscriptions, and more into one connected workspace.

| Track | Understand | Stay on top of |
|:--|:--|:--|
| Accounts, income, expenses & transfers | Dashboards, analytics & insights | Bills, card due dates & reminders |
| Investments & valuation history | Search & transaction exports | Budgets, goals & contributions |

**This is an active project.** The backend and frontend already implement the capabilities described below; bank connections, live investment pricing, email/push notifications, and other integrations are not implied.

## ◈ How it fits together

```mermaid
flowchart LR
    Browser["React + TypeScript<br/>LuxSpend UI"] -->|"REST / JSON · access token · CSRF"| API["Spring Boot API<br/>/api/v1"]
    API --> DB[("PostgreSQL<br/>Flyway-managed schema")]
    API --> Jobs["Scheduled reminders<br/>and bill occurrences"]
```

The backend is a modular monolith. It owns authentication, financial rules, persisted data, and aggregate calculations; the frontend presents those APIs and does not invent canonical financial totals.

## ◈ Built for clarity

- **A connected money tracker** — accounts, transactions, transfers, budgets, and monthly views.
- **More than day-to-day spending** — manually tracked investments, goals, recurring subscriptions, and bill occurrences.
- **Actionable visibility** — dashboard summaries, period analytics, deterministic insights, search, CSV export, and in-app reminders.
- **Security-conscious by design** — user-scoped APIs, short-lived access tokens, rotating HttpOnly refresh cookies, and CSRF protection for state-changing requests.
- **Deliberate boundaries** — INR-only account and ledger activity; no bank syncing, live market data, or storage of full card details.

## ◈ Get started

### 1. Start the backend

```powershell
cd luxspend-backend
Copy-Item .env.example .env
```

Set a local `POSTGRES_PASSWORD` in `.env`, then start PostgreSQL:

```powershell
docker compose up -d
```

Set the application environment variables and start Spring Boot. The backend README has the full PowerShell setup for the database connection, a random JWT signing secret, and the frontend origin.

```powershell
mvn spring-boot:run
```

### 2. Start the frontend

In a second terminal:

```powershell
cd luxspend-frontend
npm ci
Copy-Item .env.example .env
npm run dev
```

The UI is served by Vite, and the default API base URL is `http://localhost:8080/api/v1`. Configure the backend to trust the frontend origin and keep cookie settings appropriate for local development.

> **Security:** local example settings are for development only. Never reuse example credentials or local secrets in a deployed environment.

## ◈ Project docs

| Guide | What you'll find |
|:--|:--|
| [Product requirements](docs/product-requirements.md) | Product goals, users, and functional scope |
| [Architecture](docs/architecture.md) | Application boundaries and repository structure |
| [Data model](docs/data-model.md) | Financial entities, ownership, and domain rules |
| [API design](docs/api-design.md) | REST resource and endpoint outline |
| [Roadmap](docs/roadmap.md) | Delivery stages and quality strategy |
| [Frontend guide](luxspend-frontend/README.md) | UI capabilities, setup, and validation |
| [Backend guide](luxspend-backend/README.md) | API setup, security, and financial semantics |

---

<div align="center">

<sub>Designed to make the numbers clearer — and the next decision easier.</sub>

</div>
