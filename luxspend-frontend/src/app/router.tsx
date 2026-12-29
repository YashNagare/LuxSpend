import { Navigate, Outlet, Route, Routes } from 'react-router-dom'
import { lazy, Suspense } from 'react'
import { AppShell } from '../components/layout/AppShell'
import { NotFoundPage } from '../features/not-found/NotFoundPage'
import { useAuth } from '../features/auth/authState'

const LoginPage = lazy(() => import('../features/auth/pages/LoginPage').then((module) => ({ default: module.LoginPage })))
const RegisterPage = lazy(() => import('../features/auth/pages/RegisterPage').then((module) => ({ default: module.RegisterPage })))
const ProfilePage = lazy(() => import('../features/auth/pages/ProfilePage').then((module) => ({ default: module.ProfilePage })))
const DashboardPage = lazy(() => import('../features/dashboard/pages/DashboardPage').then((module) => ({ default: module.DashboardPage })))
const AccountsPage = lazy(() => import('../features/accounts/pages/AccountsPage').then((module) => ({ default: module.AccountsPage })))
const CategoriesPage = lazy(() => import('../features/categories/pages/CategoriesPage').then((module) => ({ default: module.CategoriesPage })))
const TransactionsPage = lazy(() => import('../features/transactions/pages/TransactionsPage').then((module) => ({ default: module.TransactionsPage })))
const TransfersPage = lazy(() => import('../features/transfers/pages/TransfersPage').then((module) => ({ default: module.TransfersPage })))
const InvestmentsPage = lazy(() => import('../features/investments/pages/InvestmentsPage').then((module) => ({ default: module.InvestmentsPage })))
const GoalsPage = lazy(() => import('../features/goals/pages/GoalsPage').then((module) => ({ default: module.GoalsPage })))
const SubscriptionsPage = lazy(() => import('../features/subscriptions/pages/SubscriptionsPage').then((module) => ({ default: module.SubscriptionsPage })))
const CardsPage = lazy(() => import('../features/cards/pages/CardsPage').then((module) => ({ default: module.CardsPage })))
const BudgetsPage = lazy(() => import('../features/budgets/pages/BudgetsPage').then((module) => ({ default: module.BudgetsPage })))
const NotificationsPage = lazy(() => import('../features/notifications/pages/NotificationsPage').then((module) => ({ default: module.NotificationsPage })))
const HelpPage = lazy(() => import('../features/help/HelpPage').then((module) => ({ default: module.HelpPage })))
const AnalyticsPage = lazy(() => import('../features/analytics/pages/AnalyticsPage').then((module) => ({ default: module.AnalyticsPage })))
const GlobalSearchPage = lazy(() => import('../features/search/pages/GlobalSearchPage').then((module) => ({ default: module.GlobalSearchPage })))
const SettingsPage = lazy(() => import('../features/settings/pages/SettingsPage').then((module) => ({ default: module.SettingsPage })))
const SupportPage = lazy(() => import('../features/support/pages/SupportPage').then((module) => ({ default: module.SupportPage })))

function ProtectedRoute() {
  const { isAuthenticated, isInitializing } = useAuth()

  if (isInitializing) {
    return <div className="loading-state">Restoring session...</div>
  }

  return isAuthenticated ? <Outlet /> : <Navigate to="/login" replace />
}

function PublicOnlyRoute() {
  const { isAuthenticated, isInitializing } = useAuth()

  if (isInitializing) {
    return <div className="loading-state">Checking session...</div>
  }

  return isAuthenticated ? <Navigate to="/" replace /> : <Outlet />
}

export function AppRoutes() {
  return (
    <Suspense fallback={<div className="loading-state" role="status">Loading page...</div>}>
      <Routes>
        <Route element={<AppShell />}>
          <Route element={<ProtectedRoute />}>
            <Route index element={<DashboardPage />} />
            <Route path="dashboard" element={<Navigate to="/" replace />} />
            <Route path="accounts" element={<AccountsPage />} />
            <Route path="categories" element={<CategoriesPage />} />
            <Route path="transactions" element={<TransactionsPage />} />
            <Route path="transfers" element={<TransfersPage />} />
            <Route path="investments" element={<InvestmentsPage />} />
            <Route path="goals" element={<GoalsPage />} />
            <Route path="subscriptions" element={<SubscriptionsPage />} />
            <Route path="cards" element={<CardsPage />} />
            <Route path="budgets" element={<BudgetsPage />} />
            <Route path="notifications" element={<NotificationsPage />} />
            <Route path="analytics" element={<AnalyticsPage />} />
            <Route path="search" element={<GlobalSearchPage />} />
            <Route path="settings" element={<SettingsPage />} />
            <Route path="support" element={<SupportPage />} />
            <Route path="profile" element={<ProfilePage />} />
          </Route>
          <Route element={<PublicOnlyRoute />}>
            <Route path="login" element={<LoginPage />} />
            <Route path="register" element={<RegisterPage />} />
          </Route>
          <Route path="help" element={<HelpPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </Suspense>
  )
}
