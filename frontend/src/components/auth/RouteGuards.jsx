import { Navigate } from 'react-router-dom';
import { useSession } from '../../hooks/useSession';

export function AuthenticatedRoute({ children }) {
  const { accessToken } = useSession();

  if (!accessToken) {
    return <Navigate to="/login" replace />;
  }

  return children;
}

export function PermissionRoute({ permission, children }) {
  const { permissions, accessToken } = useSession();

  if (!accessToken) {
    return <Navigate to="/login" replace />;
  }

  if (!permissions || !permissions.includes(permission)) {
    return <Navigate to="/access-denied" replace />;
  }

  return children;
}

export function FeatureRoute({ feature, children }) {
  const { features, accessToken } = useSession();

  if (!accessToken) {
    return <Navigate to="/login" replace />;
  }

  if (!features || !features.includes(feature)) {
    return <Navigate to="/feature-disabled" replace />;
  }

  return children;
}

export function BranchAccessRoute({ children }) {
  const { selectedBranch, accessToken } = useSession();

  if (!accessToken) {
    return <Navigate to="/login" replace />;
  }

  if (!selectedBranch) {
    return <Navigate to="/branch-selection" replace />;
  }

  return children;
}

export function PatientPortalRoute({ children }) {
  const { accessToken } = useSession();

  if (!accessToken) {
    return <Navigate to="/login" replace />;
  }

  return children;
}