import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';

import { UserView } from '../../../../sections/user/view';
import { apiFetch } from '../../../../services/apiClient';
import { SubscriptionTabs } from '../../components/SubscriptionTabs';

const planHeadLabel = [
  { id: 'name', label: 'Plan Name' },
  { id: 'code', label: 'Plan Code' },
  { id: 'price', label: 'Monthly Price' },
  { id: 'currencyCode', label: 'Currency', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function SubscriptionPlan() {
  const navigate = useNavigate();
  const [plans, setPlans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/plans?size=100')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!active) return;
        if (response.ok) {
          setPlans(body.data?.content || []);
        } else {
          setError(body.message || 'Unable to load plans.');
        }
        setLoading(false);
      })
      .catch(() => {
        if (active) {
          setError('Unable to load plans.');
          setLoading(false);
        }
      });
    return () => { active = false; };
  }, []);

  if (loading) {
    return (
      <UserView
        title="Subscription Plans"
        createLabel="Create Subscription Plan"
        searchPlaceholder="Search subscription plan..."
        headLabel={planHeadLabel}
        data={[]}
        showAvatar={false}
        onCreate={() => navigate('/super-admin/plans/create')}
        topContent={<SubscriptionTabs value="/super-admin/plans" />}
      />
    );
  }

  if (error) {
    return (
      <UserView
        title="Subscription Plans"
        createLabel="Create Subscription Plan"
        searchPlaceholder="Search subscription plan..."
        headLabel={planHeadLabel}
        data={[]}
        showAvatar={false}
        onCreate={() => navigate('/super-admin/plans/create')}
        topContent={<SubscriptionTabs value="/super-admin/plans" />}
      />
    );
  }

  const rows = plans.map((plan) => ({
    id: plan.id,
    name: plan.name || '—',
    code: plan.code || '—',
    price: plan.price != null ? `₹${Number(plan.price).toFixed(2)}` : '—',
    currencyCode: plan.currencyCode || 'INR',
    isVerified: true,
    status: plan.status || 'DRAFT',
  }));

  return (
    <UserView
      title="Subscription Plans"
      createLabel="Create Subscription Plan"
      searchPlaceholder="Search subscription plan..."
      headLabel={planHeadLabel}
      data={rows}
      showAvatar={false}
      onCreate={() => navigate('/super-admin/plans/create')}
      topContent={<SubscriptionTabs value="/super-admin/plans" />}
    />
  );
}

export { SubscriptionPlan };
