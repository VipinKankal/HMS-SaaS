import { HOSPITAL_OWNER_ROUTE_PATHS } from './paths';
import OwnerWorkspacePage from '../pages/services-pricing/ServicesPricingLayout';
import OwnerRefundHistoryPage from '../pages/refund-history/OwnerRefundHistoryPage';

const ownerWorkspaceElement = <OwnerWorkspacePage />;

export const hospitalOwnerRoutes = [
  { index: true, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.doctorManagement, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.staffManagement, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.refundHistory, element: <OwnerRefundHistoryPage /> },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.doctorFees, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.laboratoryPricing, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.radiologyPricing, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.ipdPricing, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.wardRoomBedPricing, element: ownerWorkspaceElement },
  { path: HOSPITAL_OWNER_ROUTE_PATHS.hospitalSettings, element: ownerWorkspaceElement },
  { path: '*', element: null },
];
