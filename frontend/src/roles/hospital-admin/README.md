# Hospital Admin V2.0 demo frontend

Open `/hospital-admin` or `/hospital-admin/dashboard` on the existing Vite server.

## Scope

Frontend-only demo. Twelve sidebar modules use the existing Minimals layout. No Hospital Admin demo operation uses Axios, fetch, JWT, a real email service, or a database. API-shaped paths in the local adapter are dispatch identifiers, not HTTP requests. Existing router version and dependencies are retained.

## Implementation

- Dashboard with eight record-derived KPIs and six sections.
- One three-step Add Staff wizard for Doctor, Receptionist, Laboratory Staff and Radiology Staff. Older role names are retained only in historical/backend compatibility documentation, never as selectable Hospital Admin options.
- Staff profile/edit, login-access simulation, role change, shift assignment/edit, document upload/preview/download/replacement/review, orientation checklist and password simulation.
- Laboratory, Radiology, Ward/Room/Bed hierarchy and IPD Package definition forms. Package edits append local versions. No Owner pricing controls are present.
- One three-dot MoreVertIcon menu per table row; status-aware actions, search, sorting and pagination.
- Local audit records, notification drawer, read/clear persistence, related-record links and a reset confirmation.
- Profile changes update the demo header. Password simulation never saves either password.
- Every actual page has a matching JSX file and separately imported CSS file: 57 page pairs.

## Local state

[Seed fixtures](./demo-data/seedDemo.js), [derived relationships](./demo-data/linkedDemo.js), [storage](./mock-services/mockStorage.js), and [local actions](./mock-services/mockAdminApi.js) share the key `hms-hospital-admin-demo:v1`. Valid saved state is preserved. Malformed state reports an error and is preserved until an explicit reset. Reset affects this key only. PDF/PNG/JPEG uploads are local, up to 5 MB; browser storage quota errors are surfaced without reporting success.

Staff creation adds a pending account and linked invitation. Invites never send mail. Invitation resend has a local cooldown. Enabling access requires an already accepted, suspended/disabled demo account. Onboarding progress derives from linked records and does not activate accounts. Shifts reject overlaps. Catalog editing does not alter occupied beds. No real authorization is claimed by the demo permission model.

## Verification

- 17 frontend tests pass: `node --test --test-isolation=none src/roles/hospital-admin/mock-services/mockAdminApi.test.js`.
- Targeted ESLint passes for the Hospital Admin role and router/layout integration.
- Vite production build passes; pre-existing large-chunk and Zod annotation warnings remain.
- Browser: all 12 modules render; 44 list/form/details routes render without runtime errors or error alerts.
- Network observation across those routes: zero `/api/v1` requests.
- Five role forms switch correctly; invalid Add Staff fields show validation.
- Browser staff add + linked invitation + edit, lab add + deactivate, local document preview, notification details/read persistence, and reset dialog/cancel verified.
- Staff Directory checked at 1440, 768 and 390 px: no horizontal page overflow. Wide tables scroll within their container.
- Reset's destructive operation is tested in isolated memory; the browser confirmation was cancelled to preserve saved demo work.

## Backend protection

The two positively identified earlier task-owned backend additions were undone: account/profile-status columns added to DoctorConsultationPricing's catalog query, and the unpricedAssignedDoctorIsDiscoverableWithoutActivatingAccount test added to DoctorConsultationPricingIntegrationTest. The added markers are absent. No blanket Git restore/reset was used. This workspace has no Git repository or pre-task hash baseline, so an independent whole-backend before/after comparison is unavailable. No backend commands, tests, application startup or database operations were run after the frontend-only instruction.

## Frontend integration points

[Routes](../../routes/sections.jsx) registers the Hospital Admin route tree. [Dashboard layout](../../layouts/dashboard/layout.jsx) accepts an optional accountControl slot with the original fallback for other roles. All new portal components, data, schemas, mock actions and pages are under this role folder. No real-authentication dependency is required by this demo.

## File inventory

- [HospitalAdminLayout.jsx](./HospitalAdminLayout.jsx)
- [components/AddStaffWizard.jsx](./components/AddStaffWizard.jsx)
- [components/AdminContext.jsx](./components/AdminContext.jsx)
- [components/AdminDashboard.jsx](./components/AdminDashboard.jsx)
- [components/AdminList.jsx](./components/AdminList.jsx)
- [components/AdminPage.jsx](./components/AdminPage.jsx)
- [components/AdminRecord.jsx](./components/AdminRecord.jsx)
- [components/CatalogDetails.jsx](./components/CatalogDetails.jsx)
- [components/CatalogForm.jsx](./components/CatalogForm.jsx)
- [components/CatalogList.jsx](./components/CatalogList.jsx)
- [components/DemoDocumentDrawer.jsx](./components/DemoDocumentDrawer.jsx)
- [components/HmsRowActionsMenu.jsx](./components/HmsRowActionsMenu.jsx)
- [components/IncludedServices.jsx](./components/IncludedServices.jsx)
- [components/ManagementForm.jsx](./components/ManagementForm.jsx)
- [components/StaffFields.jsx](./components/StaffFields.jsx)
- [constants/modules.js](./constants/modules.js)
- [demo-data/demoSummary.js](./demo-data/demoSummary.js)
- [demo-data/linkedDemo.js](./demo-data/linkedDemo.js)
- [demo-data/seedDemo.js](./demo-data/seedDemo.js)
- [hooks/useAdminQuery.js](./hooks/useAdminQuery.js)
- [mock-services/mockAdminApi.js](./mock-services/mockAdminApi.js)
- [mock-services/mockAdminApi.test.js](./mock-services/mockAdminApi.test.js)
- [mock-services/mockStorage.js](./mock-services/mockStorage.js)
- [pages/access-control/AccessControlPage.css](./pages/access-control/AccessControlPage.css)
- [pages/access-control/AccessControlPage.jsx](./pages/access-control/AccessControlPage.jsx)
- [pages/access-control/AccessDetailsPage.css](./pages/access-control/AccessDetailsPage.css)
- [pages/access-control/AccessDetailsPage.jsx](./pages/access-control/AccessDetailsPage.jsx)
- [pages/access-control/ManageAccessPage.css](./pages/access-control/ManageAccessPage.css)
- [pages/access-control/ManageAccessPage.jsx](./pages/access-control/ManageAccessPage.jsx)
- [pages/activity-audit/ActivityAuditPage.css](./pages/activity-audit/ActivityAuditPage.css)
- [pages/activity-audit/ActivityAuditPage.jsx](./pages/activity-audit/ActivityAuditPage.jsx)
- [pages/activity-audit/AuditEventDetailsPage.css](./pages/activity-audit/AuditEventDetailsPage.css)
- [pages/activity-audit/AuditEventDetailsPage.jsx](./pages/activity-audit/AuditEventDetailsPage.jsx)
- [pages/dashboard/DashboardPage.css](./pages/dashboard/DashboardPage.css)
- [pages/dashboard/DashboardPage.jsx](./pages/dashboard/DashboardPage.jsx)
- [pages/duty-shifts/AddShiftDefinitionPage.css](./pages/duty-shifts/AddShiftDefinitionPage.css)
- [pages/duty-shifts/AddShiftDefinitionPage.jsx](./pages/duty-shifts/AddShiftDefinitionPage.jsx)
- [pages/duty-shifts/AssignShiftPage.css](./pages/duty-shifts/AssignShiftPage.css)
- [pages/duty-shifts/AssignShiftPage.jsx](./pages/duty-shifts/AssignShiftPage.jsx)
- [pages/duty-shifts/DutyShiftsPage.css](./pages/duty-shifts/DutyShiftsPage.css)
- [pages/duty-shifts/DutyShiftsPage.jsx](./pages/duty-shifts/DutyShiftsPage.jsx)
- [pages/duty-shifts/EditShiftPage.css](./pages/duty-shifts/EditShiftPage.css)
- [pages/duty-shifts/EditShiftPage.jsx](./pages/duty-shifts/EditShiftPage.jsx)
- [pages/duty-shifts/ShiftDetailsPage.css](./pages/duty-shifts/ShiftDetailsPage.css)
- [pages/duty-shifts/ShiftDetailsPage.jsx](./pages/duty-shifts/ShiftDetailsPage.jsx)
- [pages/invitations/InvitationDetailsPage.css](./pages/invitations/InvitationDetailsPage.css)
- [pages/invitations/InvitationDetailsPage.jsx](./pages/invitations/InvitationDetailsPage.jsx)
- [pages/invitations/InvitationsPage.css](./pages/invitations/InvitationsPage.css)
- [pages/invitations/InvitationsPage.jsx](./pages/invitations/InvitationsPage.jsx)
- [pages/notifications/NotificationDetailsPage.css](./pages/notifications/NotificationDetailsPage.css)
- [pages/notifications/NotificationDetailsPage.jsx](./pages/notifications/NotificationDetailsPage.jsx)
- [pages/notifications/NotificationsPage.css](./pages/notifications/NotificationsPage.css)
- [pages/notifications/NotificationsPage.jsx](./pages/notifications/NotificationsPage.jsx)
- [pages/onboarding-checklist/ChecklistDetailsPage.css](./pages/onboarding-checklist/ChecklistDetailsPage.css)
- [pages/onboarding-checklist/ChecklistDetailsPage.jsx](./pages/onboarding-checklist/ChecklistDetailsPage.jsx)
- [pages/onboarding-checklist/EditChecklistPage.css](./pages/onboarding-checklist/EditChecklistPage.css)
- [pages/onboarding-checklist/EditChecklistPage.jsx](./pages/onboarding-checklist/EditChecklistPage.jsx)
- [pages/onboarding-checklist/OnboardingChecklistPage.css](./pages/onboarding-checklist/OnboardingChecklistPage.css)
- [pages/onboarding-checklist/OnboardingChecklistPage.jsx](./pages/onboarding-checklist/OnboardingChecklistPage.jsx)
- [pages/operational-catalogs/OperationalCatalogsPage.css](./pages/operational-catalogs/OperationalCatalogsPage.css)
- [pages/operational-catalogs/OperationalCatalogsPage.jsx](./pages/operational-catalogs/OperationalCatalogsPage.jsx)
- [pages/operational-catalogs/beds/AddBedPage.css](./pages/operational-catalogs/beds/AddBedPage.css)
- [pages/operational-catalogs/beds/AddBedPage.jsx](./pages/operational-catalogs/beds/AddBedPage.jsx)
- [pages/operational-catalogs/beds/BedDetailsPage.css](./pages/operational-catalogs/beds/BedDetailsPage.css)
- [pages/operational-catalogs/beds/BedDetailsPage.jsx](./pages/operational-catalogs/beds/BedDetailsPage.jsx)
- [pages/operational-catalogs/beds/BedsPage.css](./pages/operational-catalogs/beds/BedsPage.css)
- [pages/operational-catalogs/beds/BedsPage.jsx](./pages/operational-catalogs/beds/BedsPage.jsx)
- [pages/operational-catalogs/beds/EditBedPage.css](./pages/operational-catalogs/beds/EditBedPage.css)
- [pages/operational-catalogs/beds/EditBedPage.jsx](./pages/operational-catalogs/beds/EditBedPage.jsx)
- [pages/operational-catalogs/ipd-packages/AddIPDPackagePage.css](./pages/operational-catalogs/ipd-packages/AddIPDPackagePage.css)
- [pages/operational-catalogs/ipd-packages/AddIPDPackagePage.jsx](./pages/operational-catalogs/ipd-packages/AddIPDPackagePage.jsx)
- [pages/operational-catalogs/ipd-packages/EditIPDPackagePage.css](./pages/operational-catalogs/ipd-packages/EditIPDPackagePage.css)
- [pages/operational-catalogs/ipd-packages/EditIPDPackagePage.jsx](./pages/operational-catalogs/ipd-packages/EditIPDPackagePage.jsx)
- [pages/operational-catalogs/ipd-packages/IPDPackageDetailsPage.css](./pages/operational-catalogs/ipd-packages/IPDPackageDetailsPage.css)
- [pages/operational-catalogs/ipd-packages/IPDPackageDetailsPage.jsx](./pages/operational-catalogs/ipd-packages/IPDPackageDetailsPage.jsx)
- [pages/operational-catalogs/ipd-packages/IPDPackagesPage.css](./pages/operational-catalogs/ipd-packages/IPDPackagesPage.css)
- [pages/operational-catalogs/ipd-packages/IPDPackagesPage.jsx](./pages/operational-catalogs/ipd-packages/IPDPackagesPage.jsx)
- [pages/operational-catalogs/laboratory/AddLaboratoryTestPage.css](./pages/operational-catalogs/laboratory/AddLaboratoryTestPage.css)
- [pages/operational-catalogs/laboratory/AddLaboratoryTestPage.jsx](./pages/operational-catalogs/laboratory/AddLaboratoryTestPage.jsx)
- [pages/operational-catalogs/laboratory/EditLaboratoryTestPage.css](./pages/operational-catalogs/laboratory/EditLaboratoryTestPage.css)
- [pages/operational-catalogs/laboratory/EditLaboratoryTestPage.jsx](./pages/operational-catalogs/laboratory/EditLaboratoryTestPage.jsx)
- [pages/operational-catalogs/laboratory/LaboratoryTestDetailsPage.css](./pages/operational-catalogs/laboratory/LaboratoryTestDetailsPage.css)
- [pages/operational-catalogs/laboratory/LaboratoryTestDetailsPage.jsx](./pages/operational-catalogs/laboratory/LaboratoryTestDetailsPage.jsx)
- [pages/operational-catalogs/laboratory/LaboratoryTestsPage.css](./pages/operational-catalogs/laboratory/LaboratoryTestsPage.css)
- [pages/operational-catalogs/laboratory/LaboratoryTestsPage.jsx](./pages/operational-catalogs/laboratory/LaboratoryTestsPage.jsx)
- [pages/operational-catalogs/radiology/AddRadiologyServicePage.css](./pages/operational-catalogs/radiology/AddRadiologyServicePage.css)
- [pages/operational-catalogs/radiology/AddRadiologyServicePage.jsx](./pages/operational-catalogs/radiology/AddRadiologyServicePage.jsx)
- [pages/operational-catalogs/radiology/EditRadiologyServicePage.css](./pages/operational-catalogs/radiology/EditRadiologyServicePage.css)
- [pages/operational-catalogs/radiology/EditRadiologyServicePage.jsx](./pages/operational-catalogs/radiology/EditRadiologyServicePage.jsx)
- [pages/operational-catalogs/radiology/RadiologyServiceDetailsPage.css](./pages/operational-catalogs/radiology/RadiologyServiceDetailsPage.css)
- [pages/operational-catalogs/radiology/RadiologyServiceDetailsPage.jsx](./pages/operational-catalogs/radiology/RadiologyServiceDetailsPage.jsx)
- [pages/operational-catalogs/radiology/RadiologyServicesPage.css](./pages/operational-catalogs/radiology/RadiologyServicesPage.css)
- [pages/operational-catalogs/radiology/RadiologyServicesPage.jsx](./pages/operational-catalogs/radiology/RadiologyServicesPage.jsx)
- [pages/operational-catalogs/rooms/AddRoomPage.css](./pages/operational-catalogs/rooms/AddRoomPage.css)
- [pages/operational-catalogs/rooms/AddRoomPage.jsx](./pages/operational-catalogs/rooms/AddRoomPage.jsx)
- [pages/operational-catalogs/rooms/EditRoomPage.css](./pages/operational-catalogs/rooms/EditRoomPage.css)
- [pages/operational-catalogs/rooms/EditRoomPage.jsx](./pages/operational-catalogs/rooms/EditRoomPage.jsx)
- [pages/operational-catalogs/rooms/RoomDetailsPage.css](./pages/operational-catalogs/rooms/RoomDetailsPage.css)
- [pages/operational-catalogs/rooms/RoomDetailsPage.jsx](./pages/operational-catalogs/rooms/RoomDetailsPage.jsx)
- [pages/operational-catalogs/rooms/RoomsPage.css](./pages/operational-catalogs/rooms/RoomsPage.css)
- [pages/operational-catalogs/rooms/RoomsPage.jsx](./pages/operational-catalogs/rooms/RoomsPage.jsx)
- [pages/operational-catalogs/wards/AddWardPage.css](./pages/operational-catalogs/wards/AddWardPage.css)
- [pages/operational-catalogs/wards/AddWardPage.jsx](./pages/operational-catalogs/wards/AddWardPage.jsx)
- [pages/operational-catalogs/wards/EditWardPage.css](./pages/operational-catalogs/wards/EditWardPage.css)
- [pages/operational-catalogs/wards/EditWardPage.jsx](./pages/operational-catalogs/wards/EditWardPage.jsx)
- [pages/operational-catalogs/wards/WardDetailsPage.css](./pages/operational-catalogs/wards/WardDetailsPage.css)
- [pages/operational-catalogs/wards/WardDetailsPage.jsx](./pages/operational-catalogs/wards/WardDetailsPage.jsx)
- [pages/operational-catalogs/wards/WardsPage.css](./pages/operational-catalogs/wards/WardsPage.css)
- [pages/operational-catalogs/wards/WardsPage.jsx](./pages/operational-catalogs/wards/WardsPage.jsx)
- [pages/profile-security/ChangePasswordPage.css](./pages/profile-security/ChangePasswordPage.css)
- [pages/profile-security/ChangePasswordPage.jsx](./pages/profile-security/ChangePasswordPage.jsx)
- [pages/profile-security/EditMyProfilePage.css](./pages/profile-security/EditMyProfilePage.css)
- [pages/profile-security/EditMyProfilePage.jsx](./pages/profile-security/EditMyProfilePage.jsx)
- [pages/profile-security/MyProfilePage.css](./pages/profile-security/MyProfilePage.css)
- [pages/profile-security/MyProfilePage.jsx](./pages/profile-security/MyProfilePage.jsx)
- [pages/staff-directory/ChangeRolePage.css](./pages/staff-directory/ChangeRolePage.css)
- [pages/staff-directory/ChangeRolePage.jsx](./pages/staff-directory/ChangeRolePage.jsx)
- [pages/staff-directory/EditStaffPage.css](./pages/staff-directory/EditStaffPage.css)
- [pages/staff-directory/EditStaffPage.jsx](./pages/staff-directory/EditStaffPage.jsx)
- [pages/staff-directory/StaffDirectoryPage.css](./pages/staff-directory/StaffDirectoryPage.css)
- [pages/staff-directory/StaffDirectoryPage.jsx](./pages/staff-directory/StaffDirectoryPage.jsx)
- [pages/staff-directory/StaffProfilePage.css](./pages/staff-directory/StaffProfilePage.css)
- [pages/staff-directory/StaffProfilePage.jsx](./pages/staff-directory/StaffProfilePage.jsx)
- [pages/staff-documents/DocumentDetailsPage.css](./pages/staff-documents/DocumentDetailsPage.css)
- [pages/staff-documents/DocumentDetailsPage.jsx](./pages/staff-documents/DocumentDetailsPage.jsx)
- [pages/staff-documents/StaffDocumentsPage.css](./pages/staff-documents/StaffDocumentsPage.css)
- [pages/staff-documents/StaffDocumentsPage.jsx](./pages/staff-documents/StaffDocumentsPage.jsx)
- [pages/staff-documents/UploadDocumentPage.css](./pages/staff-documents/UploadDocumentPage.css)
- [pages/staff-documents/UploadDocumentPage.jsx](./pages/staff-documents/UploadDocumentPage.jsx)
- [pages/staff-documents/VerifyDocumentPage.css](./pages/staff-documents/VerifyDocumentPage.css)
- [pages/staff-documents/VerifyDocumentPage.jsx](./pages/staff-documents/VerifyDocumentPage.jsx)
- [pages/staff-onboarding/AddStaffPage.css](./pages/staff-onboarding/AddStaffPage.css)
- [pages/staff-onboarding/AddStaffPage.jsx](./pages/staff-onboarding/AddStaffPage.jsx)
- [pages/staff-onboarding/OnboardingDetailsPage.css](./pages/staff-onboarding/OnboardingDetailsPage.css)
- [pages/staff-onboarding/OnboardingDetailsPage.jsx](./pages/staff-onboarding/OnboardingDetailsPage.jsx)
- [pages/staff-onboarding/StaffOnboardingPage.css](./pages/staff-onboarding/StaffOnboardingPage.css)
- [pages/staff-onboarding/StaffOnboardingPage.jsx](./pages/staff-onboarding/StaffOnboardingPage.jsx)
- [routes/index.jsx](./routes/index.jsx)
- [schemas/catalogSchema.js](./schemas/catalogSchema.js)
- [schemas/managementSchema.js](./schemas/managementSchema.js)
- [schemas/staffSchema.js](./schemas/staffSchema.js)
- [services/adminService.js](./services/adminService.js)
- [services/catalogService.js](./services/catalogService.js)
- [services/demoResponse.js](./services/demoResponse.js)
- [styles/portal.css](./styles/portal.css)
