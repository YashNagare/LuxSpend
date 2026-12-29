import { useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../../features/auth/authState'
import { NotificationsNavLink } from '../../features/notifications/components/NotificationsNavLink'

const navigationGroups = [
  {
    label: 'Workspace',
    links: [
      { to: '/', label: 'Overview', glyph: '◫' },
      { to: '/transactions', label: 'Transactions', glyph: '↗' },
      { to: '/accounts', label: 'Accounts', glyph: '▣' },
    ],
  },
  {
    label: 'Your money',
    links: [
      { to: '/transfers', label: 'Transfers', glyph: '⇄' },
      { to: '/investments', label: 'Investments', glyph: '◈' },
      { to: '/goals', label: 'Goals', glyph: '◎' },
      { to: '/subscriptions', label: 'Bills & subscriptions', glyph: '◷' },
      { to: '/cards', label: 'Cards', glyph: '▱' },
      { to: '/budgets', label: 'Budgets', glyph: '▤' },
    ],
  },
  {
    label: 'Insights',
    links: [
      { to: '/analytics', label: 'Analytics', glyph: '⌁' },
      { to: '/search', label: 'Search', glyph: '⌕' },
      { to: '/categories', label: 'Categories', glyph: '◇' },
      { to: '/notifications', label: 'Notifications', glyph: '◌' },
    ],
  },
  {
    label: 'More',
    links: [
      { to: '/settings', label: 'Settings', glyph: '⚙' },
      { to: '/support', label: 'Support', glyph: '?' },
      { to: '/help', label: 'Help center', glyph: '↗' },
    ],
  },
]

export function AppShell() {
  const { isAuthenticated, isInitializing, user, logout } = useAuth()
  const { pathname } = useLocation()
  const firstName = user?.displayName.trim().split(/\s+/)[0] || 'there'
  const [isMobileNavOpen, setIsMobileNavOpen] = useState(false)
  const activeGroup = navigationGroups.find((group) =>
    group.links.some((link) =>
      link.to === '/' ? pathname === '/' : pathname === link.to || pathname.startsWith(`${link.to}/`),
    ),
  )
  const activeLink = activeGroup?.links.find((link) =>
    link.to === '/' ? pathname === '/' : pathname === link.to || pathname.startsWith(`${link.to}/`),
  )
  const pageTitle = activeLink?.label || (pathname === '/profile' ? 'Profile' : 'Your workspace')

  if (!isAuthenticated) {
    return (
      <div className="app-shell app-shell-public">
        <a className="skip-link" href="#main-content">Skip to content</a>
        <header className="app-header">
          <NavLink className="brand" to="/" aria-label="LuxSpend home">
            <span className="brand-mark" aria-hidden="true" />
            <span>LuxSpend</span>
          </NavLink>
          <span className="header-caption">Your money, in focus</span>
          <nav className="app-nav" aria-label="Primary navigation">
            {isInitializing ? null : (
              <>
                <NavLink to="/login">Log in</NavLink>
                <NavLink className="nav-primary" to="/register">Create account</NavLink>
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

  return (
    <div className="app-shell app-shell-authenticated">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <aside className="app-sidebar">
        <div className="sidebar-header-row">
          <div className="sidebar-brand">
            <NavLink className="brand" to="/" aria-label="LuxSpend overview">
              <span className="brand-mark" aria-hidden="true" />
              <span>LuxSpend</span>
            </NavLink>
            <span className="sidebar-caption">PRIVATE FINANCE</span>
          </div>
          <button
            aria-controls="primary-sidebar-navigation"
            aria-expanded={isMobileNavOpen}
            aria-label={isMobileNavOpen ? 'Close navigation' : 'Open navigation'}
            className="mobile-menu-toggle"
            type="button"
            onClick={() => setIsMobileNavOpen((isOpen) => !isOpen)}
          >
            <span aria-hidden="true">{isMobileNavOpen ? '×' : '≡'}</span>
            <span>{isMobileNavOpen ? 'Close' : 'Menu'}</span>
          </button>
        </div>

        <nav
          className={`sidebar-nav${isMobileNavOpen ? ' is-open' : ''}`}
          id="primary-sidebar-navigation"
          aria-label="Primary navigation"
          onClick={() => setIsMobileNavOpen(false)}
        >
          {navigationGroups.map((group) => (
            <section className="sidebar-group" key={group.label}>
              <h2 className="sidebar-group-title">{group.label}</h2>
              {group.links.map((link) => (
                link.to === '/notifications' ? (
                  <NotificationsNavLink key={link.to} glyph={link.glyph} />
                ) : (
                  <NavLink
                    aria-label={link.label}
                    className="sidebar-link"
                    end={link.to === '/'}
                    key={link.to}
                    to={link.to}
                    title={link.label}
                  >
                    <span className="sidebar-glyph" aria-hidden="true">{link.glyph}</span>
                    <span>{link.label}</span>
                  </NavLink>
                )
              ))}
            </section>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-user-mark" aria-hidden="true">
            {firstName.slice(0, 1).toUpperCase()}
          </div>
          <div className="sidebar-user-copy">
            <NavLink className="sidebar-user-name" to="/profile">
              {user?.displayName || 'Your profile'}
            </NavLink>
            <span>Personal workspace</span>
          </div>
          <button
            aria-label="Log out"
            className="sidebar-logout"
            type="button"
            onClick={() => void logout()}
          >
            <span aria-hidden="true">↗</span>
          </button>
        </div>
      </aside>

      <div className="workspace">
        <header className="workspace-topbar">
          <div className="workspace-context">
            <span className="workspace-context-mark" aria-hidden="true">◫</span>
            <div>
              <p className="workspace-breadcrumb">LUXSPEND <span aria-hidden="true">/</span> {activeGroup?.label || 'ACCOUNT'}</p>
              <strong className="workspace-page-title">{pageTitle}</strong>
            </div>
          </div>
          <div className="topbar-actions">
            <NavLink aria-label="Search your finances" className="topbar-search" to="/search">
              <span aria-hidden="true">⌕</span>
              <span>Search your finances</span>
            </NavLink>
            <NotificationsNavLink variant="topbar" />
            <NavLink className="topbar-profile" to="/profile" aria-label="Open your profile">
              {firstName.slice(0, 1).toUpperCase()}
            </NavLink>
            <button aria-label="Log out" className="topbar-logout" type="button" onClick={() => void logout()}>
              Log out
            </button>
          </div>
        </header>
        <main className="app-main" id="main-content" tabIndex={-1}>
          <Outlet />
        </main>
      </div>
    </div>
  )
}
