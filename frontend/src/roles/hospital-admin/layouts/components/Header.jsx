import { Bell, Menu, LogOut } from 'lucide-react';

import { HospitalLogoutControl } from '../../../../components/HospitalLogoutDialog';

export default function HospitalAdminTopbar({ setSidebarOpen, unreadNotificationCount, notificationsOpen, setNotificationsOpen }) {
  return (
    <header className="topbar">
      <button className="mobile-menu icon-button" onClick={() => setSidebarOpen(true)} aria-label="Open navigation">
        <Menu size={19} />
      </button>
      <div className="topbar-context">
        <span  />
      </div>
      <div className="topbar-actions">
        <span className=""><span /> </span>
         <button
          className="icon-button notification-bell"
          type="button"
          onClick={() => setNotificationsOpen((isOpen) => !isOpen)}
          aria-label={unreadNotificationCount ? `Notifications, ${unreadNotificationCount} unread` : 'Notifications'}
          aria-haspopup="dialog"
          aria-expanded={notificationsOpen}
          aria-controls="hospital-admin-notifications-dialog"
        >
          <Bell size={17} />
          {unreadNotificationCount > 0 && (
            <span className="notification-badge" aria-hidden="true">
              {unreadNotificationCount > 9 ? '9+' : unreadNotificationCount}
            </span>
          )}
        </button>
        <HospitalLogoutControl
          role="HOSPITAL_ADMIN"
          startIcon={<LogOut size={15} aria-hidden="true" />}
        />
       </div>
    </header>
  );
}
