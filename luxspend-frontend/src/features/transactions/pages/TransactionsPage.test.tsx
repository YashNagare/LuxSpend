import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { TransactionsPage } from './TransactionsPage'

const coreApiMock = vi.hoisted(() => ({
  accounts: vi.fn(),
  categories: vi.fn(),
  transactions: vi.fn(),
  createTransaction: vi.fn(),
  updateTransaction: vi.fn(),
  archiveTransaction: vi.fn(),
}))

vi.mock('../../../services/financeApi', () => ({ coreApi: coreApiMock }))

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })

  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <TransactionsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('TransactionsPage search', () => {
  afterEach(() => {
    cleanup()
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
  })

  beforeEach(() => {
    vi.clearAllMocks()
    coreApiMock.accounts.mockResolvedValue([])
    coreApiMock.categories.mockResolvedValue([])
    coreApiMock.transactions.mockResolvedValue({
      items: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 2,
    })
  })

  it('sends search text and selected filters to the backend', async () => {
    renderPage()
    const filterPanel = screen.getByRole('heading', { name: 'Search transactions' }).closest('section')
    if (!filterPanel) throw new Error('Search panel was not rendered.')

    fireEvent.change(within(filterPanel).getByLabelText('Search description or merchant'), {
      target: { value: ' coffee ' },
    })
    fireEvent.change(within(filterPanel).getByLabelText('Type'), {
      target: { value: 'EXPENSE' },
    })
    fireEvent.change(within(filterPanel).getByLabelText('From'), {
      target: { value: '2026-12-01' },
    })
    fireEvent.change(within(filterPanel).getByLabelText('Minimum amount (INR)'), {
      target: { value: '25.00' },
    })
    fireEvent.click(within(filterPanel).getByRole('button', { name: 'Search' }))

    await waitFor(() => {
      const request = coreApiMock.transactions.mock.calls
        .map(([params]) => params)
        .find((params) => params instanceof URLSearchParams && params.get('q') === 'coffee')

      expect(request).toBeInstanceOf(URLSearchParams)
      expect(request?.get('type')).toBe('EXPENSE')
      expect(request?.get('from')).toBe('2026-12-01')
      expect(request?.get('minAmount')).toBe('25.00')
    })
  })

  it('rejects reversed date ranges without making a filtered request', async () => {
    renderPage()
    const filterPanel = screen.getByRole('heading', { name: 'Search transactions' }).closest('section')
    if (!filterPanel) throw new Error('Search panel was not rendered.')

    await screen.findByRole('button', { name: 'Next' })
    const initialRequestCount = coreApiMock.transactions.mock.calls.length
    fireEvent.change(within(filterPanel).getByLabelText('From'), {
      target: { value: '2026-12-31' },
    })
    fireEvent.change(within(filterPanel).getByLabelText('To'), {
      target: { value: '2026-12-01' },
    })
    fireEvent.click(within(filterPanel).getByRole('button', { name: 'Search' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'The start date must be on or before the end date.',
    )
    expect(coreApiMock.transactions).toHaveBeenCalledTimes(initialRequestCount)
  })

  it('loads the next result page when requested', async () => {
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Next' }))

    await waitFor(() => {
      const pageRequest = coreApiMock.transactions.mock.calls
        .map(([params]) => params)
        .find((params) => params instanceof URLSearchParams && params.get('page') === '1')

      expect(pageRequest).toBeInstanceOf(URLSearchParams)
    })
  })

  it('exports all pages for the applied filters as a CSV download', async () => {
    const createObjectURL = vi.fn(() => 'blob:transactions')
    vi.stubGlobal('URL', {
      createObjectURL,
      revokeObjectURL: vi.fn(),
    })
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Export filtered results' }))

    expect(await screen.findByRole('status')).toHaveTextContent(
      'CSV downloaded with 0 transactions.',
    )
    const exportPages = coreApiMock.transactions.mock.calls
      .map(([params]) => params)
      .filter((params) => params instanceof URLSearchParams && params.get('size') === '100')
      .map((params) => params.get('page'))

    expect(exportPages).toEqual(['0', '1'])
    expect(createObjectURL).toHaveBeenCalledOnce()
  })
})
