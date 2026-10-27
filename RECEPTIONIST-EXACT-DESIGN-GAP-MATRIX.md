# Receptionist Exact Design Gap Matrix

Original V3.1/V1.1 source prompts and approved screenshots are not in this workspace. This is a structural audit against the corrective brief; pixel parity is **NOT VERIFIED**.

| Screen / contract | Classification | Evidence / remaining work |
|---|---|---|
| Receptionist shell, branch identity, global finder | MATCHES APPROVED DESIGN | Existing `ReceptionistLayout` has the required workflow navigation, branch context, notifications, profile, logout, and shared finder. |
| Patient Records columns/KPIs/preview | BOTH UI AND BACKEND MISMATCH | Current directory lacks the approved eight columns, four authoritative KPIs, and preview data contract. |
| Quick / complete registration split | UI MISMATCH | Existing registration is a three-step administrative flow, not the specified 2/4-mode contract. |
| ABHA exception | POLICY BLOCKED | No approved role, exception master, or transition policy is present. |
| Family address/contact copy and audit history | BACKEND MISMATCH | Confirmed links exist; copy confirmation and relationship history are absent. |
| Five-tab patient profile | UI MISMATCH | Existing data sources cover several areas but are not presented as the specified five tabs. |
| Appointment directory | MATCHES APPROVED DESIGN | This correction replaces raw IDs with server-authorized patient/MRN, doctor, department, type, fee and OPD queue/token fields. |
| Appointment print/reprint, timeline, reports/export | BACKEND MISMATCH | No authorized print/audit/timeline/report read contracts found. |
| Check-in to canonical OPD token | MATCHES APPROVED DESIGN | Existing corrected check-in creates/reuses OPD visit and does not gate on payment. |
