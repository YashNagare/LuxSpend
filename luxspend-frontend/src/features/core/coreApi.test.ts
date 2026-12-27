import { beforeEach, describe, expect, it, vi } from 'vitest'
import { coreApi } from './coreApi'

const post = vi.fn()
const get = vi.fn()
const patch = vi.fn()
const put = vi.fn()
const remove = vi.fn()

vi.mock('../../services/apiClient', () => ({
  apiClient: {
    post: (...args: unknown[]) => post(...args),
    get: (...args: unknown[]) => get(...args),
    patch: (...args: unknown[]) => patch(...args),
    put: (...args: unknown[]) => put(...args),
    delete: (...args: unknown[]) => remove(...args),
  },
}))

describe('coreApi transfer endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    post.mockResolvedValue({ data: { id: 'transfer-1' } })
    get.mockResolvedValue({ data: { items: [] } })
  })

  it('sends the required idempotency key with a transfer creation request', async () => {
    const input = {
      sourceAccountId: 'source-1',
      destinationAccountId: 'destination-1',
      amount: '25.00',
      transferDate: '2026-12-27',
      description: 'Move to savings',
    }

    await coreApi.createTransfer(input, 'retry-safe-key')

    expect(post).toHaveBeenCalledWith('/transfers', input, {
      headers: { 'Idempotency-Key': 'retry-safe-key' },
    })
  })
})

describe('coreApi investment endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    get.mockResolvedValue({ data: { items: [] } })
  })

  it('requests active positions with backend pagination and ordering', async () => {
    await coreApi.investments(false, 1, 20)

    expect(get).toHaveBeenCalledWith('/investments', {
      params: { includeArchived: false, page: 1, size: 20, sort: 'name,asc' },
    })
  })

  it('requests valuation history by page for the selected investment', async () => {
    await coreApi.investmentValuations('investment-1', 2)

    expect(get).toHaveBeenCalledWith('/investments/investment-1/valuations', {
      params: { page: 2, size: 20, sort: 'valuationDate,desc' },
    })
  })
})

describe('coreApi goal endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    get.mockResolvedValue({ data: { items: [] } })
    post.mockResolvedValue({ data: { id: 'contribution-1' } })
  })

  it('requests goals with the expected archived filter and pagination', async () => {
    await coreApi.goals(true, 1, 20)

    expect(get).toHaveBeenCalledWith('/goals', {
      params: { includeArchived: true, page: 1, size: 20, sort: 'name,asc' },
    })
  })

  it('sends the required idempotency key when adding a contribution', async () => {
    const input = {
      type: 'WITHDRAWAL' as const,
      amount: '5.00',
      contributionDate: '2026-12-26',
      description: 'Adjustment',
    }

    await coreApi.addGoalContribution('goal-1', input, 'goal-retry-safe-key')

    expect(post).toHaveBeenCalledWith('/goals/goal-1/contributions', input, {
      headers: { 'Idempotency-Key': 'goal-retry-safe-key' },
    })
  })
})

describe('coreApi subscription and bill endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    get.mockResolvedValue({ data: { items: [] } })
    post.mockResolvedValue({ data: { created: true } })
  })

  it('requests paginated subscriptions and bills', async () => {
    await coreApi.subscriptions(false, 1, 20)
    await coreApi.bills(2, 20)

    expect(get).toHaveBeenNthCalledWith(1, '/subscriptions', {
      params: { includeArchived: false, page: 1, size: 20, sort: 'name,asc' },
    })
    expect(get).toHaveBeenNthCalledWith(2, '/bills', {
      params: { page: 2, size: 20, sort: 'dueDate,asc' },
    })
  })

  it('sends the payment request with backend-supported optional fields', async () => {
    const input = {
      accountId: 'account-1',
      categoryId: 'category-1',
      paymentDate: '2026-12-27',
    }

    await coreApi.payBill('bill-1', input)

    expect(post).toHaveBeenCalledWith('/bills/bill-1/payment', input)
  })
})

describe('coreApi card endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    get.mockResolvedValue({ data: { items: [] } })
    post.mockResolvedValue({ data: { id: 'card-1' } })
  })

  it('requests cards with archived filter and pagination', async () => {
    await coreApi.cards(true, 1, 20)

    expect(get).toHaveBeenCalledWith('/cards', {
      params: { includeArchived: true, page: 1, size: 20, sort: 'nickname,asc' },
    })
  })

  it('posts only the safe card metadata payload supplied by the form', async () => {
    const input = {
      issuer: 'Bank',
      nickname: 'Credit',
      cardType: 'CREDIT' as const,
      lastFourDigits: '1234',
      billingCycleDay: 10,
      dueDayOfMonth: 20,
      creditLimit: '10000.00',
      outstandingAmount: '500.00',
    }

    await coreApi.createCard(input)

    expect(post).toHaveBeenCalledWith('/cards', input)
  })
})

describe('coreApi budget endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    get.mockResolvedValue({ data: { id: 'budget-1' } })
    post.mockResolvedValue({ data: { id: 'budget-1' } })
  })

  it('requests a monthly budget using its first calendar date', async () => {
    await coreApi.budgetForMonth('2026-12-01')

    expect(get).toHaveBeenCalledWith('/budgets', {
      params: { monthStart: '2026-12-01' },
    })
  })

  it('creates a budget with the month and category allocations', async () => {
    const input = {
      monthStart: '2026-12-01',
      totalLimit: '30000.00',
      categoryLimits: [{ categoryId: 'food-category', amount: '10000.00' }],
    }

    await coreApi.createBudget(input)

    expect(post).toHaveBeenCalledWith('/budgets', input)
  })
})

describe('coreApi notification endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    get.mockResolvedValue({ data: { items: [], count: 0 } })
    post.mockResolvedValue({})
    patch.mockResolvedValue({})
    remove.mockResolvedValue({})
  })

  it('requests active notifications with paging and the optional type filter', async () => {
    await coreApi.notifications('CARD_DUE_TODAY', false, 1, 20)

    expect(get).toHaveBeenCalledWith('/notifications', {
      params: {
        type: 'CARD_DUE_TODAY',
        includeDismissed: false,
        page: 1,
        size: 20,
        sort: 'createdAt,desc',
      },
    })
  })

  describe('coreApi analytics, search, settings, and support endpoints', () => {
    beforeEach(() => {
      vi.clearAllMocks()
      get.mockResolvedValue({ data: {} })
      post.mockResolvedValue({ data: {} })
      put.mockResolvedValue({ data: {} })
    })

    it('requests analytics aggregates for an explicit period', async () => {
      await coreApi.analyticsOverview('2026-12-01', '2026-12-27')
      await coreApi.analyticsCashFlow('2026-12-01', '2026-12-27')
      await coreApi.analyticsCategories('2026-12-01', '2026-12-27', 'EXPENSE', 1, 20)

      expect(get).toHaveBeenNthCalledWith(1, '/analytics/overview', {
        params: { from: '2026-12-01', to: '2026-12-27' },
      })
      expect(get).toHaveBeenNthCalledWith(2, '/analytics/cash-flow', {
        params: { from: '2026-12-01', to: '2026-12-27' },
      })
      expect(get).toHaveBeenNthCalledWith(3, '/analytics/categories', {
        params: {
          from: '2026-12-01',
          to: '2026-12-27',
          type: 'EXPENSE',
          page: 1,
          size: 20,
        },
      })
    })

    it('requests global search and updates user settings', async () => {
      await coreApi.search('salary', 2, 20)
      await coreApi.updateSettings({
        theme: 'DARK',
        dateFormat: 'DAY_MONTH_YEAR',
        defaultAccountId: null,
        defaultPaymentMode: 'UPI',
      })

      expect(get).toHaveBeenCalledWith('/search', {
        params: { q: 'salary', page: 2, size: 20 },
      })
      expect(put).toHaveBeenCalledWith('/settings', {
        theme: 'DARK',
        dateFormat: 'DAY_MONTH_YEAR',
        defaultAccountId: null,
        defaultPaymentMode: 'UPI',
      })
    })

    it('creates, lists, and closes user support tickets', async () => {
      await coreApi.supportTickets()
      await coreApi.createSupportTicket({ subject: 'CSV help', message: 'Need export help.' })
      await coreApi.closeSupportTicket('ticket-1')

      expect(get).toHaveBeenCalledWith('/support/tickets', {
        params: { page: 0, size: 20 },
      })
      expect(post).toHaveBeenCalledWith('/support/tickets', {
        subject: 'CSV help',
        message: 'Need export help.',
      })
      expect(post).toHaveBeenCalledWith('/support/tickets/ticket-1/close')
    })
  })

  it('calls backend read, read-all, dismiss, and unread-count operations', async () => {
    await coreApi.unreadNotificationCount()
    await coreApi.markNotificationRead('notification-1')
    await coreApi.markAllNotificationsRead()
    await coreApi.dismissNotification('notification-2')

    expect(get).toHaveBeenCalledWith('/notifications/unread-count')
    expect(patch).toHaveBeenCalledWith('/notifications/notification-1/read')
    expect(post).toHaveBeenCalledWith('/notifications/read-all')
    expect(remove).toHaveBeenCalledWith('/notifications/notification-2')
  })
})
