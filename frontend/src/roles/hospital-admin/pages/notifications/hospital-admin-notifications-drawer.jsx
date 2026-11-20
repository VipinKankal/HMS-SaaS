import { useEffect, useRef, useState } from 'react'
import { Archive, Bell, Check, FlaskConical, Settings2, ShieldCheck, UserRound, UserRoundCog, X } from 'lucide-react'
import './hospital-admin-notifications-drawer.css'

const filters = ['All', 'Unread', 'Archived']
const categoryIcons = {
  Staff: UserRoundCog,
  Services: FlaskConical,
  Profile: UserRound,
  Security: ShieldCheck,
}
const destinations = {
  staff: 'staff',
  radiology: 'radiology',
  profile: 'profile',
  security: 'profile',
}
const emptyStates = {
  All: 'You are all caught up. New updates will appear here.',
  Unread: 'You are all caught up on unread notifications.',
  Archived: 'Archived notifications will appear here.',
}

function formatRelativeTime(value) {
  const elapsed = Math.max(0, Date.now() - new Date(value).getTime())
  const minutes = Math.floor(elapsed / 60000)
  const hours = Math.floor(elapsed / 3600000)
  const days = Math.floor(elapsed / 86400000)

  if (minutes < 60) return `${Math.max(1, minutes)} min ago`
  if (hours < 24) return `${hours} hr${hours === 1 ? '' : 's'} ago`
  return `${days} day${days === 1 ? '' : 's'} ago`
}

export function HospitalAdminNotificationsDrawer({
  open,
  onClose,
  onNavigate,
  onViewAll,
  notifications,
  setNotifications,
}) {
  const dialogRef = useRef(null)
  const [activeFilter, setActiveFilter] = useState('All')
  const activeNotifications = notifications.filter((notification) => !notification.archived)
  const unreadCount = activeNotifications.filter((notification) => !notification.read).length
  const archivedCount = notifications.length - activeNotifications.length
  const counts = {
    All: activeNotifications.length,
    Unread: unreadCount,
    Archived: archivedCount,
  }
  const visibleNotifications = notifications.filter((notification) => {
    if (activeFilter === 'Archived') return Boolean(notification.archived)
    if (notification.archived) return false
    if (activeFilter === 'Unread') return !notification.read
    return true
  })

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return

    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()
  }, [open])

  const markAsRead = (id) => {
    setNotifications((current) => current.map((notification) => (
      notification.id === id ? { ...notification, read: true } : notification
    )))
  }

  const archiveNotification = (id) => {
    setNotifications((current) => current.map((notification) => (
      notification.id === id ? { ...notification, archived: true, read: true } : notification
    )))
  }

  const openNotification = (notification) => {
    if (!notification.read) markAsRead(notification.id)
    const destination = destinations[notification.destination]
    if (destination) onNavigate?.(destination)
  }

  return (
    <dialog
      ref={dialogRef}
      id="hospital-admin-notifications-dialog"
      className="notifications-drawer-dialog"
      aria-labelledby="notifications-drawer-title"
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      onClick={(event) => {
        if (event.target === dialogRef.current) onClose()
      }}
    >
      <aside className="notifications-drawer" aria-label="Notifications panel">
        <header className="notifications-drawer-header">
          <h2 id="notifications-drawer-title">Notifications</h2>
          <div className="notifications-drawer-header-actions">
            <button
              type="button"
              className="notifications-drawer-icon-button"
              aria-label="Manage notifications"
              onClick={onViewAll}
            >
              <Settings2 size={18} aria-hidden="true" />
            </button>
            <button
              type="button"
              className="notifications-drawer-icon-button"
              aria-label="Close notifications"
              onClick={onClose}
              autoFocus
            >
              <X size={18} aria-hidden="true" />
            </button>
          </div>
        </header>

        <div className="notifications-drawer-tabs" role="group" aria-label="Notification filters">
          {filters.map((filter) => (
            <button
              key={filter}
              className={`notifications-drawer-tab ${activeFilter === filter ? 'is-active' : ''}`}
              type="button"
              aria-pressed={activeFilter === filter}
              onClick={() => setActiveFilter(filter)}
            >
              <span>{filter}</span>
              <span className={`notifications-drawer-count count-${filter.toLowerCase()}`}>{counts[filter]}</span>
            </button>
          ))}
        </div>

        <div
          id="notifications-drawer-list"
          className="notifications-drawer-list"
          role="region"
          aria-label={`${activeFilter} notifications`}
          aria-live="polite"
        >
          {visibleNotifications.length === 0 ? (
            <div className="notifications-drawer-empty" role="status">
              <span className="notifications-drawer-empty-icon"><Bell size={19} aria-hidden="true" /></span>
              <p>{emptyStates[activeFilter]}</p>
            </div>
          ) : (
            visibleNotifications.map((notification) => {
              const Icon = categoryIcons[notification.category] ?? Bell
              const destination = destinations[notification.destination]

              return (
                <article
                  className={`notifications-drawer-item ${notification.read ? 'is-read' : 'is-unread'}`}
                  key={notification.id}
                >
                  <span className={`notifications-drawer-avatar category-${notification.category.toLowerCase()}`} aria-hidden="true">
                    <Icon size={18} />
                  </span>
                  <div className="notifications-drawer-item-content">
                    <div className="notifications-drawer-item-heading">
                      <button
                        type="button"
                        className="notifications-drawer-item-title"
                        onClick={() => openNotification(notification)}
                        disabled={!destination}
                      >
                        {notification.title}
                      </button>
                      {!notification.read && <span className="notifications-drawer-unread-dot" aria-label="Unread" />}
                    </div>
                    <p className="notifications-drawer-message">{notification.message}</p>
                    <p className="notifications-drawer-meta">
                      {formatRelativeTime(notification.createdAt)} <span aria-hidden="true">·</span> {notification.category}
                    </p>
                    <div className="notifications-drawer-item-actions">
                      {!notification.read && (
                        <button
                          type="button"
                          className="notifications-drawer-action action-primary"
                          onClick={() => markAsRead(notification.id)}
                          aria-label={`Mark ${notification.title} as read`}
                        >
                          <Check size={14} aria-hidden="true" />
                          Mark read
                        </button>
                      )}
                      {!notification.archived && (
                        <button
                          type="button"
                          className="notifications-drawer-action action-secondary"
                          onClick={() => archiveNotification(notification.id)}
                          aria-label={`Archive ${notification.title}`}
                        >
                          <Archive size={14} aria-hidden="true" />
                          Archive
                        </button>
                      )}
                    </div>
                  </div>
                </article>
              )
            })
          )}
        </div>

        <footer className="notifications-drawer-footer">
          <button type="button" onClick={onViewAll}>View all notifications</button>
        </footer>
      </aside>
    </dialog>
  )
}
