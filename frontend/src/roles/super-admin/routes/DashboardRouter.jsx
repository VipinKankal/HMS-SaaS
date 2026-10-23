import { Navigate } from 'react-router-dom';
import Overview from '../dashboard/Overview';
import Hospitals from '../hospitals/Hospitals';
import CreateHospital from '../hospitals/CreateHospital';
import Subscriptions from '../subscriptions/Subscriptions';
import NotificationInboxPage from '../../../shared/notifications/NotificationInboxPage';
import LiveDataPage from '../live-data/LiveDataPage';
import HospitalDetails from '../hospitals/HospitalDetails';
import BranchManagementPage from '../branches/BranchManagementPage';

export default function DashboardRouter({ current, go }) {
  switch (current) {
    case 'overview': return <Overview go={go}/>;
    case 'hospitals': return <Hospitals go={go}/>;
    case 'create-hospital': return <CreateHospital go={go}/>;
    case 'hospital-details': return <HospitalDetails go={go}/>;
    case 'subscriptions': return <Subscriptions go={go}/>;
    case 'branch-requests': return <BranchManagementPage/>;
    case 'storage': return <LiveDataPage kind="storage"/>;
    case 'alerts': return <NotificationInboxPage/>;
    case 'backups': return <LiveDataPage kind="backups"/>;
    case 'users': return <LiveDataPage kind="users"/>;
    case 'analytics': return <LiveDataPage kind="analytics"/>;
    case 'security': return <LiveDataPage kind="security"/>;
    case 'settings': return <LiveDataPage kind="settings"/>;
    case 'profile': return <LiveDataPage kind="profile"/>;
    default: return <Navigate to="/super-admin/overview" replace/>;
  }
}

