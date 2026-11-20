import { SvgColor } from '../../components/svg-color';

const icon = (name) => <SvgColor src={`/assets/icons/navbar/${name}.svg`} />;

const superAdminNavData = [
  { title: 'Dashboard', path: '/super-admin', icon: icon('ic-analytics') },
  { title: 'Hospitals', path: '/super-admin/hospitals', icon: icon('ic-user') },
  { title: 'Branch Setup', path: '/super-admin/branch-setup', icon: icon('ic-cart') },
  {
    title: 'Create Plans',
    icon: icon('ic-blog'),
    children: [
      { title: 'Standard Plans', path: '/super-admin/plans/standard' },
      { title: 'Add-on Plans', path: '/super-admin/plans/add-ons' },
      { title: 'Customer Subscriptions', path: '/super-admin/plans/customer-subscriptions' },
    ],
  },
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
