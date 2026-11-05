import { SvgColor } from 'src/components/svg-color';

const icon = (name) => <SvgColor src={`/assets/icons/navbar/${name}.svg`} />;

const superAdminNavData = [
  { title: 'Dashboard', path: '/super-admin', icon: icon('ic-analytics') },
  { title: 'Hospitals', path: '/super-admin/hospitals', icon: icon('ic-user') },
  { title: 'Branch Setup', path: '/super-admin/branch-setup', icon: icon('ic-cart') },
  { title: 'Subscription Plans', path: '/super-admin/plans', icon: icon('ic-blog') },
  { title: 'Customer Subscriptions', path: '/super-admin/plans/customer-subscriptions', icon: icon('ic-blog') },
  {
    title: 'Branch Requests & Site Visits',
    path: '/super-admin/branch-requests',
    icon: icon('ic-analytics'),
  },
  { title: 'My Profile & Security', path: '/super-admin/profile-security', icon: icon('ic-lock') },
  {
    title: 'Notifications',
    path: '/super-admin/notifications',
    icon: icon('ic-lock'),
  },
];

export { superAdminNavData };
