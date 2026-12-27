<div align="center">

# ✦ LuxSpend / Frontend

### A clear, responsive interface for your financial world.

React and TypeScript client for the LuxSpend personal finance platform.

[![Frontend CI](https://github.com/YashNagare/LuxSpend/actions/workflows/frontend.yml/badge.svg)](https://github.com/YashNagare/LuxSpend/actions/workflows/frontend.yml)
![React](https://img.shields.io/badge/React-19-149ECA?logo=react&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?logo=vite&logoColor=white)

[Features](#-experience) · [Quick start](#-launch-the-interface) · [Validation](#-quality-checks)

</div>

---

## ◈ Experience

The interface is built around backend-owned financial data and focused workflows:

| Workspace | What you can do |
|:--|:--|
| **Overview** | See dashboard summaries and recent activity |
| **Transactions** | Search, filter, manage income and expenses, and export filtered results to CSV |
| **Accounts & categories** | Manage the building blocks of your financial activity |
| **Transfers** | Record transfers between active accounts with safe retry behavior |
| **Investments** | Track manual INR positions, valuations, and archived history |
| **Goals** | Manage progress and dated contributions or withdrawals |
| **Subscriptions & bills** | Maintain recurring services, due bills, and payments |
| **Cards & budgets** | Track safe card metadata and informational monthly budgets |
| **Notifications** | Review backend-generated bill and card reminders |
| **Insights & settings** | Explore analytics, user-scoped search, persisted preferences, and support tickets |

Authentication, protected routes, current-user loading, and profile display-name updates are integrated with the backend. The Help & FAQ page describes current tracking behavior; support workflows do not include staff/admin tools.

## ◈ Built to work with the API

- Feature routes load on demand and include an application-level rendering fallback and keyboard-accessible skip link.
- TanStack Query manages server state; the shared Axios client reads its API origin from `VITE_API_BASE_URL`.
- Access tokens stay in memory. Refresh credentials are held in HttpOnly backend cookies.
- Mutations refresh affected server queries. The backend remains authoritative for balances, validations, analytics, reminders, and lifecycle rules.
- Card forms never request full card numbers, CVV, or PIN.

## ◈ Launch the interface

Requirements: Node.js 22 (the version used by frontend CI) and a running LuxSpend backend.

```powershell
npm ci
Copy-Item .env.example .env
npm run dev
```

The default API origin is `http://localhost:8080/api/v1`. To use another backend, set `VITE_API_BASE_URL` in `.env`. The backend must allow the frontend origin and be configured for the matching local cookie behavior.

## ◈ Quality checks

```powershell
npm run lint
npm run test
npm run build
```

| Command | Result |
|:--|:--|
| `npm run lint` | Checks frontend code with Oxlint |
| `npm run test` | Runs the Vitest and React Testing Library suite |
| `npm run build` | Type-checks and creates the production Vite build |
| `npm run dev` | Starts the local Vite development server |

GitHub Actions runs lint, tests, and a production build for frontend changes and pull requests.

## ◈ Related docs

- [Repository overview](../README.md)
- [Backend setup and API behavior](../luxspend-backend/README.md)
- [Product requirements](../docs/product-requirements.md)
- [Architecture](../docs/architecture.md)
