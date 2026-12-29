import { describe, expect, it } from 'vitest'
import { transactionsToCsv } from './transactionsCsv'
import type { Transaction } from '../../types/finance'

const transaction: Transaction = {
  id: 'transaction-1',
  accountId: 'account-1',
  categoryId: 'category-1',
  type: 'EXPENSE',
  amount: '25.00',
  currency: 'INR',
  description: 'Coffee, shop "A"',
  merchant: '=HYPERLINK("https://example.com")',
  transactionDate: '2026-12-27',
  paymentMode: null,
  notes: null,
  createdAt: '2026-12-27T10:00:00Z',
}

describe('transactionsToCsv', () => {
  it('quotes fields, escapes embedded quotes, and neutralizes formula-like text', () => {
    const csv = transactionsToCsv([transaction])

    expect(csv).toContain('"Coffee, shop ""A"""')
    expect(csv).toContain(`"'=HYPERLINK(""https://example.com"")"`)
    expect(csv).toContain('"Payment mode","Notes"')
    expect(csv).toMatch(/^\uFEFF/)
  })
})
