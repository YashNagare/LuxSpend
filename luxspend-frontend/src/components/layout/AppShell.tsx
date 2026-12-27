import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../../features/auth/authState'
import { NotificationsNavLink } from '../../features/core/components/NotificationsNavLink'

export function AppShell() {
  const { isAuthenticated, isInitializing, user, logout } = useAuth()

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <header className="app-header">
        <NavLink className="brand" to="/" aria-label="LuxSpend home">
          LuxSpend
        </NavLink>
        <nav className="app-nav" aria-label="Primary navigation">
          {isInitializing ? null : isAuthenticated ? (
            <>
              <NavLink to="/">Dashboard</NavLink>
              <NavLink to="/accounts">Accounts</NavLink>
              <NavLink to="/transactions">Transactions</NavLink>
              <NavLink to="/transfers">Transfers</NavLink>
              <NavLink to="/investments">Investments</NavLink>
              <NavLink to="/goals">Goals</NavLink>
              <NavLink to="/subscriptions">Bills</NavLink>
              <NavLink to="/cards">Cards</NavLink>
              <NavLink to="/budgets">Budgets</NavLink>
              <NotificationsNavLink />
              <NavLink to="/analytics">Analytics</NavLink>
              <NavLink to="/search">Search</NavLink>
              <NavLink to="/categories">Categories</NavLink>
              <NavLink to="/settings">Settings</NavLink>
              <NavLink to="/support">Support</NavLink>
              <NavLink to="/profile">{user?.displayName}</NavLink>
              <NavLink to="/help">Help</NavLink>
              <button
                className="nav-button"
                type="button"
                onClick={() => void logout()}
              >
                Logout
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login">Login</NavLink>
              <NavLink className="nav-primary" to="/register">
                Create account
              </NavLink>
              <NavLink to="/help">Help</NavLink>
            </>
          )}
        </nav>
      </header>
      <main className="app-main" id="main-content" tabIndex={-1}>
        <Outlet />
      </main>
    </div>
  )
}
