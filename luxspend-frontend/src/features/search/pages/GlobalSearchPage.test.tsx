import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { GlobalSearchPage } from './GlobalSearchPage'

const coreApiMock = vi.hoisted(() => ({
  search: vi.fn(),
}))

vi.mock('../../../services/financeApi', () => ({ coreApi: coreApiMock }))

describe('GlobalSearchPage', () => {
  afterEach(cleanup)

  beforeEach(() => {
    vi.clearAllMocks()
    coreApiMock.search.mockResolvedValue({
      items: [{
        resourceType: 'TRANSACTION',
        id: 'transaction-1',
        title: 'Salary',
        context: 'Salary credited',
        date: '2026-12-27',
      }],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    })
  })

  it('searches the backend and links a result to its module', async () => {
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <GlobalSearchPage />
        </MemoryRouter>
      </QueryClientProvider>,
    )

    fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'salary' } })
    fireEvent.click(screen.getByRole('button', { name: 'Search' }))

    await waitFor(() => {
      expect(coreApiMock.search).toHaveBeenCalledWith('salary', 0)
    })
    expect(await screen.findByRole('link', { name: /Salary/i })).toHaveAttribute(
      'href',
      '/transactions',
    )
  })
})
