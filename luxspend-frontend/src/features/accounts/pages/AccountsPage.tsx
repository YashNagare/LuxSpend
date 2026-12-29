import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { coreApi, type AccountInput } from '../../../services/financeApi'
import { formatMoney } from '../../../utils/money'
import type { Account } from '../../../types/finance'
import { getAuthError } from '../../auth/getAuthError'

interface AccountFormValues {
  name: string
  type: 'BANK' | 'CASH' | 'OTHER'
  institution: string
  openingBalance: string
}

export function AccountsPage() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<Account | null>(null)
  const [error, setError] = useState('')
  const { data = [], isLoading, isError, refetch } = useQuery({
    queryKey: ['accounts'],
    queryFn: () => coreApi.accounts(false),
  })
  const { register, handleSubmit, reset, formState: { isSubmitting } } =
    useForm<AccountFormValues>({
      defaultValues: { name: '', type: 'BANK', institution: '', openingBalance: '0.00' },
    })

  const save = useMutation({
    mutationFn: (input: AccountInput) =>
      editing ? coreApi.updateAccount(editing.id, input) : coreApi.createAccount(input),
    onSuccess: async () => {
      reset()
      setEditing(null)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['accounts'] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
      ])
    },
  })

  const archive = useMutation({
    mutationFn: coreApi.archiveAccount,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['accounts'] })
      void queryClient.invalidateQueries({ queryKey: ['dashboard'] })
    },
  })

  const submit = async (values: AccountFormValues) => {
    setError('')
    try {
      await save.mutateAsync({
        name: values.name.trim(),
        type: values.type,
        institution: values.institution.trim() || undefined,
        openingBalance: values.openingBalance,
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the account.'))
    }
  }

  return (
    <div className="page-container">
      <div className="page-heading"><div><p className="eyebrow">Core tracker</p><h1>Accounts</h1></div></div>
      {error && <div className="form-error" role="alert">{error}</div>}
      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit account' : 'Add account'}</h2>
          <form className="standard-form" onSubmit={handleSubmit(submit)}>
            <label htmlFor="account-name">Name</label>
            <input id="account-name" maxLength={100} {...register('name', { required: true })} />
            <label htmlFor="account-type">Type</label>
            <select id="account-type" {...register('type', { required: true })}>
              <option value="BANK">Bank</option>
              <option value="CASH">Cash</option>
              <option value="OTHER">Other</option>
            </select>
            <label htmlFor="account-institution">Institution</label>
            <input id="account-institution" maxLength={100} {...register('institution')} />
            <label htmlFor="opening-balance">Opening balance (INR)</label>
            <input
              id="opening-balance"
              inputMode="decimal"
              {...register('openingBalance', { required: true })}
            />
            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={isSubmitting || save.isPending}>
                {save.isPending ? 'Saving...' : editing ? 'Save account' : 'Add account'}
              </button>
              {editing && (
                <button type="button" className="secondary-button" onClick={() => { setEditing(null); reset() }}>
                  Cancel
                </button>
              )}
            </div>
          </form>
        </section>

        <section className="panel">
          <h2>Active accounts</h2>
          {isLoading ? <div className="loading-state">Loading accounts...</div> : null}
          {isError ? (
            <button type="button" className="secondary-button" onClick={() => void refetch()}>Try again</button>
          ) : null}
          {data.length === 0 && !isLoading ? <p className="empty-state">No accounts yet.</p> : null}
          <div className="record-list">
            {data.map((account) => (
              <article className="record-row" key={account.id}>
                <div>
                  <strong>{account.name}</strong>
                  <span>{account.type}{account.institution ? ` · ${account.institution}` : ''}</span>
                </div>
                <strong>{formatMoney(account.balance)}</strong>
                <div className="row-actions">
                  <button type="button" onClick={() => {
                    setEditing(account)
                    reset({
                      name: account.name,
                      type: account.type,
                      institution: account.institution ?? '',
                      openingBalance: account.openingBalance,
                    })
                  }}>Edit</button>
                  <button type="button" onClick={() => {
                    if (window.confirm(`Archive ${account.name}?`)) archive.mutate(account.id)
                  }}>Archive</button>
                </div>
              </article>
            ))}
          </div>
        </section>
      </div>
    </div>
  )
}
