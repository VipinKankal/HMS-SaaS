import './hospital-admin-notifications.css';

import { useState } from 'react';
import {
  X,
  UserRoundCog,
  UserRound,
  ShieldCheck,
  FlaskConical,
  FileText,
  Clock3,
  CheckCheck,
  Check,
  Bell,
  ArrowRight,
} from 'lucide-react';

import { hospitalAdminBranch } from './hospital-admin-demo-data';

const filters = ['All', 'Unread', 'Read', 'Archived'];
const destinations = {
  staff: 'staff',
  radiology: 'radiology',
  profile: 'profile',
  departments: 'departments',
};
const categoryIcons = {
  Staff: UserRoundCog,
  Services: FlaskConical,
  Profile: UserRound,
  Security: ShieldCheck,
};
const emptyStates = {
  All: { title: 'No notifications yet', message: 'Updates and activities will appear here.' },
  Unread: { title: 'No unread notifications', message: 'You’re all caught up for now.' },
  Read: {
    title: 'No read notifications',
    message: 'Notifications you have read will appear here.',
  },
  Archived: {
    title: 'No archived notifications',
    message: 'Notifications you archive will appear here.',
  },
};

function formatDateTime(value) {
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(new Date(value));
}

export function HospitalAdminNotifications({ onNavigate, notifications, setNotifications }) {
  const [activeFilter, setActiveFilter] = useState('All');
  const [expandedId, setExpandedId] = useState(null);
  const activeNotifications = notifications.filter((notification) => !notification.archived);
  const unreadCount = activeNotifications.filter((notification) => !notification.read).length;
  const readCount = activeNotifications.length - unreadCount;
  const archivedCount = notifications.length - activeNotifications.length;
  const counts = {
    All: activeNotifications.length,
    Unread: unreadCount,
    Read: readCount,
    Archived: archivedCount,
  };
  const visibleNotifications = notifications.filter((notification) => {
    if (activeFilter === 'Archived') return Boolean(notification.archived);
    if (notification.archived) return false;
    if (activeFilter === 'Unread') return !notification.read;
    if (activeFilter === 'Read') return notification.read;
    return true;
  });

  const markAsRead = (id) => {
    setNotifications((current) =>
      current.map((notification) =>
        notification.id === id ? { ...notification, read: true } : notification
      )
    );
  };

  const handleOpen = (notification) => {
    if (!notification.read) markAsRead(notification.id);

    const destination = destinations[notification.destination];
    if (destination) {
      onNavigate?.(destination);
      return;
    }

    setExpandedId((current) => (current === notification.id ? null : notification.id));
  };

  const markAllAsRead = () => {
    setNotifications((current) =>
      current.map((notification) =>
        notification.archived ? notification : { ...notification, read: true }
      )
    );
  };

  const clearNotification = (id) => {
    setNotifications((current) => current.filter((notification) => notification.id !== id));
    setExpandedId((current) => (current === id ? null : current));
  };

  const clearAllNotifications = () => {
    setNotifications([]);
    setExpandedId(null);
  };

  return (
    <main className="notifications-page">
      <div className="breadcrumbs">
        <span>Hospital Admin</span>
        <ArrowRight size={13} aria-hidden="true" />
        <strong aria-current="page">Notifications</strong>
      </div>

      <div className="notifications-heading">
        <div>
          <span className="eyebrow">ACCOUNT ACTIVITY</span>
          <h1>Notifications</h1>
          <p>Your branch updates and activities.</p>
        </div>
        <div className="notification-heading-actions">
          <button
            className="secondary-button notification-mark-all"
            type="button"
            onClick={markAllAsRead}
            disabled={unreadCount === 0}
          >
            <CheckCheck size={15} aria-hidden="true" />
            Mark all as read
          </button>
          <button
            className="secondary-button notification-clear-all"
            type="button"
            onClick={clearAllNotifications}
            disabled={notifications.length === 0}
          >
            <X size={15} aria-hidden="true" />
            Clear all
          </button>
        </div>
      </div>

      <div className="prototype-note notification-prototype-note">
        <FileText size={14} aria-hidden="true" />
        <span>
          <strong>Notification preview</strong>
          <span className="note-divider">·</span>
          Changes are saved in this browser and remain after refresh.
        </span>
      </div>

      <section className="notification-summary" aria-label="Notification summary">
        <div className="notification-summary-icon">
          <Bell size={19} aria-hidden="true" />
        </div>
        <div className="notification-summary-copy">
          <span className="eyebrow">UNREAD NOTIFICATIONS</span>
          <div className="notification-summary-count">
            <strong aria-live="polite">{unreadCount}</strong>
            <span>{unreadCount === 1 ? 'update needs' : 'updates need'} your attention</span>
          </div>
        </div>
        <div className="notification-summary-context">
          <span>{hospitalAdminBranch.name}</span>
          <small>In-app only</small>
        </div>
      </section>

      <section className="notification-list-panel" aria-labelledby="notification-list-title">
        <div className="notification-list-heading">
          <div>
            <span className="eyebrow">YOUR INBOX</span>
            <h2 id="notification-list-title">Recent activity</h2>
          </div>
          <span className="notification-total">{activeNotifications.length} total</span>
        </div>

        <div className="notification-filters" role="group" aria-label="Filter notifications">
          {filters.map((filter) => (
            <button
              key={filter}
              className={`notification-filter ${activeFilter === filter ? 'is-active' : ''}`}
              type="button"
              aria-pressed={activeFilter === filter}
              onClick={() => setActiveFilter(filter)}
            >
              {filter}
              <span>{counts[filter]}</span>
            </button>
          ))}
        </div>

        {visibleNotifications.length === 0 ? (
          <div className="notification-empty-state" role="status">
            <div className="notification-empty-icon">
              <Bell size={20} aria-hidden="true" />
            </div>
            <h3>{emptyStates[activeFilter].title}</h3>
            <p>{emptyStates[activeFilter].message}</p>
          </div>
        ) : (
          <ul className="notification-list">
            {visibleNotifications.map((notification) => {
              const Icon = categoryIcons[notification.category] || Bell;
              const destination = destinations[notification.destination];
              const isExpanded = expandedId === notification.id;

              return (
                <li
                  className={`notification-item ${notification.read ? 'is-read' : 'is-unread'}`}
                  key={notification.id}
                >
                  <div
                    className={`notification-icon notification-icon-${notification.category.toLowerCase()}`}
                    aria-hidden="true"
                  >
                    <Icon size={17} />
                  </div>
                  <div className="notification-content">
                    <div className="notification-meta-row">
                      <span className="notification-category">{notification.category}</span>
                      {notification.read ? (
                        <span className="notification-read-label">Read</span>
                      ) : (
                        <span className="notification-unread-label">
                          <span aria-hidden="true" />
                          Unread
                        </span>
                      )}
                    </div>
                    <button
                      className="notification-open-button"
                      type="button"
                      aria-expanded={destination ? undefined : isExpanded}
                      aria-controls={
                        destination ? undefined : `notification-details-${notification.id}`
                      }
                      onClick={() => handleOpen(notification)}
                    >
                      <span>{notification.title}</span>
                      {destination && <ArrowRight size={14} aria-hidden="true" />}
                    </button>
                    <p>{notification.message}</p>
                    <time className="notification-date" dateTime={notification.createdAt}>
                      <Clock3 size={13} aria-hidden="true" />
                      {formatDateTime(notification.createdAt)}
                    </time>
                    {isExpanded && !destination && (
                      <div
                        className="notification-details"
                        id={`notification-details-${notification.id}`}
                      >
                        <strong>Notification details</strong>
                        <p>{notification.message}</p>
                        <span>
                          No linked destination is available in this preview, so the details are
                          shown here.
                        </span>
                      </div>
                    )}
                  </div>
                  <div className="notification-item-actions">
                    {!notification.read && (
                      <button
                        className="notification-mark-read"
                        type="button"
                        aria-label={`Mark “${notification.title}” as read`}
                        onClick={() => markAsRead(notification.id)}
                      >
                        <Check size={14} aria-hidden="true" />
                        <span>Mark as read</span>
                      </button>
                    )}
                    <button
                      className="notification-mark-read notification-clear"
                      type="button"
                      aria-label={`Clear “${notification.title}”`}
                      onClick={() => clearNotification(notification.id)}
                    >
                      <X size={14} aria-hidden="true" />
                      <span>Clear</span>
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </main>
  );
}
