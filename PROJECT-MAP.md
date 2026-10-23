# Project map

Paths below are relative to `frontend/src/` and `backend/src/main/java/com/hms/`, respectively. All listed paths were checked against the working tree.

| Feature | Frontend path | API wrapper | Backend controller / service path |
| --- | --- | --- | --- |
| Login | `auth/Login.jsx` | `auth/auth.api.js` | `modules/auth/controller/AuthController.java`<br>`modules/auth/service/AuthService.java` |
| Hospitals | `roles/super-admin/hospitals/` | `api/organization.api.js` | `modules/organization/controller/OrganizationController.java`<br>`modules/organization/service/OrganizationService.java` |
| Branches | `roles/hospital-owner/branches/` | `api/branch.api.js` | `modules/branch/controller/BranchController.java`<br>`modules/branch/service/BranchService.java` |
| Subscriptions | `roles/super-admin/subscriptions/`; `roles/hospital-owner/management/OwnerManagementPages.jsx` | `api/subscription.api.js`; `api/owner.api.js` | `modules/subscription/controller/SubscriptionController.java`<br>`modules/subscription/service/SubscriptionService.java` |
| Staff | `roles/hospital-admin/staff/` | `api/staff.api.js` | `modules/staff/controller/StaffController.java`<br>`modules/staff/service/StaffDirectoryService.java` |
| Patients | `roles/receptionist/patients/` | `api/patient.api.js` | `modules/patient/controller/PatientController.java`<br>`modules/patient/service/PatientService.java` |
| Appointments | `roles/receptionist/appointments/` | `api/appointment.api.js` | `modules/appointment/controller/AppointmentController.java`<br>`modules/appointment/service/AppointmentService.java` |
| OPD queue | `roles/receptionist/queue/` | `api/opd.api.js` | `modules/opd/controller/OpdVisitController.java`<br>`modules/opd/service/OpdVisitService.java` |
| IPD reception | `roles/receptionist/ipd/IpdPage.jsx` | `api/receptionist.api.js` | `modules/receptionist/controller/AdmissionRequestController.java`<br>`modules/receptionist/service/AdmissionRequestService.java` |
| Patient billing | `roles/receptionist/billing/BillingPage.jsx` | `api/billing.api.js` | `modules/patientbilling/controller/PatientBillController.java`<br>`modules/patientbilling/service/PatientBillService.java` |
| Owner pricing | `roles/hospital-owner/management/OwnerManagementPages.jsx` | `api/owner.api.js` | `modules/pricing/OwnerPricingController.java`<br>`modules/pricing/OwnerPricingService.java` |
| Owner dashboard | `roles/hospital-owner/dashboard/OwnerDashboard.jsx` | `api/owner.api.js` | `roles/hospitalowner/dashboard/controller/OwnerDashboardController.java`<br>`roles/hospitalowner/dashboard/service/OwnerDashboardService.java` |
| Owner monitoring | `roles/hospital-owner/dashboard/OwnerDashboard.jsx` | `api/owner.api.js` | `roles/hospitalowner/monitoring/controller/OwnerMonitoringController.java`<br>`roles/hospitalowner/monitoring/service/OwnerMonitoringService.java` |
| Receptionist dashboard | `roles/receptionist/dashboard/DashboardPage.jsx` | `api/receptionist.api.js` | `roles/receptionist/dashboard/controller/ReceptionistDashboardController.java`<br>`roles/receptionist/dashboard/service/ReceptionistDashboardService.java` |
| Hospital-admin overview | `roles/hospital-admin/dashboard/OverviewPage.jsx` | `api/staff.api.js` | `roles/hospitaladmin/dashboard/controller/HospitalAdminDashboardController.java`<br>`roles/hospitaladmin/dashboard/service/HospitalAdminDashboardService.java` |
| Platform company | `roles/super-admin/hospitals/CreateHospital.jsx` | `api/company.api.js` | `roles/superadmin/company/controller/CompanyController.java`<br>`roles/superadmin/company/service/CompanyService.java` |
| Super-admin plans | `roles/super-admin/subscriptions/` | `api/plan.api.js` | `roles/superadmin/plans/controller/PlanController.java`<br>`roles/superadmin/plans/service/PlanService.java` |
| Super-admin hospital provisioning | `roles/super-admin/hospitals/CreateHospital.jsx` | `api/hospitalProvisioning.api.js` | `roles/superadmin/hospitals/HospitalProvisioningController.java`<br>`roles/superadmin/hospitals/HospitalProvisioningService.java` |
| Super-admin overview | `roles/super-admin/dashboard/Overview.jsx` | `api/organization.api.js`; `api/branch.api.js`; `api/subscription.api.js` | `modules/organization/controller/OrganizationController.java`<br>`modules/organization/service/OrganizationService.java` |
| Doctor dashboard (existing shared page) | `roles/staff/home/StaffHome.jsx` | No API calls in this page | No dedicated doctor dashboard endpoint |
| Clinical consultations | No dedicated clinical page | No dedicated clinical wrapper | `modules/clinical/controller/ConsultationController.java`<br>`modules/clinical/service/ConsultationService.java` |

Clinical backend functionality also lives in `modules/clinical/` (including prescription and consultation APIs). There is no dedicated clinical frontend module or wrapper; the existing shared StaffHome and OPD/reception workflows are preserved. Core admission APIs also remain in `modules/ipd/`. SaaS invoicing is separate in `modules/saasbilling/`; no dedicated SaaS billing frontend wrapper was found. The doctor dashboard currently uses the shared StaffHome page rather than a dedicated role frontend. The hospital-admin overview aggregates existing staff endpoints. Super-admin overview aggregates the existing organization, branch, plan and subscription wrappers via its role context. No new dashboard endpoints were created.

See [frontend structure](frontend/STRUCTURE.md) and [backend structure](backend/STRUCTURE.md) for the complete navigation rules.

Platform-owned entities now live at `roles/superadmin/company/entity/Company.java`, `roles/superadmin/plans/entity/Plan.java`, `roles/superadmin/plans/entity/PlanFeature.java` and `roles/superadmin/features/entity/Feature.java`. Their DTOs, repositories, mappers and services are beside them within the same role/module. The initial platform role/account runner is `roles/superadmin/bootstrap/PlatformBootstrapRunner.java`.
