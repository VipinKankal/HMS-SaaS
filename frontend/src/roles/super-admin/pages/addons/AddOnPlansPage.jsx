import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';

import { UserView } from '../../../../sections/user/view';
import { apiFetch } from '../../../../services/apiClient';
import { SubscriptionTabs } from '../../components/SubscriptionTabs';

const headLabel = [
  { id: 'name', label: 'Add-on Name' },
  { id: 'code', label: 'Code' },
  { id: 'price', label: 'Price' },
  { id: 'isVerified', label: 'Published', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function AddOnPlansPage() {
  const navigate = useNavigate();
  const [addOns, setAddOns] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/add-ons?size=100')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!active) return;
        if (response.ok) {
          setAddOns(body.data?.content || []);
        } else {
          setError(body.message || 'Unable to load add-ons.');
        }
        setLoading(false);
      })
      .catch(() => {
        if (active) {
          setError('Unable to load add-ons.');
          setLoading(false);
        }
      });
    return () => { active = false; };
  }, []);

  if (loading) {
    return (
      <UserView
        title="Add-on Plans"
        createLabel="Create Add-on Plan"
        searchPlaceholder="Search add-on plan..."
        headLabel={headLabel}
        data={[]}
        showAvatar={false}
        onCreate={() => navigate('/super-admin/plans/add-ons/create')}
        topContent={<SubscriptionTabs value="/super-admin/plans/add-ons" />}
      />
    );
  }

  if (error) {
    return (
      <UserView
        title="Add-on Plans"
        createLabel="Create Add-on Plan"
        searchPlaceholder="Search add-on plan..."
        headLabel={headLabel}
        data={[]}
        showAvatar={false}
        onCreate={() => navigate('/super-admin/plans/add-ons/create')}
        topContent={<SubscriptionTabs value="/super-admin/plans/add-ons" />}
      />
    );
  }

  const rows = addOns.map((addOn) => ({
    id: addOn.id,
    name: addOn.name || '—',
    code: addOn.code || '—',
    price: addOn.price != null ? `₹${Number(addOn.price).toFixed(2)}` : '—',
    isVerified: true,
    status: addOn.status || 'DRAFT',
  }));

  return (
    <UserView
      title="Add-on Plans"
      createLabel="Create Add-on Plan"
      searchPlaceholder="Search add-on plan..."
      headLabel={headLabel}
      data={rows}
      showAvatar={false}
      onCreate={() => navigate('/super-admin/plans/add-ons/create')}
      topContent={<SubscriptionTabs value="/super-admin/plans/add-ons" />}
    />
  );
}

export { AddOnPlansPage };
