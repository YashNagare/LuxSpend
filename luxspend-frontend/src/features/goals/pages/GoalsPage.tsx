import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { getAuthError } from '../../auth/getAuthError'
import {
  coreApi,
  type GoalContributionInput,
  type GoalInput,
} from '../../../services/financeApi'
import { formatDate, formatMoney } from '../../../utils/money'
import type { Goal, GoalContributionType } from '../../../types/finance'
import { getRequestAttempt, type RequestAttempt } from '../../../utils/requestIdempotency'

interface GoalFormValues {
  name: string
  targetAmount: string
  targetDate: string
}

interface ContributionFormValues {
  type: GoalContributionType
  amount: string
  contributionDate: string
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

function positiveAmount(value: string) {
  return /^\d+(\.\d{1,2})?$/.test(value) && Number(value) > 0
    ? true
    : 'Enter a positive amount with up to 2 decimal places'
}

export function GoalsPage() {
  const queryClient = useQueryClient()
  const today = getFinancialDate()
  const contributionAttempt = useRef<RequestAttempt | null>(null)
  const [includeArchived, setIncludeArchived] = useState(false)
  const [pageNumber, setPageNumber] = useState(0)
  const [contributionPage, setContributionPage] = useState(0)
  const [editing, setEditing] = useState<Goal | null>(null)
  const [selected, setSelected] = useState<Goal | null>(null)
  const [error, setError] = useState('')
  const goalsQuery = useQuery({
    queryKey: ['goals', includeArchived, pageNumber],
    queryFn: () => coreApi.goals(includeArchived, pageNumber),
  })
  const contributionsQuery = useQuery({
    queryKey: ['goal-contributions', selected?.id, contributionPage],
    queryFn: () => coreApi.goalContributions(selected!.id, contributionPage),
    enabled: selected !== null,
  })
  const goalForm = useForm<GoalFormValues>({
    defaultValues: { name: '', targetAmount: '', targetDate: '' },
  })
  const contributionForm = useForm<ContributionFormValues>({
    defaultValues: {
      type: 'CONTRIBUTION',
      amount: '',
      contributionDate: today,
      description: '',
    },
  })

  const refreshGoalData = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['goals'] }),
      queryClient.invalidateQueries({ queryKey: ['goal-contributions'] }),
    ])
  }
  const saveGoal = useMutation({
    mutationFn: (values: GoalInput) =>
      editing ? coreApi.updateGoal(editing.id, values) : coreApi.createGoal(values),
    onSuccess: async () => {
      await refreshGoalData()
      setEditing(null)
      goalForm.reset({ name: '', targetAmount: '', targetDate: '' })
    },
  })
  const archiveGoal = useMutation({
    mutationFn: coreApi.archiveGoal,
    onSuccess: refreshGoalData,
  })
  const addContribution = useMutation({
    mutationFn: ({
      goalId,
      input,
      idempotencyKey,
    }: {
      goalId: string
      input: GoalContributionInput
      idempotencyKey: string
    }) => coreApi.addGoalContribution(goalId, input, idempotencyKey),
    onSuccess: async () => {
      contributionAttempt.current = null
      await refreshGoalData()
      contributionForm.reset({
        type: 'CONTRIBUTION',
        amount: '',
        contributionDate: today,
        description: '',
      })
    },
  })

  const submitGoal = async (values: GoalFormValues) => {
    setError('')
    const input: GoalInput = {
      name: values.name.trim(),
      targetAmount: values.targetAmount,
      targetDate: values.targetDate || undefined,
    }
    try {
      await saveGoal.mutateAsync(input)
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the goal.'))
    }
  }

  const submitContribution = async (values: ContributionFormValues) => {
    if (!selected) return
    setError('')
    const input: GoalContributionInput = {
      type: values.type,
      amount: values.amount,
      contributionDate: values.contributionDate,
      description: values.description.trim() || undefined,
    }
    const attemptInput = { goalId: selected.id, ...input }
    contributionAttempt.current = getRequestAttempt(
      attemptInput,
      contributionAttempt.current,
    )
    try {
      await addContribution.mutateAsync({
        goalId: selected.id,
        input,
        idempotencyKey: contributionAttempt.current.key,
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the goal contribution.'))
    }
  }

  const onContributionSubmit = (event: FormEvent<HTMLFormElement>) => {
    void contributionForm.handleSubmit(submitContribution)(event)
  }

  const goals = goalsQuery.data
  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Finance</p><h1>Goals</h1></div>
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
        Track savings progress with dated contributions and withdrawals. Goal
        activity is informational and does not change account balances.
      </p>
      {error && <div className="form-error" role="alert">{error}</div>}

      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit goal' : 'Create a goal'}</h2>
          <form className="standard-form" onSubmit={goalForm.handleSubmit(submitGoal)} noValidate>
            <label htmlFor="goal-name">Goal name</label>
            <input
              id="goal-name"
              maxLength={100}
              aria-invalid={Boolean(goalForm.formState.errors.name)}
              {...goalForm.register('name', {
                required: 'Goal name is required',
                maxLength: { value: 100, message: 'Name must be 100 characters or fewer' },
              })}
            />
            {goalForm.formState.errors.name && <span className="field-error">{goalForm.formState.errors.name.message}</span>}

            <label htmlFor="goal-target">Target amount (INR)</label>
            <input
              id="goal-target"
              inputMode="decimal"
              aria-invalid={Boolean(goalForm.formState.errors.targetAmount)}
              {...goalForm.register('targetAmount', {
                required: 'Target amount is required',
                validate: positiveAmount,
              })}
            />
            {goalForm.formState.errors.targetAmount && <span className="field-error">{goalForm.formState.errors.targetAmount.message}</span>}

            <label htmlFor="goal-target-date">Target date (optional)</label>
            <input id="goal-target-date" type="date" {...goalForm.register('targetDate')} />

            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={goalForm.formState.isSubmitting || saveGoal.isPending}>
                {saveGoal.isPending ? 'Saving...' : editing ? 'Save goal' : 'Create goal'}
              </button>
              {editing && (
                <button type="button" className="secondary-button" onClick={() => {
                  setEditing(null)
                  goalForm.reset({ name: '', targetAmount: '', targetDate: '' })
                }}>Cancel</button>
              )}
            </div>
          </form>
        </section>

        <section className="panel">
          <h2>{includeArchived ? 'Goals' : 'Active goals'}</h2>
          {goalsQuery.isLoading && <div className="loading-state">Loading goals...</div>}
          {goalsQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load goals.</p>
              <button type="button" className="secondary-button" onClick={() => void goalsQuery.refetch()}>Try again</button>
            </div>
          )}
          {goals?.items.length === 0 && <p className="empty-state">No goals yet.</p>}
          <div className="record-list">
            {goals?.items.map((goal) => {
              const progress = Math.max(0, Math.min(100, Number(goal.progressPercent)))
              return (
                <article className="goal-row" key={goal.id}>
                  <button className="goal-select" type="button" onClick={() => {
                    setSelected(goal)
                    setContributionPage(0)
                    contributionForm.reset({
                      type: 'CONTRIBUTION',
                      amount: '',
                      contributionDate: today,
                      description: '',
                    })
                  }}>
                    <span className="goal-main">
                      <span className="goal-title">
                        <strong>{goal.name}</strong>
                        <small className={`goal-status status-${goal.status.toLowerCase()}`}>{goal.status.toLowerCase()}</small>
                      </span>
                      <span className="goal-progress-track">
                        <span style={{ width: `${progress}%` }} />
                      </span>
                      <span className="goal-amounts">
                        <small>{formatMoney(goal.savedAmount)} saved of {formatMoney(goal.targetAmount)}</small>
                        <small>{formatMoney(goal.remainingAmount)} remaining · {goal.progressPercent}%</small>
                      </span>
                      {goal.targetDate && <small>Target {formatDate(goal.targetDate)}</small>}
                    </span>
                  </button>
                  <div className="row-actions">
                    <button type="button" disabled={Boolean(goal.archivedAt)} onClick={() => {
                      setEditing(goal)
                      goalForm.reset({
                        name: goal.name,
                        targetAmount: goal.targetAmount,
                        targetDate: goal.targetDate ?? '',
                      })
                    }}>Edit</button>
                    {!goal.archivedAt && (
                      <button type="button" onClick={() => {
                        if (window.confirm(`Archive "${goal.name}"? Contribution history will be retained.`)) {
                          archiveGoal.mutate(goal.id)
                        }
                      }}>Archive</button>
                    )}
                  </div>
                </article>
              )
            })}
          </div>
          {goals && goals.totalPages > 1 && (
            <div className="pagination-controls">
              <button type="button" className="secondary-button" disabled={pageNumber === 0} onClick={() => setPageNumber((current) => Math.max(0, current - 1))}>Previous</button>
              <span>Page {goals.page + 1} of {goals.totalPages}</span>
              <button type="button" className="secondary-button" disabled={pageNumber + 1 >= goals.totalPages} onClick={() => setPageNumber((current) => current + 1)}>Next</button>
            </div>
          )}
        </section>
      </div>

      {selected && (
        <section className="panel" aria-labelledby="goal-activity-heading">
          <div className="page-heading">
            <div><p className="eyebrow">{selected.name}</p><h2 id="goal-activity-heading">Contribution history</h2></div>
            <button type="button" className="secondary-button" onClick={() => setSelected(null)}>Close</button>
          </div>
          {!selected.archivedAt && (
            <>
              <p className="history-note">
                Withdrawals are checked against the goal balance on their event
                date. The backend validates the balance and prevents it going below zero.
              </p>
              <form className="standard-form contribution-form" onSubmit={onContributionSubmit} noValidate>
                <label htmlFor="contribution-type">Activity</label>
                <select id="contribution-type" {...contributionForm.register('type', { required: true })}>
                  <option value="CONTRIBUTION">Contribution</option>
                  <option value="WITHDRAWAL">Withdrawal</option>
                </select>

                <label htmlFor="contribution-amount">Amount (INR)</label>
                <input
                  id="contribution-amount"
                  inputMode="decimal"
                  aria-invalid={Boolean(contributionForm.formState.errors.amount)}
                  {...contributionForm.register('amount', {
                    required: 'Amount is required',
                    validate: positiveAmount,
                  })}
                />
                {contributionForm.formState.errors.amount && <span className="field-error">{contributionForm.formState.errors.amount.message}</span>}

                <label htmlFor="contribution-date">Activity date</label>
                <input
                  id="contribution-date"
                  type="date"
                  max={today}
                  {...contributionForm.register('contributionDate', {
                    required: 'Activity date is required',
                    validate: (value) => value <= today || 'Activity date cannot be in the future',
                  })}
                />
                {contributionForm.formState.errors.contributionDate && <span className="field-error">{contributionForm.formState.errors.contributionDate.message}</span>}

                <label htmlFor="contribution-description">Description (optional)</label>
                <input id="contribution-description" maxLength={200} {...contributionForm.register('description', {
                  maxLength: { value: 200, message: 'Description must be 200 characters or fewer' },
                })} />
                {contributionForm.formState.errors.description && <span className="field-error">{contributionForm.formState.errors.description.message}</span>}

                <button className="primary-button" type="submit" disabled={contributionForm.formState.isSubmitting || addContribution.isPending}>
                  {addContribution.isPending ? 'Saving...' : 'Add activity'}
                </button>
              </form>
            </>
          )}
          {contributionsQuery.isLoading && <div className="loading-state">Loading contribution history...</div>}
          {contributionsQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load contribution history.</p>
              <button type="button" className="secondary-button" onClick={() => void contributionsQuery.refetch()}>Try again</button>
            </div>
          )}
          {contributionsQuery.data?.items.length === 0 && <p className="empty-state">No contribution activity yet.</p>}
          <div className="record-list">
            {contributionsQuery.data?.items.map((item) => (
              <article className="goal-contribution-row" key={item.id}>
                <div>
                  <strong>{item.description || (item.type === 'CONTRIBUTION' ? 'Contribution' : 'Withdrawal')}</strong>
                  <span>{formatDate(item.contributionDate)} · {item.type.toLowerCase()}</span>
                </div>
                <strong className={item.type === 'WITHDRAWAL' ? 'negative' : 'positive'}>
                  {item.type === 'WITHDRAWAL' ? '−' : '+'}{formatMoney(item.amount)}
                </strong>
              </article>
            ))}
          </div>
          {contributionsQuery.data && contributionsQuery.data.totalPages > 1 && (
            <div className="pagination-controls">
              <button type="button" className="secondary-button" disabled={contributionPage === 0} onClick={() => setContributionPage((current) => Math.max(0, current - 1))}>Previous</button>
              <span>Page {contributionsQuery.data.page + 1} of {contributionsQuery.data.totalPages}</span>
              <button type="button" className="secondary-button" disabled={contributionPage + 1 >= contributionsQuery.data.totalPages} onClick={() => setContributionPage((current) => current + 1)}>Next</button>
            </div>
          )}
        </section>
      )}
    </div>
  )
}
