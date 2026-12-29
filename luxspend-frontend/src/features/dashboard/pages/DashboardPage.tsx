import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { coreApi } from '../../../services/financeApi'
import { formatDate, formatMoney } from '../../../utils/money'

export function DashboardPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ['dashboard'],
    queryFn: coreApi.dashboard,
  })

  if (isLoading) {
    return (
      <div className="loading-state dashboard-loading" role="status">
        <span className="loading-orbit" aria-hidden="true" />
        Preparing your financial overview...
      </div>
    )
  }

  if (isError) {
    return (
      <section className="page-state panel dashboard-error" role="alert">
        <span className="state-symbol" aria-hidden="true">!</span>
        <p className="eyebrow">Connection interrupted</p>
        <h1>Your overview couldn't load</h1>
        <p>The latest request failed. Check your connection and try again.</p>
        <button type="button" className="primary-button" onClick={() => void refetch()}>
          Try again
        </button>
      </section>
    )
  }

  if (!data) return null

  const change = data.monthlyExpenses.changePercent
  const topCategory = data.topCategories[0]

  return (
    <div className="page-container dashboard-page">
      <div className="page-heading dashboard-heading">
        <div>
          <p className="eyebrow">FINANCIAL OVERVIEW</p>
          <h1>The bigger picture.</h1>
          <p className="dashboard-intro">A considered view of where your money stands.</p>
        </div>
        <span className="period-label dashboard-period">
          <span className="period-indicator" aria-hidden="true" />
          {formatDate(data.period.from)} – {formatDate(data.period.to)}
        </span>
      </div>

      <section className="balance-hero" aria-label="Balance and monthly spending">
        <div className="balance-hero-main">
          <p className="hero-label">TOTAL ACCOUNT BALANCE</p>
          <strong className="balance-total">{formatMoney(data.totalBalance)}</strong>
          <p className="balance-caption">
            Across {data.accountBalances.length} active {data.accountBalances.length === 1 ? 'account' : 'accounts'}
          </p>
          <div className="balance-actions">
            <Link className="hero-primary-link" to="/transactions">
              View transactions <span aria-hidden="true">↗</span>
            </Link>
            <Link className="hero-secondary-link" to="/accounts">Your accounts</Link>
          </div>
        </div>

        <div className="hero-spending-card">
          <div className="hero-spending-heading">
            <span className="hero-label">SPENDING THIS PERIOD</span>
            <span className="spending-orbit" aria-hidden="true">↘</span>
          </div>
          <strong>{formatMoney(data.monthlyExpenses.currentAmount)}</strong>
          <span className="spending-dates">
            {formatDate(data.monthlyExpenses.currentPeriod.from)} – {formatDate(data.monthlyExpenses.currentPeriod.to)}
          </span>
          {change === null ? (
            <span className="trend-pill trend-neutral">No previous period to compare</span>
          ) : (
            <span className={`trend-pill ${Number(change) > 0 ? 'trend-up' : 'trend-down'}`}>
              {Number(change) > 0 ? '↑' : Number(change) < 0 ? '↓' : '→'} {Math.abs(Number(change))}% vs previous period
            </span>
          )}
        </div>
        <div className="hero-decoration hero-decoration-one" aria-hidden="true" />
        <div className="hero-decoration hero-decoration-two" aria-hidden="true" />
      </section>

      <div className="dashboard-signal-grid">
        <article className="signal-card">
          <span className="signal-icon signal-icon-gold" aria-hidden="true">▣</span>
          <div>
            <span className="signal-label">ACTIVE ACCOUNTS</span>
            <strong>{data.accountBalances.length}</strong>
            <span className="signal-detail">Tracked in your workspace</span>
          </div>
          <Link to="/accounts" aria-label="View accounts">↗</Link>
        </article>
        <article className="signal-card">
          <span className="signal-icon signal-icon-slate" aria-hidden="true">◇</span>
          <div>
            <span className="signal-label">TOP SPENDING CATEGORY</span>
            <strong>{topCategory?.categoryName || 'Not available yet'}</strong>
            <span className="signal-detail">
              {topCategory ? formatMoney(topCategory.amount) : 'Categories appear as you track expenses'}
            </span>
          </div>
          <Link to="/categories" aria-label="View categories">↗</Link>
        </article>
      </div>

      <div className="dashboard-grid dashboard-content-grid">
        <section className="panel dashboard-panel" aria-labelledby="category-heading">
          <div className="dashboard-panel-heading">
            <div>
              <p className="eyebrow">WHERE IT GOES</p>
              <h2 id="category-heading">Spending breakdown</h2>
            </div>
            <Link to="/analytics" className="panel-link">Explore analytics <span aria-hidden="true">↗</span></Link>
          </div>
          {data.topCategories.length === 0 ? (
            <div className="dashboard-empty">
              <span aria-hidden="true">◇</span>
              <p>No expenses in this period.</p>
              <Link to="/transactions">Add your first transaction</Link>
            </div>
          ) : (
            <div className="category-bars dashboard-category-bars">
              {data.topCategories.map((category, index) => {
                const percentage = Number(category.percentage)
                const barWidth = Number.isFinite(percentage) ? Math.min(100, Math.max(0, percentage)) : 0
                return (
                  <div key={category.categoryId} className="category-row dashboard-category-row">
                    <div className="dashboard-category-label">
                      <span className={`category-rank category-rank-${index % 4}`} aria-hidden="true" />
                      <span>{category.categoryName}</span>
                      <strong>{formatMoney(category.amount)}</strong>
                    </div>
                    <div className="bar-track" role="img" aria-label={`${category.percentage}% of spending`}>
                      <span style={{ width: `${barWidth}%` }} />
                    </div>
                    <span className="category-percentage">{category.percentage}%</span>
                  </div>
                )
              })}
            </div>
          )}
        </section>

        <section className="panel dashboard-panel" aria-labelledby="activity-heading">
          <div className="dashboard-panel-heading">
            <div>
              <p className="eyebrow">LATEST MOVEMENT</p>
              <h2 id="activity-heading">Recent activity</h2>
            </div>
            <Link to="/transactions" className="panel-link">See all <span aria-hidden="true">↗</span></Link>
          </div>
          {data.recentActivities.length === 0 ? (
            <div className="dashboard-empty">
              <span aria-hidden="true">⌁</span>
              <p>No recent activity yet.</p>
              <Link to="/transactions">Start tracking your money</Link>
            </div>
          ) : (
            <div className="activity-list dashboard-activity-list">
              {data.recentActivities.map((activity) => {
                const description = activity.description || activity.merchant || activity.categoryName
                  || (activity.type === 'TRANSFER' ? 'Account transfer' : activity.type)
                const prefix = activity.type === 'EXPENSE' ? '−' : activity.type === 'INCOME' ? '+' : ''
                const activityLabel = activity.type === 'EXPENSE' ? 'Expense'
                  : activity.type === 'INCOME' ? 'Income' : 'Transfer'
                return (
                  <div className="activity-row dashboard-activity-row" key={activity.id}>
                    <span className={`activity-symbol activity-symbol-${activity.type.toLowerCase()}`} aria-hidden="true">
                      {activity.type === 'EXPENSE' ? '↗' : activity.type === 'INCOME' ? '↙' : '⇄'}
                    </span>
                    <div className="activity-copy">
                      <strong>{description}</strong>
                      <span>{formatDate(activity.date)} <i aria-hidden="true">·</i> {activityLabel}</span>
                    </div>
                    <strong className={`activity-amount ${activity.type === 'EXPENSE' ? 'negative' : activity.type === 'INCOME' ? 'positive' : ''}`}>
                      {prefix}{formatMoney(activity.amount)}
                    </strong>
                  </div>
                )
              })}
            </div>
          )}
        </section>
      </div>
    </div>
  )
}
