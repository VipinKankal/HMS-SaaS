import { Label } from '../components/label';
import { SvgColor } from '../components/svg-color';

const icon = (name) => <SvgColor src={`/assets/icons/navbar/${name}.svg`} />;
const navData = [
  {
    title: 'Dashboard',
    path: '/',
    icon: icon('ic-analytics'),
  },
  {
    title: 'User',
    path: '/user',
    icon: icon('ic-user'),
  },
  {
    title: 'Product',
    path: '/products',
    icon: icon('ic-cart'),
    info: (
      <Label color="error" variant="inverted">
        +3
      </Label>
    ),
  },
  {
    title: 'Blog',
    path: '/blog',
    icon: icon('ic-blog'),
  },
  {
    title: 'Not found',
    path: '/404',
    icon: icon('ic-disabled'),
  },
  {
    title: 'PDF Template',
    path: '/pdf-template',
    icon: icon('ic-pdf'),
  },
  {
    title: 'Lab Report',
    path: '/lab-report-pdf',
    icon: icon('ic-pdf'),
  },
    {
    title: 'Patient profile',
    path: '/patient-profile',
    icon: icon('ic-user'),
  },
  {
    title: 'IPD Admission',
    path: '/ipd-admission',
    icon: icon('ic-user'),
  },
  {
    title: 'IPD Discharge',
    path: '/ipd-discharge',
    icon: icon('ic-user'),
  },
  {
    title: 'IPD Transfer',
    path: '/ipd-transfer',
    icon: icon('ic-user'),
  }
];
export { navData };
