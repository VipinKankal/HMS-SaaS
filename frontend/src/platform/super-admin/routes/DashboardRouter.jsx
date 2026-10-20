import { Navigate } from 'react-router-dom';
import Overview from '../pages/super-admin/Overview';
import Hospitals from '../pages/super-admin/Hospitals';
import CreateHospital from '../pages/super-admin/CreateHospital';
import Subscriptions from '../pages/super-admin/Subscriptions';
import Alerts from '../pages/super-admin/Alerts';
import LiveDataPage from '../pages/super-admin/LiveDataPage';
import HospitalDetails from '../pages/super-admin/HospitalDetails';
import BranchManagementPage from '../pages/super-admin/BranchManagementPage';

export default function DashboardRouter({ current, go }) {
  switch (current) {
    case 'overview': return <Overview go={go}/>;
    case 'hospitals': return <Hospitals go={go}/>;
    case 'create-hospital': return <CreateHospital go={go}/>;
    case 'hospital-details': return <HospitalDetails go={go}/>;
    case 'subscriptions': return <Subscriptions go={go}/>;
    case 'branch-requests': return <BranchManagementPage/>;
    case 'storage': return <LiveDataPage kind="storage"/>;
    case 'alerts': return <Alerts go={go}/>;
    case 'backups': return <LiveDataPage kind="backups"/>;
    case 'users': return <LiveDataPage kind="users"/>;
    case 'analytics': return <LiveDataPage kind="analytics"/>;
    case 'security': return <LiveDataPage kind="security"/>;
    case 'settings': return <LiveDataPage kind="settings"/>;
    case 'profile': return <LiveDataPage kind="profile"/>;
    default: return <Navigate to="/super-admin/overview" replace/>;
  }
}

