import { useQuery } from '@tanstack/react-query';
import { Button } from '../components/Button';

export default function NotificationCenter() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['notifications'],
    queryFn: async () => {
      const response = await fetch('/api/v1/notifications');
      return response.json();
    },
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading notifications...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading notifications</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const notifications = data?.items || data?.data || [];

  return (
    <div className="p-6 max-w-2xl">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Notifications</h1>
      </div>

      <div className="flex gap-2 mb-6">
        <Button variant="outline" size="sm">All</Button>
        <Button variant="outline" size="sm">Unread</Button>
      </div>

      <div className="bg-white rounded-lg shadow-sm border border-slate-200 overflow-hidden">
        <div className="divide-y divide-slate-200">
          {notifications.length > 0 ? (
            notifications.map((n) => (
              <div key={n.id} className="p-4 hover:bg-slate-50 transition-colors">
                <div className="flex items-start justify-between">
                  <div className="flex-1">
                    <div className="flex items-center gap-2 mb-1">
                      <span className={`text-xs font-medium ${
                        n.read ? 'text-slate-500' : 'text-brand-600'
                      }`}>
                        {n.read ? 'Read' : 'Unread'}
                      </span>
                      <span className="text-xs text-slate-400">{n.createdAt || '—'}</span>
                    </div>
                    <h3 className="text-sm font-medium text-slate-900 mb-1">{n.title}</h3>
                    <p className="text-sm text-slate-500">{n.message}</p>
                    {n.action && (
                      <Button variant="link" size="sm" onClick={() => {}}>
                        {n.action.label}
                      </Button>
                    )}
                  </div>
                </div>
              </div>
            ))
          ) : (
            <div className="p-8 text-center text-slate-500">
              No notifications found.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}