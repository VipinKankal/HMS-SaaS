import { Navigate, useParams } from 'react-router-dom';

function SiteInspectionPage() {
  const { visitId } = useParams();
  return <Navigate to={`/super-admin/branch-requests/${visitId}`} replace />;
}

export { SiteInspectionPage };