import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { getAuthError } from '../../auth/getAuthError'
import { coreApi } from '../../../services/financeApi'
import { formatDate } from '../../../utils/money'
import type { NotificationType } from '../../../types/finance'

const notificationTypes: Array<{ value: NotificationType; label: string }> = [
  { value: 'BILL_DUE_SOON', label: 'Bill due soon' },
  { value: 'BILL_DUE_TODAY', label: 'Bill due today' },
  { value: 'CARD_DUE_SOON', label: 'Card due soon' },
  { value: 'CARD_DUE_TODAY', label: 'Card due today' },
]

function getNotificationTypeLabel(type: NotificationType) {
  return notificationTypes.find((item) => item.value === type)?.label ?? type
}

export function NotificationsPage() {
  const queryClient = useQueryClient()
  const [type, setType] = useState<NotificationType | ''>('')
  const [includeDismissed, setIncludeDismissed] = useState(false)
  const [pageNumber, setPageNumber] = useState(0)
  const notificationsQuery = useQuery({
    queryKey: ['notifications', type, includeDismissed, pageNumber],
    queryFn: () =>
      coreApi.notifications(type || undefined, includeDismissed, pageNumber),
  })
  const unreadCountQuery = useQuery({
    queryKey: ['notification-unread-count'],
    queryFn: coreApi.unreadNotificationCount,
  })

  const refreshNotifications = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['notifications'] }),
      queryClient.invalidateQueries({ queryKey: ['notification-unread-count'] }),
    ])
  }
  const markRead = useMutation({
    mutationFn: coreApi.markNotificationRead,
    onSuccess: refreshNotifications,
  })
  const markAllRead = useMutation({
    mutationFn: coreApi.markAllNotificationsRead,
    onSuccess: refreshNotifications,
  })
  const dismiss = useMutation({
    mutationFn: coreApi.dismissNotification,
    onSuccess: refreshNotifications,
  })

  const notifications = notificationsQuery.data
  const actionError = markRead.error ?? markAllRead.error ?? dismiss.error
  return (
    <div className="page-container">
      <div className="page-heading notifications-page-heading">
        <div><p className="eyebrow">Updates</p><h1>Notifications</h1></div>
        <div className="notification-toolbar">
          <label>
            <span className="visually-hidden">Filter notifications</span>
            <select
              className="filter-select"
              aria-label="Filter notifications"
              value={type}
              onChange={(event) => {
                setType(notificationTypes.find((item) => item.value === event.target.value)?.value ?? '')
                setPageNumber(0)
              }}
            >
              <option value="">All types</option>
              {notificationTypes.map((item) => (
                <option value={item.value} key={item.value}>{item.label}</option>
              ))}
            </select>
          </label>
          <label className="dismissed-toggle">
            <input
              type="checkbox"
              checked={includeDismissed}
              onChange={(event) => {
                setIncludeDismissed(event.target.checked)
                setPageNumber(0)
              }}
            />
            Include dismissed
          </label>
        </div>
      </div>

      <section className="notification-summary">
        <div>
          <strong>
            {unreadCountQuery.isLoading
              ? '…'
              : unreadCountQuery.isError
                ? 'Unavailable'
                : unreadCountQuery.data?.count ?? 0}
          </strong>
          <span>unread notifications</span>
        </div>
        {unreadCountQuery.isError && (
          <div className="notification-error" role="alert">
            Could not load unread count.
            <button type="button" onClick={() => void unreadCountQuery.refetch()}>Retry</button>
          </div>
        )}
        {(unreadCountQuery.data?.count ?? 0) > 0 && (
          <button
            type="button"
            className="secondary-button"
            disabled={markAllRead.isPending}
            onClick={() => markAllRead.mutate()}
          >
            {markAllRead.isPending ? 'Marking...' : 'Mark all as read'}
          </button>
        )}
      </section>
      {actionError && (
        <div className="form-error" role="alert">
          {getAuthError(actionError, 'Unable to update this notification.')}
        </div>
      )}

      {notificationsQuery.isLoading && <div className="loading-state">Loading notifications...</div>}
      {notificationsQuery.isError && (
        <section className="page-state" role="alert">
          <p>Unable to load notifications.</p>
          <button type="button" className="secondary-button" onClick={() => void notificationsQuery.refetch()}>Try again</button>
        </section>
      )}
      {notifications?.items.length === 0 && (
        <section className="panel">
          <p className="empty-state">
            {includeDismissed ? 'No notifications match this filter.' : 'You have no active notifications.'}
          </p>
        </section>
      )}

      <div className="notification-list">
        {notifications?.items.map((notification) => (
          <article
            className={`notification-card ${notification.readAt ? 'notification-read' : 'notification-unread'}`}
            key={notification.id}
          >
            <div className="notification-card-top">
              <div>
                <span className={`notification-type notification-${notification.type.toLowerCase()}`}>
                  {getNotificationTypeLabel(notification.type)}
                </span>
                {notification.dismissedAt && <span className="notification-dismissed-label">Dismissed</span>}
              </div>
              {!notification.readAt && <span className="unread-dot" aria-label="Unread" />}
            </div>
            <h2>{notification.title}</h2>
            <p>{notification.message}</p>
            <div className="notification-meta">
              <span>Due {formatDate(notification.dueDate)}</span>
              <span>Received {new Intl.DateTimeFormat('en-IN', {
                dateStyle: 'medium',
                timeStyle: 'short',
              }).format(new Date(notification.createdAt))}</span>
            </div>
            <div className="notification-actions">
              {notification.billId && (
                <Link to="/subscriptions" className="text-link">View bills</Link>
              )}
              {notification.cardId && (
                <Link to="/cards" className="text-link">View cards</Link>
              )}
              {!notification.readAt && !notification.dismissedAt && (
                <button
                  type="button"
                  onClick={() => markRead.mutate(notification.id)}
                  disabled={markRead.isPending}
                >
                  Mark as read
                </button>
              )}
              {!notification.dismissedAt && (
                <button
                  type="button"
                  className="notification-dismiss-button"
                  onClick={() => dismiss.mutate(notification.id)}
                  disabled={dismiss.isPending}
                >
                  Dismiss
                </button>
              )}
            </div>
          </article>
        ))}
      </div>

      {notifications && notifications.totalPages > 1 && (
        <div className="pagination-controls">
          <button
            className="secondary-button"
            type="button"
            disabled={pageNumber === 0}
            onClick={() => setPageNumber((current) => Math.max(0, current - 1))}
          >
            Previous
          </button>
          <span>Page {notifications.page + 1} of {notifications.totalPages}</span>
          <button
            className="secondary-button"
            type="button"
            disabled={pageNumber + 1 >= notifications.totalPages}
            onClick={() => setPageNumber((current) => current + 1)}
          >
            Next
          </button>
        </div>
      )}
    </div>
  )
}
