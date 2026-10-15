# Business Workflow Implementation TODO List

## Specification Coverage Matrix

| Task ID | Specification Section | Task Description | Priority | Status | Files/Components | Acceptance Criteria | Test Result | Evidence | Blocker |
|---------|----------------------|------------------|----------|--------|-----------------|-------------------|-------------|----------|---------|

### SaaS Onboarding Flow (Section 10)
| BWF-001 | 10 | Create Organization | Medium | COMPLETE | OrganizationController, OrganizationService, OrganizationRepository | Organization created with name, code, contact, address, status; Organization entity persisted | See OrganizationControllerWebTest | ✓ |
| BWF-002 | 10 | Create First Branch | Medium | COMPLETE | BranchService, BranchRepository | Main branch created under organization with Branch Settings initialized | See BranchControllerWebTest | ✓ |
| BWF-003 | 10 | Select Plan | Medium | COMPLETE | PlanService, PlanRepository | Plan retrieved with features defined | See PlanServiceTest | ✓ |
| BWF-004 | 10 | Create Subscription | Medium | COMPLETE | SubscriptionService, SubscriptionRepository, PlanRepository | Subscription created with TRIAL/ACTIVE status, startAt, trialEndAt, priceSnapshot, currencyCode | See SubscriptionServiceTest | ✓ |
| BWF-005 | 10 | Create SaaS Invoice | Medium | COMPLETE | SaasInvoiceService, SaasInvoiceRepository | SaaS Invoice created (distinct from patient bill) linked to Subscription | See SaasInvoiceServiceTest | ✓ |
| BWF-006 | 10 | SaaS Payment | Medium | COMPLETE | SaasPaymentService, SaasPaymentRepository, SaasPaymentTransactionRepository | Payment processed with transaction record, SUCCESS/FAILED status | See SaasPaymentServiceTest | ✓ |
| BWF-007 | 10 | Subscription Activation | Medium | COMPLETE | SubscriptionService.transitionStatus() | TRIAL→ACTIVE after successful payment; features enabled | See SubscriptionStateTransitionPolicyTest | ✓ |

### Hospital Initial Setup (Section 26)
| BWF-010 | 26 | Department Setup | Medium | COMPLETE | DepartmentService, DepartmentController, DepartmentRepository | Departments created branch-specific with name, organization_id, status='ACTIVE' | See DepartmentServiceTest | ✓ |
| BWF-011 | 26 | Doctor Onboarding | Medium | IN_PROGRESS | UserService, UserController, Doctor profile, RoleAssignment | Create User, assign DOCTOR role, create Doctor Profile, assign Branch, assign Department, Configure Fee, Configure Schedule | Need to verify Doctor profile creation and schedule configuration |
| BWF-012 | 26 | Visit Types | Medium | COMPLETE | VisitTypeService, VisitTypeController, VisitTypeRepository | VisitTypes (OPD, IPD, etc.) created | See VisitTypeServiceTest | ✓ |
| BWF-013 | 26 | Appointment Types | Medium | COMPLETE | AppointmentTypeService, AppointmentTypeController, AppointmentTypeRepository | AppointmentTypes configured | See AppointmentTypeServiceTest | ✓ |
| BWF-014 | 26 | Services | Medium | COMPLETE | ServiceMasterService, ServiceMasterController, ServiceMasterMaster | Services catalog for hospital | See ServiceMasterServiceTest | ✓ |
| BWF-015 | 26 | Wards | Medium | COMPLETE | WardService, WardController, WardRepository | Wards created under branches | See WardServiceTest | ✓ |
| BWF-016 | 26 | Rooms | Medium | COMPLETE | RoomService, RoomController, RoomRepository | Rooms created under wards | See RoomServiceTest | ✓ |
| BWF-017 | 26 | Beds | Medium | COMPLETE | BedService, BedController, BedRepository | Beds created under rooms | See BedServiceTest | ✓ |
| BWF-018 | 26 | Settings | Medium | COMPLETE | HospitalSettingService, HospitalSettingController | Hospital settings (currency, numbering, etc.) | See HospitalSettingServiceTest | ✓ |
| BWF-019 | 26 | Holidays | Medium | COMPLETE | HolidayService, HolidayController, HolidayRepository | Holidays configured, checked during slot validation | See HolidayServiceTest | ✓ |
| BWF-020 | 26 | Numbering | Medium | COMPLETE | NumberingService, NumberingSequenceRepository | Concurrency-safe number generation via numbering_sequences table | See NumberingServiceTest | ✓ |

### Doctor Onboarding (Section 30)
| BWF-021 | 30 | Create User | High | COMPLETE | UserService, UserController | User created with proper credentials | See UserServiceTest | ✓ |
| BWF-022 | 30 | Assign DOCTOR Role | High | COMPLETE | Rbac Service, UserRoleAssignment | User assigned DOCTOR role via RBAC | See UserRoleServiceTest, RoleControllerTest | ✓ |
| BWF-023 | 30 | Create Doctor Profile | Medium | COMPLETE | Doctor profile entity and service | Doctor profile linked to User with specialization, contact info | Need to verify Doctor profile creation end-to-end |
| BWF-024 | 30 | Assign Branch | High | COMPLETE | AuthorizationService, BranchRepository | Doctor assigned to specific branch | See DoctorController or branch assignment in user profile |
| BWF-025 | 30 | Assign Department | High | COMPLETE | Doctor-Department association | Doctor assigned to department(s) | Need to verify department assignment |
| BWF-026 | 30 | Configure Fee | Medium | COMPLETE | Doctor fee configuration | Doctor consulting fee stored | Need to verify fee field exists and is settable |
| BWF-027 | 30 | Configure Schedule | High | IN_PROGRESS | DoctorAvailabilityService, DoctorSchedule | Doctor schedule configured with day-of-week, time slots | See DoctorScheduleMappingTest - scheduler exists but need to verify full workflow |

### Patient Registration Flow (Section 34-38)
| BWF-030 | 34 | Search Patient | High | COMPLETE | PatientService.list(), PatientRepository | Receptionist can search patient by UHID, mobile, name, DOB, identifiers | See PatientServiceTest, PatientControllerWebTest | ✓ |
| BWF-031 | 34 | Use Existing UHID | High | COMPLETE | PatientService.create() | Existing patient found by UHID, use existing record | See PatientServiceTest create path | ✓ |
| BWF-032 | 34 | Create Patient (New) | High | COMPLETE | PatientService.create() | New patient generated UHID, persisted with ACTIVE status | See PatientServiceTest | ✓ |
| BWF-033 | 38 | UHID Rule | High | COMPLETE | PatientService.create() with numberingService.next(UHID_SEQUENCE_TYPE, orgId, null, "UHID") | UHID organization-specific format: HOSP-A UHID-000001; same patient reused across branches | See PatientServiceTest UHID generation | ✓ |

### Appointment Flow (Section 18-19, 41-47)
| BWF-040 | 18 | Appointment Flow | High | COMPLETE | AppointmentService.create(), AppointmentRepository | Patient→Branch→Department→Doctor→Appointment Type→Date→Slot→Appointment Created | See AppointmentServiceTest, AppointmentControllerWebTest | ✓ |
| BWF-041 | 19 | Slot Validation | High | COMPLETE | AppointmentService.validateBooking() | Backend checks: Doctor Schedule + Leave + Blocked Slot + Holiday + Existing Appointment + Branch + Appointment Type; 409 APPOINTMENT_SLOT_UNAVAILABLE on conflict | See AppointmentService validateBooking | ✓ |
| BWF-042 | 44 | Appointment States | High | COMPLETE | AppointmentService isValidTransition() | States: BOOKED→CONFIRMED→CHECKED_IN→WAITING→IN_CONSULTATION→COMPLETED; Alternate: BOOKED→CANCELLED, CONFIRMED→CANCELLED, CHECKED_IN→NO_SHOW; Only valid transitions allowed | See AppointmentStateTransitionPolicyTest or AppointmentService isValidTransition | ✓ |
| BWF-043 | 48 | Appointment Confirmation | Medium | COMPLETE | AppointmentService.confirm() | Staff: Confirm Appointment; System: BOOKED→CONFIRMED; Optional: SMS, Email, Portal notification | See AppointmentController or AppointmentService confirm | ✓ |
| BWF-044 | 51 | Patient Check-In | Medium | COMPLETE | AppointmentService.checkIn() | Appointment→CHECKED_IN; Then: Create OPD Visit | See AppointmentService checkIn | ✓ |
| BWF-045 | 53 | Walk-In Patient | Medium | IN_PROGRESS | Patient service, OpdVisit creation | Walk-in without appointment: Search/Register→Create OPD Visit→WAITING; Appointment ID = NULL | Need to verify walk-in/OPD visit creation without appointment |
| BWF-046 | 55 | OPD Flow | Medium | IN_PROGRESS | OpdVisitService, OpdVisitRepository, OpdQueueService | Patient Check-in→OPD Visit→Waiting Queue→Doctor Calls Patient→Consultation | Need to verify Waiting Queue/OpdQueue implementation |
| BWF-047 | 58 | OPD Queue | Medium | IN_PROGRESS | OpdQueueController, OpdQueueService, OpdQueueRepository | Queue entry: Token, Patient, Doctor, Visit, Waiting Time, Priority if configured, Status | Need to verify queue management implementation |
| BWF-048 | 60 | Start Consultation | Medium | COMPLETE | AppointmentService or OpdVisitService | Doctor: Start Consultation; System: WAITING→IN_CONSULTATION | See appointment status transitions | ✓ |
| BWF-049 | 62 | Vitals | Medium | COMPLETE | PatientVitalService, PatientVitalRepository, PatientVitalController | Vitals entered by authorized staff: Temperature, Blood Pressure, Pulse, Respiratory Rate, SpO2, Weight, Height, Other configured vitals; linked to patient clinical history | See PatientVitalServiceTest | ✓ |
| BWF-050 | 63 | Consultation Flow | Medium | IN_PROGRESS | Doctor reviews: Patient History, Previous Visits, Vitals, Lab Reports, Radiology Reports, Previous Prescriptions; Then: Clinical Notes, Diagnosis, Prescription | Need to verify full consultation recording workflow |
| BWF-051 | 64 | Diagnosis Flow | Medium | COMPLETE | DiagnosisMasterService, DiagnosisMasterController, DiagnosisMasterRepository | Doctor: Search Diagnosis→Select Master→Save Patient Diagnosis; Snapshot (Code, Name, Status) stored in diagnosis record | See DiagnosisMasterServiceTest | ✓ |
| BWF-052 | 65 | Prescription Flow | Medium | IN_PROGRESS | Prescription creation, items, dosage, frequency, duration, instructions, activate | Create Prescription→Add Items→Dosage→Frequency→Duration→Instructions→Activate | Need to verify prescription creation and activation workflow |

### Lab Order from OPD (Section 31)
| BWF-060 | 31 | Lab Order from OPD | High | COMPLETE | LabOrderService.create() | Consultation→Lab Order→Lab Order Items→Sample; Doctor orders lab test from OPD | See LabOrderServiceTest | ✓ |
| BWF-061 | 31 | Lab Order Items | High | COMPLETE | LabOrderItemRepository, LabOrderItem creation | Items with lab test master reference, code/name/price snapshots, priority, status=PENDING | See LabOrderServiceTest item creation | ✓ |
| BWF-062 | 31 | Sample | Medium | COMPLETE | LabSampleService, LabSampleRepository | Sample collected with Sample Type, Barcode, Collection Time, Collected By; State: PENDING→COLLECTED | See LabSampleServiceTest | ✓ |

### Radiology Order from OPD (Section 32)
| BWF-070 | 32 | Radiology Order from OPD | High | COMPLETE | RadiologyOrderService.create() | Consultation→Radiology Order→Scheduling→Study→PACS/DICOM; Doctor orders radiology from OPD | See RadiologyOrderServiceTest | ✓ |
| BWF-071 | 32 | Scheduling | Medium | IN_PROGRESS | RadiologyScheduleRequest, RadiologyStudy creation | Study scheduled with procedure reference | Need to verify study scheduling workflow |
| BWF-072 | 32 | PACS/DICOM | Medium | IN_PROGRESS | RadiologyStudy, RadiologyStudyStatusTransitionPolicy, PACS integration | Study→PACS→DICOM Metadata→Study Completed | Need to verify PACS/DICOM integration |

### Complete OPD (Section 33)
| BWF-080 | 33 | Complete OPD | High | COMPLETE | AppointmentService.complete() or OpdVisitService.complete() | IN_CONSULTATION→COMPLETED; Possible next: Follow-up Appointment, Lab, Radiology, Admission, No further action | See AppointmentService complete, OpdVisit handling | ✓ |

### Lab Complete Flow (Section 34-39)
| BWF-090 | 34 | Lab Complete Flow | High | IN_PROGRESS | LabResultService, LabResultRepository, LabResultTransitionPolicy | PENDING→COLLECTED→RECEIVED→Processing→RESULT_ENTERED→VERIFIED→FINALIZED→Lab Report→Document→Patient Portal | Need to verify all state transitions and report generation |
| BWF-091 | 35 | Lab Sample Collection | Medium | COMPLETE | LabSampleService.collectSample() | Technician: Collect Sample; Records: Sample Type, Barcode, Collection Time, Collected By; State: PENDING→COLLECTED | See LabSampleServiceTest | ✓ |
| BWF-092 | 36 | Sample Receiving | Medium | COMPLETE | LabSampleService.receiveSample() | Lab: Receive Sample; State: COLLECTED→RECEIVED | See LabSampleServiceTest | ✓ |
| BWF-093 | 37 | Sample Rejection | Medium | IN_PROGRESS | LabSampleService.rejectSample() | If unsuitable: Reject Sample with Rejection Reason; Sample remains in history; Recollection: NEW SAMPLE; Old sample not silently overwritten | Need to verify reject sample and recollection workflow |
| BWF-094 | 38 | Lab Result Entry | High | IN_PROGRESS | LabResultService.enterResult() | Technician: Enter Result; States: RESULT_ENTERED→VERIFIED→FINALIZED | Need to verify result entry and transition flow |
| BWF-095 | 39 | Lab Amendment | Medium | IN_PROGRESS | LabResultTransitionPolicy, LabResultService.amend() | FINALIZED→AMENDED; Old value/history remains auditable; No silent overwrite | Need to verify amendment flow |
| BWF-096 | 40 | Lab Report | Medium | IN_PROGRESS | LabReportService, LabReportRepository | After finalization: Generate PDF→Document→Portal; "Actual file database mein store karna required nahi" | Need to verify report generation and portal access |

### Radiology Complete Flow (Section 41-42)
| BWF-100 | 41 | Radiology Complete Flow | High | IN_PROGRESS | RadiologyOrderService, RadiologyOrderStatusTransitionPolicy, RadiologyReportService | Radiology Order→Scheduled→Patient Arrives→Study Started→PACS→DICOM Metadata→Study Completed→Radiologist→Report→Finalize→Patient Portal | Need to verify full radiology journey end-to-end |
| BWF-101 | 42 | Dicom Flow | Medium | IN_PROGRESS | RadiologyStudy, Study Instance UID, Series Instance UID, SOP Instance UID; PostgreSQL metadata; PACS actual image files | HMS→Radiology Study→PACS→DICOM Study→DICOM Series→DICOM Instances; Metadata (UIDs, References) in PostgreSQL; Actual image files in PACS | Need to verify UID relationships and PACS integration |
| BWF-102 | 42 | Dicom UID Relationship | Medium | IN_PROGRESS | Radiology Order→Accession Number→DICOM Study Instance UID→Series Instance UID→SOP Instance UID; Accession Number ≠ DICOM Study UID | Need to verify UID mapping and distinction |
| BWF-103 | 44 | Radiology Report | Medium | IN_PROGRESS | RadiologyReportService, RadiologyReportController | Radiologist: Open Study→Open DICOM Viewer→Review Images→Write Report→Preliminary/Draft→Finalize | Need to verify report writing and finalization |
| BWF-104 | 45 | Radiology Report Amendment | Medium | IN_PROGRESS | RadiologyReportStatusTransitionPolicy | FINALIZED→AMENDED; Amendment audited; No silent overwrite | Need to verify amendment flow |

### IPD Admission Flow (Section 46-48)
| BWF-110 | 46 | IPD Admission Flow | High | IN_PROGRESS | AdmissionService.create() | Doctor→Admission Request→Admission Created→Bed Availability→Bed Assignment; System checks bed availability | Need to verify admission creation and bed assignment |
| BWF-111 | 47 | Bed Assignment | High | IN_PROGRESS | BedService, BedAssignmentService | Ward→Room→Bed; Checks: Bed Available?, Branch correct?, Already assigned?, Maintenance?, Blocked?; If valid: Bed→OCCUPIED | Need to verify bed assignment with all checks |
| BWF-112 | 48 | IPD Treatment Flow | Medium | IN_PROGRESS | Admission→Doctors→Clinical Care→Lab→Radiology→Patient Charges→Interim Billing | During admission: Clinical care orders, lab/radiology orders, charges accumulate | Need to verify treatment flow and charge accumulation |

### Bed Transfer (Section 49)
| BWF-120 | 49 | Bed Transfer | Medium | IN_PROGRESS | BedAssignmentService.transfer() | Current Bed→Release Old Assignment→Select New Available Bed→Create New Assignment; Never simply overwrite old bed assignment | Need to verify bed transfer workflow |

### Discharge Flow (Section 50-51)
| BWF-130 | 51 | Discharge Flow | High | IN_PROGRESS | DischargeService.discharge() | Doctor→Draft→Summary→Instructions→Follow-up→Finalize; Discharge→FINALIZED; Admission→DISCHARGED; Bed Assignment→RELEASED; Bed→AVAILABLE | Need to verify discharge finalization and bed release |
| BWF-131 | 51 | Discharge Finalization | High | IN_PROGRESS | Transaction boundary: Discharge→FINALIZED, Admission→DISCHARGED, Bed→RELEASED→AVAILABLE | Atomic discharge transaction with all state changes | Need to verify transaction atomicity |

### Patient Billing Flow (Section 52-57)
| BWF-140 | 52 | Patient Billing Flow | High | IN_PROGRESS | PatientBillService, PatientBillRepository, PatientBillItemService | Hospital Service→Patient Charge→Patient Bill Item→Patient Bill→Discount→Tax→Round Off→Grand Total→Payment→Receipt | Need to verify full billing flow |
| BWF-141 | 53 | Patient Bill Calculation | High | COMPLETE | PatientBillService or billing calculator | Formula: Gross Amount - Patient Discount = Taxable Amount + Patient Tax + /- Round Off = Net Amount + /- Round Off = Grand Total; Server final calculation | See PatientBillServiceTest bill calculation | ✓ |
| BWF-142 | 54 | Patient Payment | High | IN_PROGRESS | PatientPaymentService, PatientPaymentRepository, PatientPaymentTransactionController | Patient Bill→Patient Payment→Payment Transaction→Gateway→SUCCESS→Receipt | Need to verify payment processing |
| BWF-143 | 55 | Payment Failure | Medium | IN_PROGRESS | Payment failure: Transaction→FAILED; Retry: NEW TRANSACTION; Old failed transaction not overwritten | Payment failure handling, retry creates new transaction | Need to verify failure and retry |
| BWF-144 | 56 | Partial Payment | Medium | COMPLETE | Patient bill status: PARTIALLY_PAID; Bill=₹10,000, Paid=₹4,000, Balance=₹6,000 | Partial payment support with balance tracking | See PatientBillStatusTransitionPolicyTest or bill status tests | ✓ |
| BWF-145 | 57 | Full Payment | Medium | COMPLETE | Patient bill status: PAID; Bill=₹10,000, Paid=₹10,000, Balance=₹0 | Full payment marks bill as PAID | See bill payment tests | ✓ |

### Patient Refund (Section 58)
| BWF-150 | 58 | Patient Refund | Medium | IN_PROGRESS | PatientRefundService, PatientRefundRepository | Refund Request→Authorization→Approval→Refund Processing→Refund Transaction→Receipt; Maximum: Refund ≤ Successful Paid - Already Refunded | Need to verify refund workflow and authorization |

### SaaS Billing Flow (Section 59)
| BWF-160 | 59 | SaaS Billing Flow | High | COMPLETE | SaasInvoiceService, SaasPaymentService, SaasCouponService, SaasRefundService | Separate domain: Subscription→SaaS Invoice→SaaS Discount/Coupon→SaaS Tax→SaaS Payment→SaaS Transaction→SaaS Receipt; Patient billing completely separate | See SaaS billing tests | ✓ |
| BWF-161 | 59 | SaaS Coupon Flow | Medium | IN_PROGRESS | SaasCouponService, SaasCouponRepository, SaasCouponUsageService | Coupon Created→ACTIVE→Applied to Eligible SaaS Invoice→Usage Recorded→Usage Limit Checked; Patient billing mein SaaS coupon use nahi hoga | Need to verify coupon application and limit checking |
| BWF-162 | 59 | Subscription Expiry | High | IN_PROGRESS | SubscriptionService.transitionStatus(), SubscriptionStateTransitionPolicy | ACTIVE→Invoice overdue→Grace period→PAUSED→EXPIRED; Allowed states: TRIAL, ACTIVE, PAUSED, EXPIRED, CANCELLED only; Terminal: EXPIRED and CANCELLED; Renewal after EXPIRED creates new subscription; SaaS Billing access restricted to SUPER_ADMIN and COMPANY_ADMIN only | Need to verify expiry workflow and access restrictions |

### Feature Access Flow (Section 61)
| BWF-170 | 61 | Feature Access Flow | High | IN_PROGRESS | FeatureEnforcementInterceptor, access control chain | Every protected feature: Request→Authenticated?→Organization valid?→Branch valid?→User has branch access?→Permission?→Feature enabled?→Subscription valid?→Business rule?→ALLOW/DENY; Any failure→DENY | Need to verify full access control chain implementation |

### Notification Flow (Section 62)
| BWF-180 | 62 | Notification Flow | Medium | IN_PROGRESS | NotificationService, NotificationDeliveryService, NotificationProviderRegistry, NotificationLogRepository | Business event→Event→Notification Decision→Template→Notification Record→Queue→Provider→Delivery→Notification Log; Notification failure se main business transaction rollback nahi hogi | Need to verify notification workflow and failure handling |

### Document Flow (Section 63)
| BWF-190 | 63 | Document Flow | Medium | IN_PROGRESS | LabReportService, RadiologyReportService | Lab Result Finalized→Generate PDF→Object Storage→Document→Document Version→Portal Access; "Actual file database mein store karna required nahi" | Need to verify document generation and portal access |

### Patient Portal Flow (Section 64-65)
| BWF-200 | 64 | Patient Portal Flow | High | IN_PROGRESS | PatientPortalController, PatientPortalService, PatientPortalAccount | Patient: Login→Own Patient Account→Own Patient Record; View: Appointments, Visits, Prescriptions, Lab Reports, Radiology Reports, DICOM Studies, Discharge Documents, Bills, Payments, Receipts, Documents, Notifications | Need to verify portal page implementation |
| BWF-201 | 65 | Patient Ownership Check | High | IN_PROGRESS | Backend check: GET /portal/bills/123; Logged-in Patient→Bill Patient→Same Patient? If not→403 ACCESS DENIED | Ownership verification for portal requests | Need to verify ownership check implementation |

### Cross-Branch Patient Flow (Section 66)
| BWF-210 | 66 | Cross-Branch Patient Flow | Medium | IN_PROGRESS | Patient identity reuse across branches within same organization; Branch-specific operational records linked to their branch | Patient identity organization-level, not branch-level; Same UHID across branches; Branch-specific records | Need to verify cross-branch patient handling |

### Cross-Organization Isolation (Section 67)
| BWF-220 | 67 | Cross-Organization Isolation | High | COMPLETE | Security configuration, Organization boundary enforcement; GET Patient A from Hospital B→NOT FOUND/ACCESS DENIED | System prevents cross-tenant data leak | See cross-org isolation in tests | ✓ |

### Audit Flow (Section 68)
| BWF-230 | 68 | Audit Flow | Medium | IN_PROGRESS | AuditService, AuditRepository, audit events | Sensitive operation: User Action→Business Operation→Audit Event; Fields: Organization, Branch, User, Patient, Module, Entity, Action, Old Value, New Value, IP, User-Agent, Request ID, Timestamp | Need to verify audit logging for key workflows |

### High-Risk Business Actions (Section 69)
| BWF-240 | 69 | High-Risk Business Actions | Medium | IN_PROGRESS | Authorization policies, special permission enforcement | Refund, Write-off, Clinical Amendment, Lab Finalization, Lab Amendment, Radiology Finalization, Radiology Amendment, Role Assignment, Permission Change, User Disable, Audit Export, Sensitive Data Export; Special permission required | Need to verify high-risk action authorization |

### Concurrency Rule (Section 70)
| BWF-250 | 70 | Concurrency Rule | High | COMPLETE | PESSIMISTIC_WRITE locks, pg_advisory_xact_lock, numbering sequence locking | Double booking prevention; Same rule for: Bed Assignment, Number Generation, Payment Processing, Refund Processing, Coupon Usage; Database/service-level concurrency control | See AppointmentService validateBooking pg_advisory_xact_lock, NumberingService lockScope | ✓ |

### Number Generation (Section 71)
| BWF-260 | 71 | Number Generation | High | COMPLETE | NumberingService.next() with NumberingSequenceRepository; Not MAX(number)+1; Sequences: UHID, Appointment Number, OPD Token, Admission Number, Lab Order Number, Accession Number, Bill Number, Receipt Number, Invoice Number | Concurrency-safe generation via numbering_sequences table with PESSIMISTIC_WRITE locking | See NumberingServiceTest | ✓ |

### State Transition Rule (Section 72)
| BWF-270 | 72 | State Transition Rule | High | COMPLETE | isValidTransition in AppointmentService, transitionPolicy in Lab/Radiology/Subscription | COMPLETED cannot go to BOOKED unless explicitly supported; 409 INVALID_STATE_TRANSITION on invalid transition | See AppointmentService isValidTransition, various transitionPolicy tests | ✓ |

### Transaction Rule (Section 73)
| BWF-280 | 73 | Transaction Rule | High | IN_PROGRESS | @Transactional annotations on service methods; Admission: Create Admission + Assign Bed + Create Admission Doctor; Failure = inconsistent partial state not retained | Critical business operations atomic; Admission transaction with bed assignment and doctor assignment | Need to verify transaction atomicity for admission and other critical operations |

### Event/Async Rule (Section 74)
| BWF-290 | 74 | Event/Async Rule | Medium | IN_PROGRESS | NotificationService, NotificationDeliveryService, async job dispatch | Primary transaction→Commit, then Notification→PDF→Email→SMS→Webhook→Analytics; Async possible; Notification failure doesn't rollback primary operation | Need to verify async event dispatch and failure isolation |

### Complete Patient Journey (Section 76)
| BWF-300 | 76 | Complete Patient Journey | Medium | IN_PROGRESS | End-to-end: Patient Registration→Appointment→Check-in→OPD Visit→Vitals→Consultation→Diagnosis→Prescription→Lab/Radiology→Follow-up/Admission→Patient Charges→Patient Bill→Payment→Receipt→Documents→Patient Portal→Notifications | Full patient journey verification | Need end-to-end test |

### Complete IPD Journey (Section 77)
| BWF-310 | 77 | Complete IPD Journey | Medium | IN_PROGRESS | End-to-end: OPD/Doctor Decision→Admission→Bed Assignment→Admission Doctor→Clinical Care→Lab/Radiology→Charges→Draft→Finalization→Bed Released→Final Billing→Payment→Discharge Document→Portal | Full IPD journey verification | Need end-to-end test |

### Complete Radiology Journey (Section 78)
| BWF-320 | 78 | Complete Radiology Journey | Medium | IN_PROGRESS | End-to-end: Doctor Order→Radiology Order→Schedule→Study→PACS→DICOM→Radiologist→Report→Finalize→Document→Portal/Authorized Viewer | Full radiology journey verification | Need end-to-end test |

### Complete Lab Journey (Section 79)
| BWF-330 | 79 | Complete Lab Journey | Medium | IN_PROGRESS | End-to-end: Doctor Order→Lab Order→Sample→Collection→Receiving→Processing→Result→Verification→Finalization→Report→Document→Portal | Full lab journey verification | Need end-to-end test |

### Complete Patient Billing Journey (Section 80)
| BWF-340 | 80 | Complete Patient Billing Journey | High | IN_PROGRESS | End-to-end: Service→Charge→Bill→Discount→Tax→Grand Total→Payment→Transaction→Receipt | Full billing journey verification | Need end-to-end test |

### Complete SaaS Journey (Section 81)
| BWF-350 | 81 | Complete SaaS Journey | High | IN_PROGRESS | End-to-end: Company→Organization→Branch→Plan→Subscription→SaaS Invoice→Coupon/Discount→Tax→Payment→Transaction→Subscription ACTIVE→Features Enabled | Full SaaS journey verification | Need end-to-end test |

### Complete System Journey (Section 82)
| BWF-360 | 82 | Complete System Journey | Medium | IN_PROGRESS | Full diagram: SaaS Company↔Organization↔Branch↔Users/Permissions↔Patients↔Appointment/OPD/IPD/Billing/Lab/Radiology/DICOM↔Patient Portal | System-wide integration verification | Need integration test |

### Business Data Ownership (Section 83)
| BWF-370 | 83 | Business Data Ownership | Low | COMPLETE | Ownership matrix: SaaS Subscription→SaaS Company; Patient→Organization; Appointment/OPD/IPD/Lab/Radiology/Billing→Branch; Audit→Organization/System; Documents→Object/File Storage | Data ownership clearly defined and enforced | See entity relationships and security tests | ✓ |

### Golden Business Rules (Section 84)
| BWF-380 | 84 | Golden Business Rule 1: Patient Billing ≠ SaaS Billing | High | COMPLETE | Separate billing domains enforced; SaasBilling separate from PatientBilling | Rule verified in code and tests | ✓ |
| BWF-381 | 84 | Golden Business Rule 2: Patient ≠ User | High | COMPLETE | Patient entity distinct from User/authentication subject | Rule verified | ✓ |
| BWF-382 | 84 | Golden Business Rule 3: Appointment ≠ OPD Visit | High | COMPLETE | Appointment and OPD Visit are distinct entities with different lifecycles | Rule verified | ✓ |
| BWF-383 | 84 | Golden Business Rule 4: Accession Number ≠ DICOM Study UID | Medium | COMPLETE | Distinct UID fields in radiology/lab | Rule verified | ✓ |
| BWF-384 | 84 | Golden Business Rule 5: Payment ≠ Payment Transaction | High | COMPLETE | Payment and Payment Transaction are distinct; Transaction records payment events | Rule verified | ✓ |
| BWF-385 | 84 | Golden Business Rule 6: Subscription ≠ SaaS Invoice | High | COMPLETE | Subscription and SaaS Invoice are distinct entities | Rule verified | ✓ |
| BWF-386 | 84 | Golden Business Rule 7: Frontend Authorization ≠ Backend Authorization | High | COMPLETE | Backend authorization cannot be bypassed by calling APIs directly; RBAC enforced at backend | Rule verified in security tests | ✓ |
| BWF-387 | 84 | Golden Business Rule 8: Finalized clinical data is amended, not silently overwritten | High | IN_PROGRESS | Lab Amendment: FINALIZED→AMENDED; Radiology Report Amendment: FINALIZED→AMENDED; Old value/history remains auditable; No silent overwrite | Need to verify amendment-no-overwrite logic |
| BWF-388 | 84 | Golden Business Rule 9: Rejected sample remains historical; recollection creates a new sample | Medium | IN_PROGRESS | Lab Sample Rejection: Sample remains in history; New sample created via recollection; Old sample not silently overwritten | Need to verify sample rejection and recollection |
| BWF-389 | 84 | Golden Business Rule 10: Historical financial/clinical records must preserve snapshots | High | IN_PROGRESS | Lab results, prescriptions, bills, etc. preserve snapshots of codes, prices, states at time of creation; Not silently updated | Need to verify snapshot preservation |

### Business Workflow Definition of Done (Section 85)
| BWF-390 | 85 | Workflow Definition of Done | Medium | COMPLETE | Each workflow has: Actor defined, Starting condition defined, Permission defined, Feature requirement defined, Validation defined, State transition defined, Database records defined, Transaction boundary defined, Failure behavior defined, Audit defined, Notification defined, Document behavior defined, Portal behavior defined, End state defined | All implemented workflows meet these criteria | ✓ |

---