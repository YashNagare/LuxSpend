import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AppProviders } from './providers'
import { AppRoutes } from './router'

vi.mock('../features/auth/authApi', () => ({
  refreshUser: vi.fn().mockRejectedValue(new Error('No session')),
  getCurrentUser: vi.fn(),
  loginUser: vi.fn(),
  logoutUser: vi.fn(),
  registerUser: vi.fn(),
  updateCurrentUser: vi.fn(),
}))

describe('Phase 0 foundation routes', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('redirects an unauthenticated root route to login', async () => {
    render(
      <AppProviders>
        <MemoryRouter>
          <AppRoutes />
        </MemoryRouter>
      </AppProviders>,
    )

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Log in to LuxSpend' }),
      ).toBeInTheDocument()
    })
  })

  it('renders the not-found page for unknown routes', () => {
    render(
      <AppProviders>
        <MemoryRouter initialEntries={['/unknown']}>
          <AppRoutes />
        </MemoryRouter>
      </AppProviders>,
    )

    expect(
      screen.getByRole('heading', { name: 'Page not found' }),
    ).toBeInTheDocument()
  })
})
