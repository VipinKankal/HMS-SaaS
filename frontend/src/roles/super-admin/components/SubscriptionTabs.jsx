import { useNavigate } from 'react-router-dom';

import Tab from '@mui/material/Tab';
import Tabs from '@mui/material/Tabs';

const tabs = [
  { label: 'Standard Plans', path: '/super-admin/plans/standard' },
  { label: 'Add-on Plans', path: '/super-admin/plans/add-ons' },
  { label: 'Customer Subscriptions', path: '/super-admin/plans/customer-subscriptions' },
];

function SubscriptionTabs({ value = '/super-admin/plans/customer-subscriptions' }) {
  const navigate = useNavigate();
  return (
    <Tabs
      value={value}
      onChange={(event, path) => navigate(path)}
      variant="scrollable"
      allowScrollButtonsMobile
      sx={{ mb: 4 }}
    >
      {tabs.map((tab) => (
        <Tab key={tab.path} value={tab.path} label={tab.label} />
      ))}
    </Tabs>
  );
}

export { SubscriptionTabs };
