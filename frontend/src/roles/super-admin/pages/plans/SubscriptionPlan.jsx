import { useNavigate } from 'react-router-dom';

import { SubscriptionTabs } from 'src/roles/super-admin/components/SubscriptionTabs';

import { UserView } from 'src/sections/user/view';

const subscriptionPlans = [
  {
    id: 'basic',
    name: 'Basic',
    company: 'BASIC',
    role: '₹999 / month',
    isVerified: true,
    status: 'active',
  },
  {
    id: 'standard',
    name: 'Standard',
    company: 'STANDARD',
    role: '₹2,499 / month',
    isVerified: true,
    status: 'active',
  },
  {
    id: 'enterprise',
    name: 'Enterprise',
    company: 'ENTERPRISE',
    role: '₹5,999 / month',
    isVerified: false,
    status: 'draft',
  },
];

const planHeadLabel = [
  { id: 'name', label: 'Plan Name' },
  { id: 'company', label: 'Plan Code' },
  { id: 'role', label: 'Monthly Price' },
  { id: 'isVerified', label: 'Published', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function SubscriptionPlan() {
  const navigate = useNavigate();

  return (
    <UserView
      title="Subscription Plans"
      createLabel="Create Subscription Plan"
      searchPlaceholder="Search subscription plan..."
      headLabel={planHeadLabel}
      data={subscriptionPlans}
      showAvatar={false}
      onCreate={() => navigate('/super-admin/plans/create')}
      topContent={<SubscriptionTabs value="/super-admin/plans" />}
    />
  );
}

export { SubscriptionPlan };
