import { SvgColor } from '../../components/svg-color';

const icon = (name) => <SvgColor src={`/assets/icons/navbar/${name}.svg`} />;

const hospitalOwnerNavData = [
  { title: 'Dashboard', path: '/hospital-owner', icon: icon('ic-analytics') },
  { title: 'My Organization', path: '/hospital-owner/organization', icon: icon('ic-user') },
  { title: 'All Branches', path: '/hospital-owner/branches', icon: icon('ic-cart') },
  { title: 'Create New Branch', path: '/hospital-owner/create-branch', icon: icon('ic-cart') },
  { title: 'Subscriptions', path: '/hospital-owner/subscriptions', icon: icon('ic-blog') },
  { title: 'Hospital Admins', path: '/hospital-owner/admins', icon: icon('ic-user') },
  { title: 'Reports & Analytics', path: '/hospital-owner/reports', icon: icon('ic-analytics') },
  { title: 'Alerts & Notifications', path: '/hospital-owner/alerts', icon: icon('ic-lock') },
  { title: 'OPD & IPD Monitoring', path: '/hospital-owner/operations', icon: icon('ic-analytics') },
  { title: 'Doctor Monitoring', path: '/hospital-owner/doctor-monitoring', icon: icon('ic-analytics') },
  { title: 'Staff Overview', path: '/hospital-owner/staff-overview', icon: icon('ic-user') },
  { title: 'Profile & Security', path: '/hospital-owner/profile-security', icon: icon('ic-user') },
  { title: 'Logout', path: '/hospital-owner/logout', icon: icon('ic-lock') },
  {
    title: 'Pricing Management',
    icon: icon('ic-analytics'),
    children: [
      { title: 'Doctor Consultation Fees', path: '/hospital-owner/doctor-fees' },
      { title: 'Laboratory Test Pricing', path: '/hospital-owner/laboratory-pricing' },
      { title: 'Radiology Service Pricing', path: '/hospital-owner/radiology-pricing' },
      { title: 'Bed & IPD Pricing', path: '/hospital-owner/bed-ipd-pricing' },
      { title: 'IPD Package Pricing', path: '/hospital-owner/package-pricing' },
    ],
  },
];

export { hospitalOwnerNavData };
