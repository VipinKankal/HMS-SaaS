import Tab from '@mui/material/Tab';
import Tabs from '@mui/material/Tabs';
import { useNavigate } from 'react-router-dom';

const tabs = [
  { label: 'Standard Plans', path: '/super-admin/plans/standard' },
  { label: 'Add-on Plans', path: '/super-admin/plans/add-ons' },
];

function SubscriptionTabs({ value = '/super-admin/plans/standard' }) {
  const navigate = useNavigate();
  return (
    <Tabs
      value={tabs.some((tab) => tab.path === value) ? value : false}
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
