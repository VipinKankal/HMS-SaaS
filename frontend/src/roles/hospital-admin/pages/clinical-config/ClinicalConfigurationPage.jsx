import '../../styles/ward-room-bed-management.css';
import '../../styles/clinical-config-management.css';

import { Navigate, useParams } from 'react-router-dom';

import { ClinicalConfigManagement } from './clinical-config-management';

const clinicalModules = ['laboratory', 'radiology', 'ipd-packages'];

export default function ClinicalConfigurationPage() {
  const { module } = useParams();
  if (!clinicalModules.includes(module)) {
    return <Navigate replace to="/hospital-admin/clinical-configuration/laboratory" />;
  }
  return <ClinicalConfigManagement module={module} />;
}
