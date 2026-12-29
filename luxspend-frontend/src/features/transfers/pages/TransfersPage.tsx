import { useRef, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { getAuthError } from '../../auth/getAuthError'
import { coreApi, type TransferInput } from '../../../services/financeApi'
import { formatDate, formatMoney } from '../../../utils/money'
import type { Transfer } from '../../../types/finance'
import { getTransferAttempt } from '../transferIdempotency'

interface TransferFormValues {
  sourceAccountId: string
  destinationAccountId: string
  amount: string
  transferDate: string
  description: string
}

function getFinancialDate() {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(new Date())
  const part = (type: string) => parts.find((item) => item.type === type)?.value ?? ''
  return `${part('year')}-${part('month')}-${part('day')}`
}

export function TransfersPage() {
  const queryClient = useQueryClient()
  const creationAttempt = useRef<{ signature: string; key: string } | null>(null)
  const [editing, setEditing] = useState<Transfer | null>(null)
  const [error, setError] = useState('')
  const [pageNumber, setPageNumber] = useState(0)
  const accountsQuery = useQuery({
    queryKey: ['accounts'],
    queryFn: () => coreApi.accounts(false),
  })
  const transfersQuery = useQuery({
    queryKey: ['transfers', pageNumber],
    queryFn: () => coreApi.transfers(pageNumber),
  })
  const accounts = accountsQuery.data ?? []
  const today = getFinancialDate()
  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<TransferFormValues>({
    defaultValues: {
      sourceAccountId: '',
      destinationAccountId: '',
      amount: '',
      transferDate: today,
      description: '',
    },
  })

  const save = useMutation({
    mutationFn: ({ input, idempotencyKey }: { input: TransferInput; idempotencyKey: string | null }) =>
      editing
        ? coreApi.updateTransfer(editing.id, input)
        : coreApi.createTransfer(input, idempotencyKey ?? crypto.randomUUID()),
    onSuccess: async () => {
      creationAttempt.current = null
      reset({
        sourceAccountId: '',
        destinationAccountId: '',
        amount: '',
        transferDate: today,
        description: '',
      })
      setEditing(null)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['transfers'] }),
        queryClient.invalidateQueries({ queryKey: ['accounts'] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
      ])
    },
  })
  const archive = useMutation({
    mutationFn: coreApi.archiveTransfer,
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['transfers'] }),
        queryClient.invalidateQueries({ queryKey: ['accounts'] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
      ])
    },
  })

  const submit = async (values: TransferFormValues) => {
    setError('')
    const input: TransferInput = {
      sourceAccountId: values.sourceAccountId,
      destinationAccountId: values.destinationAccountId,
      amount: values.amount,
      transferDate: values.transferDate,
      description: values.description.trim(),
    }
    if (input.sourceAccountId === input.destinationAccountId) {
      setError('Choose two different accounts.')
      return
    }
    if (!editing) {
      creationAttempt.current = getTransferAttempt(input, creationAttempt.current)
    }
    try {
      await save.mutateAsync({
        input,
        idempotencyKey: editing ? null : creationAttempt.current?.key ?? null,
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the transfer.'))
    }
  }

  const selectedSource = watch('sourceAccountId')
  const transferPage = transfersQuery.data
  const accountName = (id: string) => accounts.find((account) => account.id === id)?.name ?? 'Account'

  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Finance</p><h1>Transfers</h1></div>
      </div>
      <p className="page-description">
        Move money between your accounts. Transfers update both account balances
        together and are not counted as income or expenses.
      </p>
      {error && <div className="form-error" role="alert">{error}</div>}

      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit transfer' : 'New transfer'}</h2>
          <form className="standard-form" onSubmit={handleSubmit(submit)} noValidate>
            <label htmlFor="transfer-source">From account</label>
            <select
              id="transfer-source"
              aria-invalid={Boolean(errors.sourceAccountId)}
              {...register('sourceAccountId', { required: 'Select a source account' })}
            >
              <option value="">Select source</option>
              {accounts.map((account) => (
                <option key={account.id} value={account.id}>{account.name}</option>
              ))}
            </select>
            {errors.sourceAccountId && <span className="field-error">{errors.sourceAccountId.message}</span>}

            <label htmlFor="transfer-destination">To account</label>
            <select
              id="transfer-destination"
              aria-invalid={Boolean(errors.destinationAccountId)}
              {...register('destinationAccountId', { required: 'Select a destination account' })}
            >
              <option value="">Select destination</option>
              {accounts.filter((account) => account.id !== selectedSource).map((account) => (
                <option key={account.id} value={account.id}>{account.name}</option>
              ))}
            </select>
            {errors.destinationAccountId && <span className="field-error">{errors.destinationAccountId.message}</span>}

            <label htmlFor="transfer-amount">Amount (INR)</label>
            <input
              id="transfer-amount"
              inputMode="decimal"
              aria-invalid={Boolean(errors.amount)}
              {...register('amount', {
                required: 'Amount is required',
                validate: (value) =>
                  /^\d+(\.\d{1,2})?$/.test(value) && Number(value) > 0
                    ? true
                    : 'Enter a positive amount with up to 2 decimal places',
              })}
            />
            {errors.amount && <span className="field-error">{errors.amount.message}</span>}

            <label htmlFor="transfer-date">Transfer date</label>
            <input
              id="transfer-date"
              type="date"
              max={today}
              aria-invalid={Boolean(errors.transferDate)}
              {...register('transferDate', {
                required: 'Transfer date is required',
                validate: (value) => value <= today || 'Transfer date cannot be in the future',
              })}
            />
            {errors.transferDate && <span className="field-error">{errors.transferDate.message}</span>}

            <label htmlFor="transfer-description">Description</label>
            <input
              id="transfer-description"
              maxLength={200}
              aria-invalid={Boolean(errors.description)}
              {...register('description', {
                required: 'Description is required',
                maxLength: { value: 200, message: 'Description must be 200 characters or fewer' },
              })}
            />
            {errors.description && <span className="field-error">{errors.description.message}</span>}

            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={isSubmitting || save.isPending || accounts.length < 2}>
                {save.isPending ? 'Saving...' : editing ? 'Save transfer' : 'Transfer'}
              </button>
              {editing && (
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => {
                    setEditing(null)
                    reset({
                      sourceAccountId: '',
                      destinationAccountId: '',
                      amount: '',
                      transferDate: today,
                      description: '',
                    })
                  }}
                >
                  Cancel
                </button>
              )}
            </div>
            {accounts.length < 2 && (
              <p className="empty-state">Create at least two active accounts to make a transfer.</p>
            )}
          </form>
        </section>

        <section className="panel">
          <h2>Transfer history</h2>
          {transfersQuery.isLoading && <div className="loading-state">Loading transfers...</div>}
          {transfersQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load transfers.</p>
              <button type="button" className="secondary-button" onClick={() => void transfersQuery.refetch()}>Try again</button>
            </div>
          )}
          {transferPage?.items.length === 0 && <p className="empty-state">No transfers yet.</p>}
          <div className="record-list">
            {transferPage?.items.map((transfer) => (
              <article className="transfer-row" key={transfer.id}>
                <div className="transfer-details">
                  <strong>{transfer.description}</strong>
                  <span>{accountName(transfer.sourceAccountId)} → {accountName(transfer.destinationAccountId)}</span>
                  <span>{formatDate(transfer.transferDate)}</span>
                </div>
                <strong>{formatMoney(transfer.amount)}</strong>
                <div className="row-actions">
                  <button
                    type="button"
                    onClick={() => {
                      setEditing(transfer)
                      reset({
                        sourceAccountId: transfer.sourceAccountId,
                        destinationAccountId: transfer.destinationAccountId,
                        amount: transfer.amount,
                        transferDate: transfer.transferDate,
                        description: transfer.description,
                      })
                    }}
                  >
                    Edit
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      if (window.confirm(`Archive transfer "${transfer.description}"?`)) {
                        archive.mutate(transfer.id)
                      }
                    }}
                  >
                    Archive
                  </button>
                </div>
              </article>
            ))}
          </div>
          {transferPage && transferPage.totalPages > 1 && (
            <div className="pagination-controls">
              <button
                type="button"
                className="secondary-button"
                disabled={pageNumber === 0}
                onClick={() => setPageNumber((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span>Page {transferPage.page + 1} of {transferPage.totalPages}</span>
              <button
                type="button"
                className="secondary-button"
                disabled={pageNumber + 1 >= transferPage.totalPages}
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
