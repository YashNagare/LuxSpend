import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { AuthContext, type AuthContextValue } from '../../features/auth/authState'
import { AppShell } from './AppShell'

vi.mock('../../features/notifications/components/NotificationsNavLink', () => ({
  NotificationsNavLink: () => (
    <a className="sidebar-link" href="/notifications">
      <span>Notifications</span>
    </a>
  ),
}))

const user = {
  id: 'user-1',
  email: 'user@example.com',
  displayName: 'Alex Morgan',
  createdAt: '2026-01-01T00:00:00Z',
}

const authValue: AuthContextValue = {
  user,
  isAuthenticated: true,
  isInitializing: false,
  login: async () => user,
  register: async () => user,
  logout: async () => undefined,
  updateProfile: async () => user,
}

describe('AppShell mobile navigation', () => {
  it('opens the navigation and closes it after selecting a page', () => {
    render(
      <AuthContext.Provider value={authValue}>
        <MemoryRouter>
          <AppShell />
        </MemoryRouter>
      </AuthContext.Provider>,
    )

    const toggle = screen.getByRole('button', { name: 'Open navigation' })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')

    fireEvent.click(toggle)
    expect(screen.getByRole('button', { name: 'Close navigation' })).toHaveAttribute(
      'aria-expanded',
      'true',
    )

    fireEvent.click(screen.getByRole('link', { name: 'Budgets' }))
    expect(screen.getByRole('button', { name: 'Open navigation' })).toHaveAttribute(
      'aria-expanded',
      'false',
    )
  })
})
