import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { NotificationsPage } from './NotificationsPage'

const coreApiMock = vi.hoisted(() => ({
  notifications: vi.fn(),
  unreadNotificationCount: vi.fn(),
  markNotificationRead: vi.fn(),
  markAllNotificationsRead: vi.fn(),
  dismissNotification: vi.fn(),
}))

vi.mock('../../../services/financeApi', () => ({ coreApi: coreApiMock }))

const notification = {
  id: 'notification-1',
  type: 'BILL_DUE_TODAY' as const,
  title: 'Internet bill is due today',
  message: 'Your Internet subscription is due today.',
  billId: 'bill-1',
  cardId: null,
  dueDate: '2026-12-27',
  createdAt: '2026-12-27T08:00:00Z',
  readAt: null,
  dismissedAt: null,
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })

  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <NotificationsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('NotificationsPage', () => {
  afterEach(cleanup)

  beforeEach(() => {
    vi.clearAllMocks()
    coreApiMock.notifications.mockResolvedValue({
      items: [notification],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    })
    coreApiMock.unreadNotificationCount.mockResolvedValue({ count: 1 })
    coreApiMock.markNotificationRead.mockResolvedValue(undefined)
    coreApiMock.markAllNotificationsRead.mockResolvedValue(undefined)
    coreApiMock.dismissNotification.mockResolvedValue(undefined)
  })

  it('shows backend notifications and the unread count', async () => {
    renderPage()

    expect(await screen.findByRole('heading', { name: notification.title })).toBeInTheDocument()
    expect(screen.getByText('1')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'View bills' })).toHaveAttribute(
      'href',
      '/subscriptions',
    )
  })

  it('marks an unread notification as read', async () => {
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Mark as read' }))

    await waitFor(() => {
      expect(coreApiMock.markNotificationRead).toHaveBeenCalledWith(
        'notification-1',
        expect.anything(),
      )
    })
  })

  it('shows an explicit error when the notification list cannot be loaded', async () => {
    coreApiMock.notifications.mockRejectedValue(new Error('Request failed'))

    renderPage()

    expect(await screen.findByText('Unable to load notifications.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })
})
