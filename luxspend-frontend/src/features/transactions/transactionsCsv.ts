import type { Transaction } from '../../types/finance'

const columns: Array<{ header: string; value: (transaction: Transaction) => string | null }> = [
  { header: 'Transaction ID', value: (transaction) => transaction.id },
  { header: 'Type', value: (transaction) => transaction.type },
  { header: 'Amount', value: (transaction) => transaction.amount },
  { header: 'Currency', value: (transaction) => transaction.currency },
  { header: 'Date', value: (transaction) => transaction.transactionDate },
  { header: 'Description', value: (transaction) => transaction.description },
  { header: 'Merchant', value: (transaction) => transaction.merchant },
  { header: 'Account ID', value: (transaction) => transaction.accountId },
  { header: 'Category ID', value: (transaction) => transaction.categoryId },
  { header: 'Payment mode', value: (transaction) => transaction.paymentMode },
  { header: 'Notes', value: (transaction) => transaction.notes },
  { header: 'Created at', value: (transaction) => transaction.createdAt },
]

function escapeCsvCell(value: string | null) {
  const text = value ?? ''
  const safeText = /^[=+\-@]/.test(text.trimStart()) ? `'${text}` : text
  return `"${safeText.replaceAll('"', '""')}"`
}

export function transactionsToCsv(transactions: readonly Transaction[]) {
  const header = columns.map(({ header }) => escapeCsvCell(header)).join(',')
  const rows = transactions.map((transaction) =>
    columns.map(({ value }) => escapeCsvCell(value(transaction))).join(','),
  )

  return `\uFEFF${[header, ...rows].join('\r\n')}\r\n`
}
