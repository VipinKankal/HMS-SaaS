import { useLocation } from 'react-router-dom';
import { AlertCircle } from 'lucide-react';
import DashboardPage from './dashboard/DashboardPage';
import PatientsPage from './patients/PatientsPage';
import PatientProfilePage from './patients/PatientProfilePage';
import RegistrationPage from './patients/RegistrationPage';
import RegistrationConfirmationPage from './patients/RegistrationConfirmationPage';
import IdentityDocumentsPage from './patients/IdentityDocumentsPage';
import AppointmentsPage from './appointments/AppointmentsPage';
import SchedulePage from './appointments/SchedulePage';
import QueuePage from './queue/QueuePage';
import IpdPage from './ipd/IpdPage';
import BedBoardPage from './ipd/BedBoardPage';
import BedTransferPage from './ipd/BedTransferPage';
import AdmissionRequestPage from './ipd/AdmissionRequestPage';
import BillingPage from './billing/BillingPage';
import RadiologyBillingPanel from './billing/RadiologyBillingPanel';
import WorklistPage from './worklist/WorklistPage';
import TasksPage from './tasks/TasksPage';
import ProfilePage from './profile/ProfilePage';
import { screens } from './screens';
import { Panel } from './components/ReceptionistUi';

function BillingWorkspace() { return <><RadiologyBillingPanel /><BillingPage /></>; }
const implemented = {
  'overview': DashboardPage,
  'daily-worklist': WorklistPage,
  'directory': PatientsPage,
  'patient-profile': PatientProfilePage,
  'visits-tokens': QueuePage,
  'patient-documents': PatientProfilePage,
  'patient-ipd-history': IpdPage,
  'new-patient': RegistrationPage,
  'identity-documents': IdentityDocumentsPage,
  'registration-success': RegistrationConfirmationPage,
  'appointment-list': AppointmentsPage,
  'book-appointment': AppointmentsPage,
  'doctor-schedule': SchedulePage,
  'reschedule-cancel': AppointmentsPage,
  'live-queue': QueuePage,
  'token-details': QueuePage,
  'queue-control': QueuePage,
  'queue-history': QueuePage,
  'ipd-overview': IpdPage,
  'bed-board': BedBoardPage,
  'transfer-bed-change': BedTransferPage,
  'new-admission': AdmissionRequestPage,
  'advice-verification': IpdPage,
  'discharge-queue': IpdPage,
  'discharge-details': IpdPage,
  'discharge-history': IpdPage,
  'emergency-admission': IpdPage,
  'billing-overview': BillingWorkspace,
  'payment-collection': BillingPage,
  'receipts': BillingPage,
  'ipd-deposits': BillingPage,
  'task-board': TasksPage,
  'task-details': TasksPage,
  'shift-handover': TasksPage,
  'handover-history': TasksPage,
  'my-profile': ProfilePage,
  'shift-schedule': ProfilePage,
  'account-security': ProfilePage,
};

const notReady = new Set([
  'bed-assignment', 'new-invoice', 'refund-tracking',
  'daily-reports', 'opd-ipd-reports', 'collection-reports', 'preferences',
]);

function UnsupportedWorkflow({ title }) {
  return <Panel className="rp-unsupported"><div className="rp-unsupported-icon"><AlertCircle size={22}/></div><h2>{title}</h2><p>This screen is not connected yet: the existing backend contract or receptionist permission does not safely support this workflow. No demo records or simulated success are shown.</p></Panel>;
}

export default function ReceptionistScreenRouter() {
  const { pathname } = useLocation();
  const screen = screens.find((entry) => entry.path === pathname);
  if (!screen) return <UnsupportedWorkflow title="Receptionist screen unavailable"/>;
  const Page = implemented[screen.slug];
  if (Page && !notReady.has(screen.slug)) return <Page/>;
  return <UnsupportedWorkflow title={screen.title}/>;
}

