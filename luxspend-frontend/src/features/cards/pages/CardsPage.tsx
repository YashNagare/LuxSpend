import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { getAuthError } from '../../auth/getAuthError'
import { coreApi, type CardInput } from '../../../services/financeApi'
import { toCardInput, type CardFormValues } from '../cardForm'
import { formatDate, formatMoney } from '../../../utils/money'
import type { Card } from '../../../types/finance'

function positiveAmount(value: string) {
  return /^\d+(\.\d{1,2})?$/.test(value) && Number(value) > 0
    ? true
    : 'Enter a positive amount with up to 2 decimal places'
}

function nonnegativeAmount(value: string) {
  return /^\d+(\.\d{1,2})?$/.test(value) && Number(value) >= 0
    ? true
    : 'Enter zero or a positive amount with up to 2 decimal places'
}

function dayOfMonth(value: string) {
  const day = Number(value)
  return Number.isInteger(day) && day >= 1 && day <= 31
    ? true
    : 'Enter a day from 1 to 31'
}

export function CardsPage() {
  const queryClient = useQueryClient()
  const [includeArchived, setIncludeArchived] = useState(false)
  const [pageNumber, setPageNumber] = useState(0)
  const [editing, setEditing] = useState<Card | null>(null)
  const [error, setError] = useState('')
  const cardsQuery = useQuery({
    queryKey: ['cards', includeArchived, pageNumber],
    queryFn: () => coreApi.cards(includeArchived, pageNumber),
  })
  const form = useForm<CardFormValues>({
    defaultValues: {
      issuer: '',
      nickname: '',
      cardType: 'DEBIT',
      lastFourDigits: '',
      billingCycleDay: '',
      dueDayOfMonth: '',
      creditLimit: '',
      outstandingAmount: '',
    },
  })
  const cardType = form.watch('cardType')

  const saveCard = useMutation({
    mutationFn: (input: CardInput) =>
      editing ? coreApi.updateCard(editing.id, input) : coreApi.createCard(input),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['cards'] })
      setEditing(null)
      form.reset({
        issuer: '',
        nickname: '',
        cardType: 'DEBIT',
        lastFourDigits: '',
        billingCycleDay: '',
        dueDayOfMonth: '',
        creditLimit: '',
        outstandingAmount: '',
      })
    },
  })
  const archiveCard = useMutation({
    mutationFn: coreApi.archiveCard,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['cards'] }),
  })

  const submit = async (values: CardFormValues) => {
    setError('')
    try {
      await saveCard.mutateAsync(toCardInput(values))
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the card.'))
    }
  }

  const cards = cardsQuery.data
  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Finance</p><h1>Cards</h1></div>
        <button
          className="secondary-button"
          type="button"
          aria-pressed={includeArchived}
          onClick={() => {
            setIncludeArchived((current) => !current)
            setPageNumber(0)
          }}
        >
          {includeArchived ? 'Hide archived' : 'Include archived'}
        </button>
      </div>
      <p className="page-description">
        Store safe card metadata only. LuxSpend never asks for or stores full
        card numbers, CVV, or PIN. Card balances are manually maintained and
        are not linked to account balances or transactions.
      </p>
      {error && <div className="form-error" role="alert">{error}</div>}

      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit card' : 'Add card'}</h2>
          <form className="standard-form" onSubmit={form.handleSubmit(submit)} noValidate>
            <label htmlFor="card-issuer">Issuer</label>
            <input
              id="card-issuer"
              maxLength={100}
              aria-invalid={Boolean(form.formState.errors.issuer)}
              {...form.register('issuer', {
                required: 'Issuer is required',
                maxLength: { value: 100, message: 'Issuer must be 100 characters or fewer' },
              })}
            />
            {form.formState.errors.issuer && <span className="field-error">{form.formState.errors.issuer.message}</span>}

            <label htmlFor="card-nickname">Nickname</label>
            <input
              id="card-nickname"
              maxLength={100}
              aria-invalid={Boolean(form.formState.errors.nickname)}
              {...form.register('nickname', {
                required: 'Nickname is required',
                maxLength: { value: 100, message: 'Nickname must be 100 characters or fewer' },
              })}
            />
            {form.formState.errors.nickname && <span className="field-error">{form.formState.errors.nickname.message}</span>}

            <label htmlFor="card-type">Card type</label>
            <select id="card-type" {...form.register('cardType', { required: true })}>
              <option value="DEBIT">Debit</option>
              <option value="CREDIT">Credit</option>
            </select>

            <label htmlFor="card-last-four">Last four digits (optional)</label>
            <input
              id="card-last-four"
              type="text"
              inputMode="numeric"
              autoComplete="off"
              maxLength={4}
              pattern="[0-9]{4}"
              placeholder="1234"
              aria-describedby="card-number-help"
              aria-invalid={Boolean(form.formState.errors.lastFourDigits)}
              {...form.register('lastFourDigits', {
                validate: (value) => !value || /^\d{4}$/.test(value) || 'Enter exactly four digits',
              })}
            />
            <small id="card-number-help" className="field-hint">
              Only the final four digits are accepted. Do not enter a full card number.
            </small>
            {form.formState.errors.lastFourDigits && <span className="field-error">{form.formState.errors.lastFourDigits.message}</span>}

            {cardType === 'CREDIT' && (
              <div className="credit-fields">
                <label htmlFor="card-billing-day">Statement closing day</label>
                <input
                  id="card-billing-day"
                  type="number"
                  min={1}
                  max={31}
                  step={1}
                  {...form.register('billingCycleDay', {
                    required: 'Statement closing day is required',
                    validate: dayOfMonth,
                  })}
                />
                {form.formState.errors.billingCycleDay && <span className="field-error">{form.formState.errors.billingCycleDay.message}</span>}

                <label htmlFor="card-due-day">Due day of month</label>
                <input
                  id="card-due-day"
                  type="number"
                  min={1}
                  max={31}
                  step={1}
                  {...form.register('dueDayOfMonth', {
                    required: 'Due day is required',
                    validate: dayOfMonth,
                  })}
                />
                {form.formState.errors.dueDayOfMonth && <span className="field-error">{form.formState.errors.dueDayOfMonth.message}</span>}

                <label htmlFor="card-limit">Credit limit (INR)</label>
                <input
                  id="card-limit"
                  inputMode="decimal"
                  {...form.register('creditLimit', {
                    required: 'Credit limit is required',
                    validate: positiveAmount,
                  })}
                />
                {form.formState.errors.creditLimit && <span className="field-error">{form.formState.errors.creditLimit.message}</span>}

                <label htmlFor="card-outstanding">Outstanding amount (INR)</label>
                <input
                  id="card-outstanding"
                  inputMode="decimal"
                  {...form.register('outstandingAmount', {
                    required: 'Outstanding amount is required',
                    validate: nonnegativeAmount,
                  })}
                />
                {form.formState.errors.outstandingAmount && <span className="field-error">{form.formState.errors.outstandingAmount.message}</span>}
                <small className="field-hint">Outstanding may exceed the limit; utilization can be over 100%.</small>
              </div>
            )}

            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={form.formState.isSubmitting || saveCard.isPending}>
                {saveCard.isPending ? 'Saving...' : editing ? 'Save card' : 'Add card'}
              </button>
              {editing && (
                <button type="button" className="secondary-button" onClick={() => {
                  setEditing(null)
                  form.reset()
                }}>Cancel</button>
              )}
            </div>
          </form>
        </section>

        <section className="panel">
          <h2>{includeArchived ? 'Cards' : 'Active cards'}</h2>
          {cardsQuery.isLoading && <div className="loading-state">Loading cards...</div>}
          {cardsQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load cards.</p>
              <button type="button" className="secondary-button" onClick={() => void cardsQuery.refetch()}>Try again</button>
            </div>
          )}
          {cards?.items.length === 0 && <p className="empty-state">No cards yet.</p>}
          <div className="card-list">
            {cards?.items.map((card) => (
              <article className="card-record" key={card.id}>
                <div className="card-record-heading">
                  <div>
                    <span className={`card-type-badge card-${card.cardType.toLowerCase()}`}>{card.cardType}</span>
                    <h3>{card.nickname}</h3>
                    <p>{card.issuer}{card.lastFourDigits ? ` · •••• ${card.lastFourDigits}` : ''}</p>
                  </div>
                  {card.archivedAt && <span className="goal-status status-archived">archived</span>}
                </div>
                {card.cardType === 'CREDIT' && (
                  <div className="card-details">
                    <div><span>Outstanding</span><strong>{formatMoney(card.outstandingAmount)}</strong></div>
                    <div><span>Credit limit</span><strong>{formatMoney(card.creditLimit)}</strong></div>
                    <div><span>Next due</span><strong>{card.nextDueDate ? formatDate(card.nextDueDate) : '—'}</strong></div>
                    <div><span>Statement / due day</span><strong>{card.billingCycleDay} / {card.dueDayOfMonth}</strong></div>
                    <div className="card-utilization">
                      <span>Utilization</span>
                      <strong>{card.utilizationPercent}%</strong>
                      <span className="goal-progress-track">
                        <span style={{ width: `${Math.max(0, Math.min(100, Number(card.utilizationPercent)))}%` }} />
                      </span>
                    </div>
                  </div>
                )}
                {card.cardType === 'DEBIT' && <p className="card-meta-note">Debit card metadata · no credit-cycle fields</p>}
                {!card.archivedAt && (
                  <div className="row-actions">
                    <button type="button" onClick={() => {
                      setEditing(card)
                      form.reset({
                        issuer: card.issuer,
                        nickname: card.nickname,
                        cardType: card.cardType,
                        lastFourDigits: card.lastFourDigits ?? '',
                        billingCycleDay: card.billingCycleDay?.toString() ?? '',
                        dueDayOfMonth: card.dueDayOfMonth?.toString() ?? '',
                        creditLimit: card.creditLimit ?? '',
                        outstandingAmount: card.outstandingAmount ?? '',
                      })
                    }}>Edit</button>
                    <button type="button" onClick={() => {
                      if (window.confirm(`Archive "${card.nickname}"?`)) archiveCard.mutate(card.id)
                    }}>Archive</button>
                  </div>
                )}
              </article>
            ))}
          </div>
          {cards && cards.totalPages > 1 && (
            <div className="pagination-controls">
              <button className="secondary-button" type="button" disabled={pageNumber === 0} onClick={() => setPageNumber((current) => Math.max(0, current - 1))}>Previous</button>
              <span>Page {cards.page + 1} of {cards.totalPages}</span>
              <button className="secondary-button" type="button" disabled={pageNumber + 1 >= cards.totalPages} onClick={() => setPageNumber((current) => current + 1)}>Next</button>
            </div>
          )}
        </section>
      </div>
    </div>
  )
}
