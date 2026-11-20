import { useState, useEffect } from 'react';

import { UserView } from '../../../../sections/user/view';
import { apiFetch } from '../../../../services/apiClient';
import { SubscriptionTabs } from '../../components/SubscriptionTabs';

const customerHeadLabel = [
  { id: 'name', label: 'Hospital' },
  { id: 'company', label: 'Branch' },
  { id: 'plan', label: 'Current Plan' },
  { id: 'isVerified', label: 'Ready', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

const expiredHeadLabel = [
  { id: 'name', label: 'Hospital' },
  { id: 'company', label: 'Branch' },
  { id: 'plan', label: 'Previous Plan' },
  { id: 'isVerified', label: 'Eligible', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function SubscriptionPreviewPage({ tab, title }) {
  const expired = tab.endsWith('/expired');
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/subscriptions?size=100')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!active) return;
        if (response.ok) {
          const data = body.data?.content || [];
          const mapped = data.map((item) => ({
            id: item.id,
            name: item.organizationId,
            company: item.branchId || 'Main Branch',
            role: item.planId || 'Professional',
            isVerified: true,
            status: item.status || 'ACTIVE',
          }));
          setRows(expired ? mapped.filter((item) => item.status === 'EXPIRED') : mapped.filter((item) => item.status !== 'EXPIRED'));
        } else {
          setError(body.message || 'Unable to load subscriptions.');
        }
        setLoading(false);
      })
      .catch(() => {
        if (active) {
          setError('Unable to load subscriptions.');
          setLoading(false);
        }
      });
    return () => { active = false; };
  }, [expired]);

  if (loading) {
    return (
      <UserView
        title={title}
        showCreate={false}
        showAvatar={false}
        topContent={<SubscriptionTabs value={tab} />}
        data={[]}
        headLabel={expired ? expiredHeadLabel : customerHeadLabel}
        searchPlaceholder={expired ? 'Search expired subscription...' : 'Search customer subscription...'}
      />
    );
  }

  if (error) {
    return (
      <UserView
        title={title}
        showCreate={false}
        showAvatar={false}
        topContent={<SubscriptionTabs value={tab} />}
        data={[]}
        headLabel={expired ? expiredHeadLabel : customerHeadLabel}
        searchPlaceholder={expired ? 'Search expired subscription...' : 'Search customer subscription...'}
      />
    );
  }

  return (
    <UserView
      title={title}
      showCreate={false}
      showAvatar={false}
      topContent={<SubscriptionTabs value={tab} />}
      data={rows}
      headLabel={expired ? expiredHeadLabel : customerHeadLabel}
      searchPlaceholder={expired ? 'Search expired subscription...' : 'Search customer subscription...'}
    />
  );
}

export { SubscriptionPreviewPage };
