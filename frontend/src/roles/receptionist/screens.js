// 50 distinct routed screens grouped by receptionist workflow. Each entry defines its own UI purpose.
const sections=[
 ['Authentication & Branch Context','auth',[
  ['login','Receptionist Login','Secure demo sign-in','login'],['branch-context','Assigned Branch & Access','Branch-scoped role and permissions','branch'],['session-security','Session & Security','Session controls and MFA guidance','security']]],
 ['Dashboard','dashboard',[
  ['overview','Receptionist Dashboard',"Today's operational overview",'dashboard'],['daily-worklist','Daily Receptionist Worklist','Actionable work for the current shift','tasks']]],
 ['Patients','patients',[
  ['directory','Patient Directory','Search and locate registered patients','patients'],['patient-profile','Patient Profile','Patient information and administrative history','profile'],['visits-tokens','Visits & Tokens','OPD visit and token history','visits'],['patient-documents','Patient Documents','Uploaded and verified documents','documents'],['patient-ipd-history','Patient IPD History','Admission and discharge timeline','admissions']]],
 ['Registration','registration',[
  ['new-patient','New Patient Registration','Create a new patient record','registration'],['identity-documents','Identity & Documents','Optional Aadhaar and identification attachments','documents'],['registration-success','Registration Confirmation','UHID and next actions','success']]],
 ['Appointments','appointments',[
  ['appointment-list','Appointments Overview','Assigned bookings and daily schedule','appointments'],['book-appointment','Book Appointment','Receptionist booking with doctor availability','booking'],['doctor-schedule','Doctor Auto Schedule','Available doctors and time slots','schedule'],['reschedule-cancel','Reschedule / Cancel','Authorized appointment changes with reasons','reschedule']]],
 ['Live Queue','queue',[
  ['live-queue','Live OPD Queue','Waiting, in consultation and completed tokens','queue'],['token-details','Token Details & Reprint','Patient token and visit details','token'],['queue-control','Queue Coordination','Authorized queue and no-show controls','queueControl'],['queue-history','Queue History','Completed, skipped and rescheduled tokens','queueHistory']]],
 ['IPD Admissions & Discharges','ipd',[
  ['ipd-overview','IPD Overview','Admission and discharge work queues','ipd'],['new-admission','New Admission Wizard','Verify doctor advice and collect details','admissionForm'],['advice-verification','Admission Advice Verification','Doctor-authored admission advice status','advice'],['bed-board','Live Bed Board','Available, occupied, cleaning and reserved beds','beds'],['bed-assignment','Bed Assignment','Eligibility suggestions and available beds','assignBed'],['transfer-bed-change','Patient Transfer / Bed Change','Authorized transfer requests and audit','transfer'],['emergency-admission','Emergency Admission','Administrative intake with doctor-controlled clinical decisions','emergency'],['discharge-queue','Discharge Queue','Medical and billing clearance status','discharge'],['discharge-details','Discharge Processing','Administrative discharge after required clearances','dischargeDetail'],['discharge-history','Discharge History','Completed discharge records','dischargeHistory']]],
 ['Billing & Payments','billing',[
  ['billing-overview','Billing Overview','Patient invoices and collections','billing'],['new-invoice','Create Patient Invoice','Authorized services and invoice preview','invoiceForm'],['payment-collection','Collect Payment','Record payment and generate receipt','payment'],['receipts','Receipts & History','Printable payment receipts','receipts'],['ipd-deposits','IPD Deposits','Advance deposit and balance tracking','deposits'],['refund-tracking','Refund Requests','Request and monitor authorized refunds','refunds']]],
 ['Tasks & Handover','tasks',[
  ['task-board','Task Board','Prioritized branch receptionist work','tasks'],['task-details','Task Details','Update assignment and task progress','taskDetail'],['shift-handover','Shift Handover','Pending work and next shift notes','handover'],['handover-history','Handover History','Acknowledgements and audit records','handoverHistory']]],
 ['Reports','reports',[
  ['daily-reports','Daily Operations Reports','Registrations, OPD and IPD activity','reports'],['opd-ipd-reports','OPD & IPD Reports','Visits, queues and admission trends','operationsReport'],['collection-reports','Collections Report','Authorized branch payment summary','collectionsReport']]],
 ['Profile & Settings','profile',[
  ['my-profile','My Profile','Personal and work information','myProfile'],['shift-schedule','Duty Shift & Schedule','Assigned hours and shift changes','shifts'],['account-security','Account Security','Password, MFA and sessions','security'],['preferences','Notification Preferences','Manage notification delivery preferences','preferences']]]
];
export const screens=sections.flatMap(([group,base,entries])=>entries.map(([slug,title,description,kind])=>({slug,title,description,kind,group,base,path:`/receptionist/${base}/${slug}`})));
export const groups=sections.map(([title,base])=>({title,base,items:screens.filter(s=>s.base===base)}));
export const byPath=Object.fromEntries(screens.map(s=>[s.path,s]));
