import axios from 'axios'
import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useFieldArray, useForm } from 'react-hook-form'
import { getAuthError } from '../../auth/getAuthError'
import {
  coreApi,
  type CreateBudgetInput,
  type UpdateBudgetInput,
} from '../../../services/financeApi'
import { formatMoney } from '../../../utils/money'

interface BudgetFormValues {
  totalLimit: string
  categoryLimits: Array<{ categoryId: string; amount: string }>
}

function currentMonthInFinancialTimezone() {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
  }).formatToParts(new Date())
  const part = (type: string) => parts.find((item) => item.type === type)?.value ?? ''
  return `${part('year')}-${part('month')}`
}

function isNotFound(error: unknown) {
  return axios.isAxiosError(error) && error.response?.status === 404
}

function positiveAmount(value: string) {
  return /^\d+(\.\d{1,2})?$/.test(value) && Number(value) > 0
    ? true
    : 'Enter a positive amount with up to 2 decimal places'
}

function percentageWidth(value: string) {
  return Math.max(0, Math.min(100, Number(value)))
}

export function BudgetsPage() {
  const queryClient = useQueryClient()
  const [month, setMonth] = useState(currentMonthInFinancialTimezone)
  const [error, setError] = useState('')
  const categoriesQuery = useQuery({
    queryKey: ['categories'],
    queryFn: () => coreApi.categories(false),
  })
  const budgetQuery = useQuery({
    queryKey: ['budget', month],
    queryFn: () => coreApi.budgetForMonth(`${month}-01`),
    retry: (failureCount, queryError) =>
      !isNotFound(queryError) && failureCount < 1,
  })
  const form = useForm<BudgetFormValues>({
    defaultValues: { totalLimit: '', categoryLimits: [] },
  })
  const { reset } = form
  const { fields, append, remove } = useFieldArray({
    control: form.control,
    name: 'categoryLimits',
  })
  const isMissingBudget = budgetQuery.isError && isNotFound(budgetQuery.error)
  const budget = budgetQuery.data

  useEffect(() => {
    if (budget) {
      reset({
        totalLimit: budget.totalLimit,
        categoryLimits: budget.categoryLimits.map((limit) => ({
          categoryId: limit.categoryId,
          amount: limit.limit,
        })),
      })
    } else if (isMissingBudget) {
      reset({ totalLimit: '', categoryLimits: [] })
    }
  }, [budget, isMissingBudget, reset])

  const refreshBudget = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['budget', month] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
    ])
  }
  const saveBudget = useMutation({
    mutationFn: (values: BudgetFormValues) => {
      const categoryLimits = values.categoryLimits.map((limit) => ({
        categoryId: limit.categoryId,
        amount: limit.amount,
      }))
      if (budget) {
        const input: UpdateBudgetInput = {
          totalLimit: values.totalLimit,
          categoryLimits,
        }
        return coreApi.updateBudget(budget.id, input)
      }
      const input: CreateBudgetInput = {
        monthStart: `${month}-01`,
        totalLimit: values.totalLimit,
        categoryLimits,
      }
      return coreApi.createBudget(input)
    },
    onSuccess: refreshBudget,
  })
  const archiveBudget = useMutation({
    mutationFn: coreApi.archiveBudget,
    onSuccess: refreshBudget,
  })

  const submit = async (values: BudgetFormValues) => {
    setError('')
    try {
      await saveBudget.mutateAsync(values)
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the budget.'))
    }
  }

  const expenseCategories = (categoriesQuery.data ?? []).filter(
    (category) => category.type === 'EXPENSE',
  )
  const monthLabel = new Intl.DateTimeFormat('en-IN', {
    month: 'long',
    year: 'numeric',
    timeZone: 'Asia/Kolkata',
  }).format(new Date(`${month}-01T00:00:00Z`))

  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Finance</p><h1>Budgets</h1></div>
        <label className="month-picker">
          <span>Budget month</span>
          <input
            aria-label="Budget month"
            type="month"
            value={month}
            disabled={saveBudget.isPending || archiveBudget.isPending}
            onChange={(event) => setMonth(event.target.value)}
          />
        </label>
      </div>
      <p className="page-description">
        Monthly spending limits are informational and never block transactions.
        Actual expenses and category totals are calculated by the backend.
      </p>
      {error && <div className="form-error" role="alert">{error}</div>}

      {budgetQuery.isLoading ? (
        <div className="loading-state">Loading {monthLabel} budget...</div>
      ) : budgetQuery.isError && !isMissingBudget ? (
        <section className="page-state" role="alert">
          <p>Unable to load this month's budget.</p>
          <button type="button" className="secondary-button" onClick={() => void budgetQuery.refetch()}>Try again</button>
        </section>
      ) : (
        <>
          {budget && (
            <section className="stat-grid" aria-label="Monthly budget summary">
              <article className="stat-card"><p>Monthly limit</p><strong>{formatMoney(budget.totalLimit)}</strong></article>
              <article className="stat-card"><p>Spent</p><strong>{formatMoney(budget.totalSpent)}</strong><small>{budget.spentPercent}% used</small></article>
              <article className="stat-card">
                <p>Remaining</p>
                <strong className={Number(budget.remaining) < 0 ? 'negative' : 'positive'}>{formatMoney(budget.remaining)}</strong>
                <small>{monthLabel}</small>
              </article>
            </section>
          )}

          {budget && (
            <section className="panel">
              <h2>Category limits</h2>
              {budget.categoryLimits.length === 0 ? (
                <p className="empty-state">No category limits. Only the overall monthly limit applies.</p>
              ) : (
                <div className="budget-category-list">
                  {budget.categoryLimits.map((limit) => (
                    <article className="budget-category-row" key={limit.categoryId}>
                      <div className="budget-category-heading">
                        <strong>{limit.categoryName}</strong>
                        <span>{formatMoney(limit.spent)} of {formatMoney(limit.limit)}</span>
                      </div>
                      <span className="goal-progress-track">
                        <span
                          className={Number(limit.spentPercent) > 100 ? 'budget-over' : ''}
                          style={{ width: `${percentageWidth(limit.spentPercent)}%` }}
                        />
                      </span>
                      <div className="budget-category-footer">
                        <small>{limit.spentPercent}% spent</small>
                        <small className={Number(limit.remaining) < 0 ? 'negative' : ''}>{formatMoney(limit.remaining)} remaining</small>
                      </div>
                    </article>
                  ))}
                </div>
              )}
            </section>
          )}

          <section className="panel">
            <h2>{budget ? 'Edit budget' : `Create ${monthLabel} budget`}</h2>
            {isMissingBudget && <p className="empty-state">No active budget exists for this month yet.</p>}
            <form className="standard-form" onSubmit={form.handleSubmit(submit)} noValidate>
              <label htmlFor="budget-total-limit">Overall limit (INR)</label>
              <input
                id="budget-total-limit"
                inputMode="decimal"
                aria-invalid={Boolean(form.formState.errors.totalLimit)}
                {...form.register('totalLimit', {
                  required: 'Overall limit is required',
                  validate: positiveAmount,
                })}
              />
              {form.formState.errors.totalLimit && <span className="field-error">{form.formState.errors.totalLimit.message}</span>}

              <div className="budget-limits-heading">
                <div>
                  <h3>Category allocations</h3>
                  <p>Limits are portions of the overall budget. Parent categories include descendant spending; parent and child limits cannot overlap.</p>
                </div>
                <button
                  type="button"
                  className="secondary-button"
                  disabled={expenseCategories.length === 0}
                  onClick={() => append({ categoryId: '', amount: '' })}
                >
                  Add category
                </button>
              </div>
              {expenseCategories.length === 0 && <p className="empty-state">Add expense categories before setting category limits.</p>}
              <div className="budget-limit-fields">
                {fields.map((field, index) => (
                  <div className="budget-limit-input-row" key={field.id}>
                    <div>
                      <label htmlFor={`budget-category-${index}`}>Expense category</label>
                      <select
                        id={`budget-category-${index}`}
                        aria-invalid={Boolean(form.formState.errors.categoryLimits?.[index]?.categoryId)}
                        {...form.register(`categoryLimits.${index}.categoryId`, {
                          required: 'Select an expense category',
                        })}
                      >
                        <option value="">Select category</option>
                        {expenseCategories.map((category) => (
                          <option key={category.id} value={category.id}>
                            {category.name}
                          </option>
                        ))}
                      </select>
                      {form.formState.errors.categoryLimits?.[index]?.categoryId && (
                        <span className="field-error">{form.formState.errors.categoryLimits[index]?.categoryId?.message}</span>
                      )}
                    </div>
                    <div>
                      <label htmlFor={`budget-category-limit-${index}`}>Limit (INR)</label>
                      <input
                        id={`budget-category-limit-${index}`}
                        inputMode="decimal"
                        aria-invalid={Boolean(form.formState.errors.categoryLimits?.[index]?.amount)}
                        {...form.register(`categoryLimits.${index}.amount`, {
                          required: 'Category limit is required',
                          validate: positiveAmount,
                        })}
                      />
                      {form.formState.errors.categoryLimits?.[index]?.amount && (
                        <span className="field-error">{form.formState.errors.categoryLimits[index]?.amount?.message}</span>
                      )}
                    </div>
                    <button
                      type="button"
                      className="remove-limit-button"
                      aria-label={`Remove category limit ${index + 1}`}
                      onClick={() => remove(index)}
                    >
                      Remove
                    </button>
                  </div>
                ))}
              </div>

              <div className="form-actions">
                <button className="primary-button" type="submit" disabled={form.formState.isSubmitting || saveBudget.isPending}>
                  {saveBudget.isPending ? 'Saving...' : budget ? 'Save budget' : 'Create budget'}
                </button>
                {budget && (
                  <button
                    type="button"
                    className="danger-button"
                    onClick={() => {
                      if (window.confirm(`Archive the ${monthLabel} budget?`)) archiveBudget.mutate(budget.id)
                    }}
                    disabled={archiveBudget.isPending}
                  >
                    {archiveBudget.isPending ? 'Archiving...' : 'Archive budget'}
                  </button>
                )}
              </div>
            </form>
          </section>
        </>
      )}
    </div>
  )
}
