import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { getAuthError } from '../../auth/getAuthError'
import {
  coreApi,
  type InvestmentCreateInput,
  type InvestmentUpdateInput,
  type InvestmentValuationInput,
} from '../../../services/financeApi'
import { formatDate, formatMoney } from '../../../utils/money'
import type { Investment, InvestmentAssetType } from '../../../types/finance'

interface PositionFormValues {
  assetType: InvestmentAssetType
  name: string
  purchaseDate: string
  investedAmount: string
  units: string
  currentValue: string
  valuationDate: string
}

interface ValuationFormValues {
  valuationDate: string
  currentValue: string
  investedAmount: string
}

const assetTypes: Array<{ value: InvestmentAssetType; label: string }> = [
  { value: 'MUTUAL_FUND', label: 'Mutual fund' },
  { value: 'STOCK', label: 'Stock' },
  { value: 'FIXED_DEPOSIT', label: 'Fixed deposit' },
  { value: 'GOLD', label: 'Gold' },
  { value: 'CRYPTOCURRENCY', label: 'Cryptocurrency' },
  { value: 'RECURRING_DEPOSIT', label: 'Recurring deposit' },
  { value: 'OTHER', label: 'Other' },
]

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

function validateMoney(value: string, allowZero = false) {
  const validFormat = /^\d+(\.\d{1,2})?$/.test(value)
  return validFormat && (allowZero ? Number(value) >= 0 : Number(value) > 0)
    ? true
    : allowZero
      ? 'Enter zero or a positive amount with up to 2 decimal places'
      : 'Enter a positive amount with up to 2 decimal places'
}

function formatPercent(value: string | null) {
  return value === null ? '—' : `${value}%`
}

export function InvestmentsPage() {
  const queryClient = useQueryClient()
  const today = getFinancialDate()
  const [includeArchived, setIncludeArchived] = useState(false)
  const [pageNumber, setPageNumber] = useState(0)
  const [valuationPageNumber, setValuationPageNumber] = useState(0)
  const [editing, setEditing] = useState<Investment | null>(null)
  const [selected, setSelected] = useState<Investment | null>(null)
  const [error, setError] = useState('')
  const summaryQuery = useQuery({
    queryKey: ['investment-summary'],
    queryFn: coreApi.investmentSummary,
  })
  const investmentsQuery = useQuery({
    queryKey: ['investments', includeArchived, pageNumber],
    queryFn: () => coreApi.investments(includeArchived, pageNumber),
  })
  const positionForm = useForm<PositionFormValues>({
    defaultValues: {
      assetType: 'MUTUAL_FUND',
      name: '',
      purchaseDate: today,
      investedAmount: '',
      units: '',
      currentValue: '',
      valuationDate: today,
    },
  })
  const valuationForm = useForm<ValuationFormValues>({
    defaultValues: { valuationDate: today, currentValue: '', investedAmount: '' },
  })
  const selectedPurchaseDate = positionForm.watch('purchaseDate')

  const refreshInvestmentData = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['investments'] }),
      queryClient.invalidateQueries({ queryKey: ['investment-summary'] }),
      queryClient.invalidateQueries({ queryKey: ['investment-valuations'] }),
    ])
  }

  const savePosition = useMutation({
    mutationFn: (values: PositionFormValues) => {
      const common: InvestmentUpdateInput = {
        assetType: values.assetType,
        name: values.name.trim(),
        purchaseDate: values.purchaseDate,
        investedAmount: values.investedAmount,
        units: values.units || undefined,
      }
      if (editing) return coreApi.updateInvestment(editing.id, common)
      const create: InvestmentCreateInput = {
        ...common,
        currentValue: values.currentValue,
        valuationDate: values.valuationDate,
      }
      return coreApi.createInvestment(create)
    },
    onSuccess: async () => {
      await refreshInvestmentData()
      setEditing(null)
      positionForm.reset({
        assetType: 'MUTUAL_FUND',
        name: '',
        purchaseDate: today,
        investedAmount: '',
        units: '',
        currentValue: '',
        valuationDate: today,
      })
    },
  })
  const archivePosition = useMutation({
    mutationFn: coreApi.archiveInvestment,
    onSuccess: refreshInvestmentData,
  })
  const saveValuation = useMutation({
    mutationFn: ({ id, input }: { id: string; input: InvestmentValuationInput }) =>
      coreApi.addInvestmentValuation(id, input),
    onSuccess: async () => {
      await refreshInvestmentData()
      valuationForm.reset({ valuationDate: today, currentValue: '', investedAmount: '' })
    },
  })
  const valuationsQuery = useQuery({
    queryKey: ['investment-valuations', selected?.id, valuationPageNumber],
    queryFn: () => coreApi.investmentValuations(selected!.id, valuationPageNumber),
    enabled: selected !== null,
  })

  const submitPosition = async (values: PositionFormValues) => {
    setError('')
    try {
      await savePosition.mutateAsync(values)
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the investment.'))
    }
  }

  const submitValuation = async (values: ValuationFormValues) => {
    if (!selected) return
    setError('')
    try {
      await saveValuation.mutateAsync({
        id: selected.id,
        input: {
          valuationDate: values.valuationDate,
          currentValue: values.currentValue,
          investedAmount: values.investedAmount || undefined,
        },
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the valuation.'))
    }
  }

  const summary = summaryQuery.data
  const positions = investmentsQuery.data
  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Finance</p><h1>Investments</h1></div>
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
        Manually tracked INR positions and dated valuations. Investment records
        are informational and do not change account balances or expense totals.
      </p>
      {error && <div className="form-error" role="alert">{error}</div>}

      {summaryQuery.isLoading ? (
        <div className="loading-state">Loading portfolio summary...</div>
      ) : summaryQuery.isError ? (
        <div className="page-state" role="alert">
          <p>Unable to load the portfolio summary.</p>
          <button className="secondary-button" type="button" onClick={() => void summaryQuery.refetch()}>Try again</button>
        </div>
      ) : summary ? (
        <section className="stat-grid" aria-label="Portfolio summary">
          <article className="stat-card"><p>Invested</p><strong>{formatMoney(summary.investedAmount)}</strong></article>
          <article className="stat-card"><p>Current value</p><strong>{formatMoney(summary.currentValue)}</strong></article>
          <article className="stat-card">
            <p>Profit / loss</p>
            <strong className={Number(summary.profitLoss) < 0 ? 'negative' : 'positive'}>{formatMoney(summary.profitLoss)}</strong>
            <small>{formatPercent(summary.roiPercent)} ROI · {summary.positionCount} positions</small>
          </article>
        </section>
      ) : null}

      {summary?.byAssetType.length ? (
        <section className="panel">
          <h2>By asset type</h2>
          <div className="breakdown-grid">
            {summary.byAssetType.map((item) => (
              <article className="breakdown-card" key={item.assetType}>
                <strong>{assetTypes.find((type) => type.value === item.assetType)?.label ?? item.assetType}</strong>
                <span>{item.positionCount} positions</span>
                <span>{formatMoney(item.currentValue)} current</span>
                <span>{formatPercent(item.roiPercent)} ROI</span>
              </article>
            ))}
          </div>
        </section>
      ) : null}

      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit position' : 'Add position'}</h2>
          <form className="standard-form" onSubmit={positionForm.handleSubmit(submitPosition)} noValidate>
            <label htmlFor="investment-asset-type">Asset type</label>
            <select id="investment-asset-type" {...positionForm.register('assetType', { required: true })}>
              {assetTypes.map((type) => <option key={type.value} value={type.value}>{type.label}</option>)}
            </select>

            <label htmlFor="investment-name">Name</label>
            <input
              id="investment-name"
              maxLength={150}
              aria-invalid={Boolean(positionForm.formState.errors.name)}
              {...positionForm.register('name', {
                required: 'Name is required',
                maxLength: { value: 150, message: 'Name must be 150 characters or fewer' },
              })}
            />
            {positionForm.formState.errors.name && <span className="field-error">{positionForm.formState.errors.name.message}</span>}

            <label htmlFor="investment-purchase-date">Purchase date</label>
            <input
              id="investment-purchase-date"
              type="date"
              max={today}
              aria-invalid={Boolean(positionForm.formState.errors.purchaseDate)}
              {...positionForm.register('purchaseDate', {
                required: 'Purchase date is required',
                validate: (value) => value <= today || 'Purchase date cannot be in the future',
              })}
            />
            {positionForm.formState.errors.purchaseDate && <span className="field-error">{positionForm.formState.errors.purchaseDate.message}</span>}

            <label htmlFor="investment-invested">Invested amount (INR)</label>
            <input
              id="investment-invested"
              inputMode="decimal"
              {...positionForm.register('investedAmount', {
                required: 'Invested amount is required',
                validate: (value) => validateMoney(value),
              })}
            />
            {positionForm.formState.errors.investedAmount && <span className="field-error">{positionForm.formState.errors.investedAmount.message}</span>}

            <label htmlFor="investment-units">Units (optional)</label>
            <input
              id="investment-units"
              inputMode="decimal"
              {...positionForm.register('units', {
                validate: (value) => !value || (/^\d+(\.\d{1,6})?$/.test(value) && Number(value) > 0)
                  ? true
                  : 'Units must be positive with up to 6 decimal places',
              })}
            />
            {positionForm.formState.errors.units && <span className="field-error">{positionForm.formState.errors.units.message}</span>}

            {!editing && (
              <>
                <label htmlFor="investment-current-value">Current value (INR)</label>
                <input
                  id="investment-current-value"
                  inputMode="decimal"
                  {...positionForm.register('currentValue', {
                    required: 'Current value is required',
                    validate: (value) => validateMoney(value, true),
                  })}
                />
                {positionForm.formState.errors.currentValue && <span className="field-error">{positionForm.formState.errors.currentValue.message}</span>}

                <label htmlFor="investment-valuation-date">Valuation date</label>
                <input
                  id="investment-valuation-date"
                  type="date"
                  min={selectedPurchaseDate}
                  max={today}
                  {...positionForm.register('valuationDate', {
                    required: 'Valuation date is required',
                    validate: (value) =>
                      value <= today && value >= positionForm.getValues('purchaseDate')
                        ? true
                        : 'Valuation date must be between purchase date and today',
                  })}
                />
                {positionForm.formState.errors.valuationDate && <span className="field-error">{positionForm.formState.errors.valuationDate.message}</span>}
              </>
            )}

            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={positionForm.formState.isSubmitting || savePosition.isPending}>
                {savePosition.isPending ? 'Saving...' : editing ? 'Save position' : 'Add position'}
              </button>
              {editing && (
                <button type="button" className="secondary-button" onClick={() => {
                  setEditing(null)
                  positionForm.reset()
                }}>Cancel</button>
              )}
            </div>
          </form>
        </section>

        <section className="panel">
          <h2>{includeArchived ? 'Positions' : 'Active positions'}</h2>
          {investmentsQuery.isLoading && <div className="loading-state">Loading positions...</div>}
          {investmentsQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load investments.</p>
              <button className="secondary-button" type="button" onClick={() => void investmentsQuery.refetch()}>Try again</button>
            </div>
          )}
          {positions?.items.length === 0 && <p className="empty-state">No investment positions yet.</p>}
          <div className="record-list">
            {positions?.items.map((position) => (
              <article className="investment-row" key={position.id}>
                <button className="investment-select" type="button" onClick={() => {
                  setSelected(position)
                  setValuationPageNumber(0)
                  valuationForm.reset({
                    valuationDate: today,
                    currentValue: position.currentValue,
                    investedAmount: position.investedAmount,
                  })
                }}>
                  <span>
                    <strong>{position.name}</strong>
                    <small>{assetTypes.find((type) => type.value === position.assetType)?.label ?? position.assetType} · Valued {formatDate(position.valuationDate)}</small>
                  </span>
                  <span className="investment-value">
                    <strong>{formatMoney(position.currentValue)}</strong>
                    <small className={Number(position.profitLoss) < 0 ? 'negative' : 'positive'}>
                      {formatMoney(position.profitLoss)} ({formatPercent(position.roiPercent)})
                    </small>
                  </span>
                </button>
                <div className="row-actions">
                  <button type="button" onClick={() => {
                    setEditing(position)
                    positionForm.reset({
                      assetType: position.assetType,
                      name: position.name,
                      purchaseDate: position.purchaseDate,
                      investedAmount: position.investedAmount,
                      units: position.units ?? '',
                      currentValue: position.currentValue,
                      valuationDate: position.valuationDate,
                    })
                  }} disabled={Boolean(position.archivedAt)}>Edit</button>
                  <button type="button" onClick={() => {
                    setSelected(position)
                    setValuationPageNumber(0)
                    valuationForm.reset({
                      valuationDate: today,
                      currentValue: position.currentValue,
                      investedAmount: position.investedAmount,
                    })
                  }}>History</button>
                  {!position.archivedAt && (
                    <button type="button" onClick={() => {
                      if (window.confirm(`Archive "${position.name}"? Its valuation history will remain available.`)) {
                        archivePosition.mutate(position.id)
                      }
                    }}>Archive</button>
                  )}
                </div>
              </article>
            ))}
          </div>
          {positions && positions.totalPages > 1 && (
            <div className="pagination-controls">
              <button className="secondary-button" type="button" disabled={pageNumber === 0} onClick={() => setPageNumber((current) => Math.max(0, current - 1))}>Previous</button>
              <span>Page {positions.page + 1} of {positions.totalPages}</span>
              <button className="secondary-button" type="button" disabled={pageNumber + 1 >= positions.totalPages} onClick={() => setPageNumber((current) => current + 1)}>Next</button>
            </div>
          )}
        </section>
      </div>

      {selected && (
        <section className="panel" aria-labelledby="valuation-history-heading">
          <div className="page-heading">
            <div><p className="eyebrow">{selected.name}</p><h2 id="valuation-history-heading">Valuation history</h2></div>
            <button type="button" className="secondary-button" onClick={() => setSelected(null)}>Close</button>
          </div>
          {!selected.archivedAt && (
            <>
              <p className="history-note">
                A valuation on an existing date replaces that date's snapshot.
                Leave invested amount blank to use the position's current cost basis.
              </p>
              <form className="standard-form valuation-form" onSubmit={valuationForm.handleSubmit(submitValuation)} noValidate>
                <label htmlFor="valuation-date">Valuation date</label>
                <input
                  id="valuation-date"
                  type="date"
                  min={selected.purchaseDate}
                  max={today}
                  {...valuationForm.register('valuationDate', {
                    required: 'Valuation date is required',
                    validate: (value) =>
                      value >= selected.purchaseDate && value <= today ||
                      'Valuation date must be between purchase date and today',
                  })}
                />
                {valuationForm.formState.errors.valuationDate && <span className="field-error">{valuationForm.formState.errors.valuationDate.message}</span>}

                <label htmlFor="valuation-current-value">Current value (INR)</label>
                <input
                  id="valuation-current-value"
                  inputMode="decimal"
                  {...valuationForm.register('currentValue', {
                    required: 'Current value is required',
                    validate: (value) => validateMoney(value, true),
                  })}
                />
                {valuationForm.formState.errors.currentValue && <span className="field-error">{valuationForm.formState.errors.currentValue.message}</span>}

                <label htmlFor="valuation-invested-amount">Invested amount snapshot (optional)</label>
                <input
                  id="valuation-invested-amount"
                  inputMode="decimal"
                  {...valuationForm.register('investedAmount', {
                    validate: (value) => !value || validateMoney(value),
                  })}
                />
                {valuationForm.formState.errors.investedAmount && <span className="field-error">{valuationForm.formState.errors.investedAmount.message}</span>}
                <button className="primary-button" type="submit" disabled={saveValuation.isPending}>
                  {saveValuation.isPending ? 'Saving...' : 'Save valuation'}
                </button>
              </form>
            </>
          )}

          {valuationsQuery.isLoading && <div className="loading-state">Loading valuation history...</div>}
          {valuationsQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load valuation history.</p>
              <button className="secondary-button" type="button" onClick={() => void valuationsQuery.refetch()}>Try again</button>
            </div>
          )}
          {valuationsQuery.data?.items.length === 0 && <p className="empty-state">No valuation history.</p>}
          <div className="record-list valuation-list">
            {valuationsQuery.data?.items.map((valuation) => (
              <article className="valuation-row" key={valuation.id}>
                <span><strong>{formatDate(valuation.valuationDate)}</strong><small>Invested {formatMoney(valuation.investedAmount)}</small></span>
                <span><strong>{formatMoney(valuation.currentValue)}</strong><small className={Number(valuation.profitLoss) < 0 ? 'negative' : 'positive'}>{formatMoney(valuation.profitLoss)} · {formatPercent(valuation.roiPercent)}</small></span>
              </article>
            ))}
          </div>
          {valuationsQuery.data && valuationsQuery.data.totalPages > 1 && (
            <div className="pagination-controls">
              <button
                className="secondary-button"
                type="button"
                disabled={valuationPageNumber === 0}
                onClick={() => setValuationPageNumber((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span>Page {valuationsQuery.data.page + 1} of {valuationsQuery.data.totalPages}</span>
              <button
                className="secondary-button"
                type="button"
                disabled={valuationPageNumber + 1 >= valuationsQuery.data.totalPages}
                onClick={() => setValuationPageNumber((current) => current + 1)}
              >
                Next
              </button>
            </div>
          )}
        </section>
      )}
    </div>
  )
}
