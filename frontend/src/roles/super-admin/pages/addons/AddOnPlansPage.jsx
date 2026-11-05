import { useNavigate } from 'react-router-dom';

import { SubscriptionTabs } from 'src/roles/super-admin/components/SubscriptionTabs';

import { UserView } from 'src/sections/user/view';

const addOnPlans = [
  {
    id: 'extra-visits',
    name: 'Extra Visits',
    company: 'EXTRA_VISITS',
    role: '₹499 / month',
    isVerified: true,
    status: 'active',
  },
  {
    id: 'extra-users',
    name: 'Extra Users',
    company: 'EXTRA_USERS',
    role: '₹799 / month',
    isVerified: true,
    status: 'active',
  },
  {
    id: 'storage',
    name: 'Secure Storage',
    company: 'STORAGE_PLUS',
    role: '₹299 / month',
    isVerified: false,
    status: 'draft',
  },
];
const headLabel = [
  { id: 'name', label: 'Add-on Name' },
  { id: 'company', label: 'Code' },
  { id: 'role', label: 'Price' },
  { id: 'isVerified', label: 'Published', align: 'center' },
  { id: 'status', label: 'Status' },
  { id: '' },
];
function AddOnPlansPage() {
  const navigate = useNavigate();
  return (
    <UserView
      title="Add-on Plans"
      createLabel="Create Add-on Plan"
      searchPlaceholder="Search add-on plan..."
      headLabel={headLabel}
      data={addOnPlans}
      showAvatar={false}
      onCreate={() => navigate('/super-admin/plans/add-ons/create')}
      topContent={<SubscriptionTabs value="/super-admin/plans/add-ons" />}
    />
  );
}
export { AddOnPlansPage };
