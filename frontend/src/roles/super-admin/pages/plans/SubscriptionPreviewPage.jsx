import { SubscriptionTabs } from 'src/roles/super-admin/components/SubscriptionTabs';

import { UserView } from 'src/sections/user/view';

const customerSubscriptions = [
  {
    id: 'SUB-1001',
    name: 'City Care Hospital',
    company: 'Main Branch',
    role: 'Professional',
    isVerified: true,
    status: 'active',
  },
  {
    id: 'SUB-1002',
    name: 'Apollo Medical Centre',
    company: 'East Branch',
    role: 'Enterprise',
    isVerified: false,
    status: 'pending',
  },
];
const expiredSubscriptions = [
  {
    id: 'SUB-0981',
    name: 'Wellness Heart Centre',
    company: 'Main Branch',
    role: 'Professional',
    isVerified: true,
    status: 'expired',
  },
  {
    id: 'SUB-0982',
    name: 'Sunrise Children Hospital',
    company: 'City Branch',
    role: 'Basic',
    isVerified: false,
    status: 'expired',
  },
];

const customerHeadLabel = [
  { id: 'name', label: 'Hospital' },
  { id: 'company', label: 'Branch' },
  { id: 'role', label: 'Current Plan' },
  { id: 'isVerified', label: 'Ready', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

const expiredHeadLabel = [
  { id: 'name', label: 'Hospital' },
  { id: 'company', label: 'Branch' },
  { id: 'role', label: 'Previous Plan' },
  { id: 'isVerified', label: 'Eligible', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function SubscriptionPreviewPage({ tab, title }) {
  const expired = tab.endsWith('/expired');

  return (
    <UserView
      title={title}
      showCreate={false}
      showAvatar={false}
      topContent={<SubscriptionTabs value={tab} />}
      data={expired ? expiredSubscriptions : customerSubscriptions}
      headLabel={expired ? expiredHeadLabel : customerHeadLabel}
      searchPlaceholder={
        expired ? 'Search expired subscription...' : 'Search customer subscription...'
      }
    />
  );
}

export { SubscriptionPreviewPage };
