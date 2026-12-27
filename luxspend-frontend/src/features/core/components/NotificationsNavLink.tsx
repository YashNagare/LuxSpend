import { useQuery } from '@tanstack/react-query'
import { NavLink } from 'react-router-dom'
import { coreApi } from '../coreApi'

export function NotificationsNavLink() {
  const unreadCount = useQuery({
    queryKey: ['notification-unread-count'],
    queryFn: coreApi.unreadNotificationCount,
  })

  return (
    <NavLink to="/notifications" aria-label="Notifications">
      Notifications
      {unreadCount.isError ? (
        <span className="notification-count-error" title="Unread count unavailable">!</span>
      ) : unreadCount.data && unreadCount.data.count > 0 ? (
        <span className="notification-badge" aria-label={`${unreadCount.data.count} unread`}>
          {unreadCount.data.count > 99 ? '99+' : unreadCount.data.count}
        </span>
      ) : null}
    </NavLink>
  )
}
