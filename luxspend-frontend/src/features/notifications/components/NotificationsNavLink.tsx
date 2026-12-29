import { useQuery } from '@tanstack/react-query'
import { NavLink } from 'react-router-dom'
import { coreApi } from '../../../services/financeApi'

interface NotificationsNavLinkProps {
  glyph?: string
  variant?: 'sidebar' | 'topbar'
}

export function NotificationsNavLink({
  glyph = '◌',
  variant = 'sidebar',
}: NotificationsNavLinkProps) {
  const unreadCount = useQuery({
    queryKey: ['notification-unread-count'],
    queryFn: coreApi.unreadNotificationCount,
  })

  return (
    <NavLink
      className={variant === 'topbar' ? 'topbar-notification' : 'sidebar-link'}
      to="/notifications"
      aria-label="Notifications"
    >
      <span className={variant === 'topbar' ? 'topbar-notification-icon' : 'sidebar-glyph'} aria-hidden="true">
        {glyph}
      </span>
      <span>Notifications</span>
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
