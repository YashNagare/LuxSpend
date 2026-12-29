import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { coreApi } from '../../../services/financeApi'
import { formatMoney } from '../../../utils/money'

function isoDate(date: Date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function initialPeriod() {
  const now = new Date()
  return {
    from: isoDate(new Date(now.getFullYear(), now.getMonth(), 1)),
    to: isoDate(now),
  }
}

export function AnalyticsPage() {
  const initial = initialPeriod()
  const [period, setPeriod] = useState(initial)
  const [applied, setApplied] = useState(initial)
  const [categoryType, setCategoryType] = useState<'INCOME' | 'EXPENSE'>('EXPENSE')
  const [error, setError] = useState('')

  const overview = useQuery({
    queryKey: ['analytics-overview', applied],
    queryFn: () => coreApi.analyticsOverview(applied.from, applied.to),
  })
  const cashFlow = useQuery({
    queryKey: ['analytics-cash-flow', applied],
    queryFn: () => coreApi.analyticsCashFlow(applied.from, applied.to),
  })
  const categories = useQuery({
    queryKey: ['analytics-categories', applied, categoryType],
    queryFn: () => coreApi.analyticsCategories(applied.from, applied.to, categoryType),
  })
  const accounts = useQuery({
    queryKey: ['analytics-accounts', applied],
    queryFn: () => coreApi.analyticsAccounts(applied.from, applied.to),
  })
  const paymentModes = useQuery({
    queryKey: ['analytics-payment-modes', applied],
    queryFn: () => coreApi.analyticsPaymentModes(applied.from, applied.to),
  })
  const merchants = useQuery({
    queryKey: ['analytics-merchants', applied],
    queryFn: () => coreApi.analyticsMerchants(applied.from, applied.to),
  })
  const insights = useQuery({
    queryKey: ['insights', applied],
    queryFn: () => coreApi.insights(applied.from, applied.to),
  })

  const applyPeriod = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (period.from > period.to) {
      setError('The start date must be on or before the end date.')
      return
    }
    setError('')
    setApplied(period)
  }

  const breakdownMax = (items: Array<{ amount: string }>) =>
    Math.max(...items.map((item) => Number(item.amount) || 0), 1)

  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Reports</p><h1>Analytics</h1></div>
        <form className="analytics-period" onSubmit={applyPeriod}>
          <label>From<input type="date" value={period.from} onChange={(event) => setPeriod((current) => ({ ...current, from: event.target.value }))} /></label>
          <label>To<input type="date" value={period.to} onChange={(event) => setPeriod((current) => ({ ...current, to: event.target.value }))} /></label>
          <button className="secondary-button" type="submit">Apply</button>
        </form>
      </div>
      {error && <div className="form-error" role="alert">{error}</div>}

      {overview.isLoading && <div className="loading-state">Loading analytics...</div>}
      {overview.isError && (
        <section className="page-state" role="alert">
          <p>Unable to load analytics.</p>
          <button className="secondary-button" type="button" onClick={() => void overview.refetch()}>Try again</button>
        </section>
      )}
      {overview.data && (
        <>
          <section className="stat-grid" aria-label="Analytics summary">
            <div className="stat-card"><p>Income</p><strong className="positive">{formatMoney(overview.data.income)}</strong></div>
            <div className="stat-card"><p>Expenses</p><strong className="negative">{formatMoney(overview.data.expenses)}</strong></div>
            <div className="stat-card"><p>Net savings</p><strong>{formatMoney(overview.data.netSavings)}</strong></div>
          </section>

          {insights.isLoading && <div className="loading-state">Loading insights...</div>}
          {insights.data && insights.data.length > 0 && (
            <section className="panel insight-panel">
              <h2>Insights</h2>
              <div className="insight-list">
                {insights.data.map((insight) => (
                  <article key={insight.code}>
                    <strong>{insight.title}</strong>
                    <p>{insight.description}</p>
                  </article>
                ))}
              </div>
            </section>
          )}

          <section className="analytics-grid">
            <div className="panel">
              <div className="panel-heading-row">
                <h2>Monthly cash flow</h2>
              </div>
              {cashFlow.isLoading && <div className="loading-state">Loading cash flow...</div>}
              {cashFlow.data?.months.map((month) => {
                const max = Math.max(
                  ...cashFlow.data!.months.map((item) => Math.max(Number(item.income) || 0, Number(item.expenses) || 0)),
                  1,
                )
                return (
                  <div className="cash-flow-row" key={month.monthStart}>
                    <strong>{new Intl.DateTimeFormat('en-IN', { month: 'short', year: 'numeric' }).format(new Date(`${month.monthStart.slice(0, 10)}T12:00:00`))}</strong>
                    <div><span>Income</span><div className="bar-track"><i className="bar-income" style={{ width: `${((Number(month.income) || 0) / max) * 100}%` }} /></div><strong>{formatMoney(month.income)}</strong></div>
                    <div><span>Expenses</span><div className="bar-track"><i className="bar-expense" style={{ width: `${((Number(month.expenses) || 0) / max) * 100}%` }} /></div><strong>{formatMoney(month.expenses)}</strong></div>
                  </div>
                )
              })}
            </div>

            <div className="panel">
              <div className="panel-heading-row">
                <h2>Category breakdown</h2>
                <select aria-label="Category breakdown type" value={categoryType} onChange={(event) => setCategoryType(event.target.value as 'INCOME' | 'EXPENSE')}>
                  <option value="EXPENSE">Expenses</option>
                  <option value="INCOME">Income</option>
                </select>
              </div>
              {categories.data?.items.map((item) => (
                <div className="breakdown-row" key={item.categoryId}>
                  <span>{item.name}</span>
                  <div className="bar-track"><i style={{ width: `${((Number(item.amount) || 0) / breakdownMax(categories.data!.items)) * 100}%` }} /></div>
                  <strong>{formatMoney(item.amount)}</strong>
                </div>
              ))}
              {categories.data?.items.length === 0 && <p className="empty-state">No category totals for this period.</p>}
            </div>

            <div className="panel">
              <h2>Accounts</h2>
              {accounts.data?.items.map((item) => (
                <div className="breakdown-row" key={item.accountId}>
                  <span>{item.name}</span>
                  <div className="bar-track"><i style={{ width: `${((Number(item.amount) || 0) / breakdownMax(accounts.data!.items)) * 100}%` }} /></div>
                  <strong>{formatMoney(item.amount)}</strong>
                </div>
              ))}
              {accounts.data?.items.length === 0 && <p className="empty-state">No account totals for this period.</p>}
            </div>

            <div className="panel">
              <h2>Payment modes</h2>
              {paymentModes.data?.items.map((item) => (
                <div className="breakdown-row" key={`${item.paymentMode}-${item.type}`}>
                  <span>{item.paymentMode.replaceAll('_', ' ')}</span>
                  <div className="bar-track"><i style={{ width: `${((Number(item.amount) || 0) / breakdownMax(paymentModes.data!.items)) * 100}%` }} /></div>
                  <strong>{formatMoney(item.amount)}</strong>
                </div>
              ))}
              {paymentModes.data?.items.length === 0 && <p className="empty-state">No payment mode totals for this period.</p>}
            </div>

            <div className="panel">
              <h2>Top merchants</h2>
              {merchants.data?.items.map((item) => (
                <div className="merchant-row" key={item.merchant}>
                  <div><strong>{item.merchant}</strong><span>{item.transactionCount} transactions</span></div>
                  <strong>{formatMoney(item.amount)}</strong>
                </div>
              ))}
              {merchants.data?.items.length === 0 && <p className="empty-state">No merchant totals for this period.</p>}
            </div>
          </section>
        </>
      )}
    </div>
  )
}
