import { useQuery } from '@tanstack/react-query'
import { coreApi } from '../coreApi'
import { formatMoney, formatDate } from '../money'

export function DashboardPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ['dashboard'],
    queryFn: coreApi.dashboard,
  })

  if (isLoading) return <div className="loading-state">Loading dashboard...</div>
  if (isError) {
    return (
      <section className="page-state" role="alert">
        <h1>Dashboard unavailable</h1>
        <button type="button" className="primary-button" onClick={() => void refetch()}>
          Try again
        </button>
      </section>
    )
  }
  if (!data) return null

  const change = data.monthlyExpenses.changePercent
  return (
    <div className="page-container">
      <div className="page-heading">
        <div>
          <p className="eyebrow">Overview</p>
          <h1>Dashboard</h1>
        </div>
        <span className="period-label">{formatDate(data.period.from)}–{formatDate(data.period.to)}</span>
      </div>

      <div className="stat-grid">
        <article className="stat-card">
          <p>Total balance</p>
          <strong>{formatMoney(data.totalBalance)}</strong>
        </article>
        <article className="stat-card">
          <p>Month expenses</p>
          <strong>{formatMoney(data.monthlyExpenses.currentAmount)}</strong>
          <small>
            {change === null
              ? 'Comparison unavailable'
              : `${Number(change) >= 0 ? '+' : ''}${change}% from previous period`}
          </small>
        </article>
        <article className="stat-card">
          <p>Active accounts</p>
          <strong>{data.accountBalances.length}</strong>
        </article>
      </div>

      <div className="dashboard-grid">
        <section className="panel">
          <h2>Top categories</h2>
          {data.topCategories.length === 0 ? (
            <p className="empty-state">No expenses in this period.</p>
          ) : (
            <div className="category-bars">
              {data.topCategories.map((category) => (
                <div key={category.categoryId} className="category-row">
                  <div>
                    <span>{category.categoryName}</span>
                    <strong>{formatMoney(category.amount)}</strong>
                  </div>
                  <div className="bar-track">
                    <span style={{ width: `${Math.max(0, Number(category.percentage))}%` }} />
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="panel">
          <h2>Recent activity</h2>
          {data.recentActivities.length === 0 ? (
            <p className="empty-state">No recent transactions.</p>
          ) : (
            <div className="activity-list">
              {data.recentActivities.map((activity) => (
                <div className="activity-row" key={activity.id}>
                  <div>
                    <strong>{activity.description || activity.categoryName || activity.type}</strong>
                    <span>{formatDate(activity.date)} · {activity.type}</span>
                  </div>
                  <strong className={activity.type === 'EXPENSE' ? 'negative' : 'positive'}>
                    {activity.type === 'EXPENSE' ? '-' : activity.type === 'INCOME' ? '+' : ''}
                    {formatMoney(activity.amount)}
                  </strong>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  )
}
