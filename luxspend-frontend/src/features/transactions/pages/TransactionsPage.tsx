import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import type { FormEvent } from 'react'
import { coreApi, type TransactionInput } from '../../../services/financeApi'
import { formatDate, formatMoney } from '../../../utils/money'
import { transactionsToCsv } from '../transactionsCsv'
import type { PaymentMode, Transaction } from '../../../types/finance'
import { getAuthError } from '../../auth/getAuthError'

interface TransactionFormValues {
  accountId: string
  categoryId: string
  type: 'INCOME' | 'EXPENSE'
  amount: string
  description: string
  merchant: string
  transactionDate: string
  paymentMode: 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'OTHER'
  notes: string
}

interface TransactionFilters {
  query: string
  type: Transaction['type'] | ''
  from: string
  to: string
  categoryId: string
  accountId: string
  paymentMode: PaymentMode | ''
  minAmount: string
  maxAmount: string
}

const emptyTransactionFilters: TransactionFilters = {
  query: '',
  type: '',
  from: '',
  to: '',
  categoryId: '',
  accountId: '',
  paymentMode: '',
  minAmount: '',
  maxAmount: '',
}

const paymentModes: Array<{ value: PaymentMode; label: string }> = [
  { value: 'CASH', label: 'Cash' },
  { value: 'UPI', label: 'UPI' },
  { value: 'CARD', label: 'Card' },
  { value: 'BANK_TRANSFER', label: 'Bank transfer' },
  { value: 'OTHER', label: 'Other' },
]

function createTransactionParams(filters: TransactionFilters, page: number, size: number) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
    sort: 'transactionDate,desc',
  })
  if (filters.query) params.set('q', filters.query)
  if (filters.type) params.set('type', filters.type)
  if (filters.from) params.set('from', filters.from)
  if (filters.to) params.set('to', filters.to)
  if (filters.categoryId) params.set('categoryId', filters.categoryId)
  if (filters.accountId) params.set('accountId', filters.accountId)
  if (filters.paymentMode) params.set('paymentMode', filters.paymentMode)
  if (filters.minAmount) params.set('minAmount', filters.minAmount)
  if (filters.maxAmount) params.set('maxAmount', filters.maxAmount)
  return params
}

export function TransactionsPage() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<Transaction | null>(null)
  const [error, setError] = useState('')
  const [filters, setFilters] = useState(emptyTransactionFilters)
  const [appliedFilters, setAppliedFilters] = useState(emptyTransactionFilters)
  const [filterError, setFilterError] = useState('')
  const [exportMessage, setExportMessage] = useState('')
  const [pageNumber, setPageNumber] = useState(0)
  const accountsQuery = useQuery({ queryKey: ['accounts'], queryFn: () => coreApi.accounts(false) })
  const categoriesQuery = useQuery({ queryKey: ['categories'], queryFn: () => coreApi.categories(false) })

  const transactionsQuery = useQuery({
    queryKey: ['transactions', appliedFilters, pageNumber],
    queryFn: () => coreApi.transactions(createTransactionParams(appliedFilters, pageNumber, 20)),
  })
  const exportTransactions = useMutation({
    mutationFn: async () => {
      const transactions: Transaction[] = []
      let page = 0
      let totalPages = 1
      while (page < totalPages) {
        const response = await coreApi.transactions(
          createTransactionParams(appliedFilters, page, 100),
        )
        transactions.push(...response.items)
        totalPages = response.totalPages
        page += 1
      }
      return transactions
    },
    onSuccess: (transactions) => {
      const file = new Blob([transactionsToCsv(transactions)], {
        type: 'text/csv;charset=utf-8',
      })
      const url = URL.createObjectURL(file)
      const link = document.createElement('a')
      link.href = url
      link.download = `luxspend-transactions-${new Date().toISOString().slice(0, 10)}.csv`
      link.hidden = true
      document.body.append(link)
      link.click()
      link.remove()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
      setExportMessage(`CSV downloaded with ${transactions.length} transactions.`)
    },
  })

  const { register, handleSubmit, reset, watch, formState: { isSubmitting } } =
    useForm<TransactionFormValues>({
      defaultValues: {
        accountId: '',
        categoryId: '',
        type: 'EXPENSE',
        amount: '',
        description: '',
        merchant: '',
        transactionDate: new Date().toISOString().slice(0, 10),
        paymentMode: 'UPI',
        notes: '',
      },
    })
  const selectedType = watch('type')
  const categories = (categoriesQuery.data ?? []).filter(
    (category) => category.type === selectedType,
  )

  const updateFilter = <K extends keyof TransactionFilters>(
    key: K,
    value: TransactionFilters[K],
  ) => {
    setFilters((current) => ({ ...current, [key]: value }))
  }

  const applyFilters = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (filters.from && filters.to && filters.from > filters.to) {
      setFilterError('The start date must be on or before the end date.')
      return
    }
    setFilterError('')
    setPageNumber(0)
    setAppliedFilters({
      ...filters,
      query: filters.query.trim(),
      minAmount: filters.minAmount.trim(),
      maxAmount: filters.maxAmount.trim(),
    })
  }

  const clearFilters = () => {
    setFilterError('')
    setFilters(emptyTransactionFilters)
    setAppliedFilters(emptyTransactionFilters)
    setPageNumber(0)
  }

  const save = useMutation({
    mutationFn: (input: TransactionInput) =>
      editing ? coreApi.updateTransaction(editing.id, input) : coreApi.createTransaction(input),
    onSuccess: async () => {
      reset()
      setEditing(null)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['transactions'] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
        queryClient.invalidateQueries({ queryKey: ['accounts'] }),
      ])
    },
  })
  const archive = useMutation({
    mutationFn: coreApi.archiveTransaction,
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['transactions'] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
        queryClient.invalidateQueries({ queryKey: ['accounts'] }),
      ])
    },
  })

  const submit = async (values: TransactionFormValues) => {
    setError('')
    try {
      await save.mutateAsync({
        accountId: values.accountId,
        categoryId: values.categoryId,
        type: values.type,
        amount: values.amount,
        description: values.description.trim(),
        merchant: values.merchant.trim() || undefined,
        transactionDate: values.transactionDate,
        paymentMode: values.paymentMode,
        notes: values.notes.trim() || undefined,
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the transaction.'))
    }
  }

  const page = transactionsQuery.data
  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Core tracker</p><h1>Transactions</h1></div>
      </div>
      {error && <div className="form-error" role="alert">{error}</div>}
      <div className="two-column transaction-layout">
        <section className="panel">
          <h2>{editing ? 'Edit transaction' : 'Add transaction'}</h2>
          <form className="standard-form" onSubmit={handleSubmit(submit)}>
            <label htmlFor="transaction-type">Type</label>
            <select id="transaction-type" {...register('type', { required: true })}>
              <option value="EXPENSE">Expense</option>
              <option value="INCOME">Income</option>
            </select>
            <label htmlFor="transaction-account">Account</label>
            <select id="transaction-account" {...register('accountId', { required: true })}>
              <option value="">Select account</option>
              {(accountsQuery.data ?? []).map((account) => (
                <option key={account.id} value={account.id}>{account.name}</option>
              ))}
            </select>
            {accountsQuery.isError && (
              <div className="form-error" role="alert">Unable to load accounts.</div>
            )}
            <label htmlFor="transaction-category">Category</label>
            <select id="transaction-category" {...register('categoryId', { required: true })}>
              <option value="">Select category</option>
              {categories.map((category) => (
                <option key={category.id} value={category.id}>{category.name}</option>
              ))}
            </select>
            {categoriesQuery.isError && (
              <div className="form-error" role="alert">Unable to load categories.</div>
            )}
            <label htmlFor="transaction-amount">Amount (INR)</label>
            <input id="transaction-amount" inputMode="decimal" {...register('amount', { required: true })} />
            <label htmlFor="transaction-description">Description</label>
            <input id="transaction-description" maxLength={200} {...register('description', { required: true })} />
            <label htmlFor="transaction-merchant">Merchant</label>
            <input id="transaction-merchant" maxLength={150} {...register('merchant')} />
            <label htmlFor="transaction-date">Date</label>
            <input id="transaction-date" type="date" {...register('transactionDate', { required: true })} />
            <label htmlFor="transaction-payment">Payment mode</label>
            <select id="transaction-payment" {...register('paymentMode')}>
              <option value="CASH">Cash</option>
              <option value="UPI">UPI</option>
              <option value="CARD">Card</option>
              <option value="BANK_TRANSFER">Bank transfer</option>
              <option value="OTHER">Other</option>
            </select>
            <label htmlFor="transaction-notes">Notes</label>
            <textarea id="transaction-notes" maxLength={2000} {...register('notes')} />
            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={isSubmitting || save.isPending}>
                {save.isPending ? 'Saving...' : editing ? 'Save transaction' : 'Add transaction'}
              </button>
              {editing && <button type="button" className="secondary-button" onClick={() => { setEditing(null); reset() }}>Cancel</button>}
            </div>
          </form>
        </section>

        <section className="panel">
          <div className="transaction-list-heading">
            <h2>Search transactions</h2>
            <button
              type="button"
              className="secondary-button"
              disabled={exportTransactions.isPending}
              onClick={() => {
                setExportMessage('')
                exportTransactions.mutate()
              }}
            >
              {exportTransactions.isPending ? 'Preparing CSV...' : 'Export filtered results'}
            </button>
          </div>
          {exportTransactions.error && (
            <div className="form-error" role="alert">
              {getAuthError(exportTransactions.error, 'Unable to export transactions.')}
            </div>
          )}
          {exportMessage && <p className="export-status" role="status">{exportMessage}</p>}
          <form className="transaction-filter-form" onSubmit={applyFilters}>
            <div className="transaction-filter-grid">
              <label>
                Search description or merchant
                <input
                  type="search"
                  maxLength={100}
                  value={filters.query}
                  onChange={(event) => updateFilter('query', event.target.value)}
                />
              </label>
              <label>
                Type
                <select
                  value={filters.type}
                  onChange={(event) => {
                    const value = event.target.value
                    updateFilter('type', value === 'INCOME' || value === 'EXPENSE' ? value : '')
                  }}
                >
                  <option value="">All types</option>
                  <option value="INCOME">Income</option>
                  <option value="EXPENSE">Expense</option>
                </select>
              </label>
              <label>
                From
                <input
                  type="date"
                  value={filters.from}
                  onChange={(event) => updateFilter('from', event.target.value)}
                />
              </label>
              <label>
                To
                <input
                  type="date"
                  value={filters.to}
                  onChange={(event) => updateFilter('to', event.target.value)}
                />
              </label>
              <label>
                Account
                <select
                  value={filters.accountId}
                  onChange={(event) => updateFilter('accountId', event.target.value)}
                >
                  <option value="">All accounts</option>
                  {(accountsQuery.data ?? []).map((account) => (
                    <option key={account.id} value={account.id}>{account.name}</option>
                  ))}
                </select>
              </label>
              <label>
                Category
                <select
                  value={filters.categoryId}
                  onChange={(event) => updateFilter('categoryId', event.target.value)}
                >
                  <option value="">All categories</option>
                  {(categoriesQuery.data ?? []).map((category) => (
                    <option key={category.id} value={category.id}>{category.name}</option>
                  ))}
                </select>
              </label>
              <label>
                Payment mode
                <select
                  value={filters.paymentMode}
                  onChange={(event) => {
                    const value = paymentModes.find((item) => item.value === event.target.value)?.value ?? ''
                    updateFilter('paymentMode', value)
                  }}
                >
                  <option value="">All payment modes</option>
                  {paymentModes.map((mode) => (
                    <option key={mode.value} value={mode.value}>{mode.label}</option>
                  ))}
                </select>
              </label>
              <label>
                Minimum amount (INR)
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  value={filters.minAmount}
                  onChange={(event) => updateFilter('minAmount', event.target.value)}
                />
              </label>
              <label>
                Maximum amount (INR)
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  value={filters.maxAmount}
                  onChange={(event) => updateFilter('maxAmount', event.target.value)}
                />
              </label>
            </div>
            {filterError && <div className="form-error" role="alert">{filterError}</div>}
            <div className="form-actions">
              <button className="primary-button" type="submit">Search</button>
              <button className="secondary-button" type="button" onClick={clearFilters}>Clear filters</button>
            </div>
          </form>
          {transactionsQuery.isLoading ? <div className="loading-state">Loading transactions...</div> : null}
          {transactionsQuery.isError ? (
            <div className="page-state" role="alert">
              <p>{getAuthError(transactionsQuery.error, 'Unable to load transactions.')}</p>
              <button type="button" className="secondary-button" onClick={() => void transactionsQuery.refetch()}>Try again</button>
            </div>
          ) : null}
          {page?.items.length === 0 ? <p className="empty-state">No transactions found.</p> : null}
          <div className="record-list">
            {page?.items.map((transaction) => (
              <article className="transaction-row" key={transaction.id}>
                <div>
                  <strong>{transaction.description}</strong>
                  <span>{formatDate(transaction.transactionDate)} · {transaction.type}</span>
                </div>
                <strong className={transaction.type === 'EXPENSE' ? 'negative' : 'positive'}>
                  {transaction.type === 'EXPENSE' ? '-' : '+'}{formatMoney(transaction.amount)}
                </strong>
                <div className="row-actions">
                  <button type="button" onClick={() => {
                    setEditing(transaction)
                    reset({
                      accountId: transaction.accountId,
                      categoryId: transaction.categoryId,
                      type: transaction.type,
                      amount: transaction.amount,
                      description: transaction.description,
                      merchant: transaction.merchant ?? '',
                      transactionDate: transaction.transactionDate,
                      paymentMode: transaction.paymentMode ?? 'OTHER',
                      notes: transaction.notes ?? '',
                    })
                  }}>Edit</button>
                  <button type="button" onClick={() => {
                    if (window.confirm(`Archive "${transaction.description}"?`)) archive.mutate(transaction.id)
                  }}>Archive</button>
                </div>
              </article>
            ))}
          </div>
          {page && page.totalPages > 1 && (
            <div className="pagination-controls">
              <button
                className="secondary-button"
                type="button"
                disabled={pageNumber === 0}
                onClick={() => setPageNumber((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span>Page {page.page + 1} of {page.totalPages}</span>
              <button
                className="secondary-button"
                type="button"
                disabled={pageNumber + 1 >= page.totalPages}
                onClick={() => setPageNumber((current) => current + 1)}
              >
                Next
              </button>
            </div>
          )}
        </section>
      </div>
    </div>
  )
}
