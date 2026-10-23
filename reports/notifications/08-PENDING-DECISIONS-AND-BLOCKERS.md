# Pending Decisions and Blockers

Date: 2026-10-23

## Product / business decisions needed

1. Which successful transitions should create notifications for each role, and which should remain page/task state only?
2. Which concrete user assignments determine recipients for appointments, queues, care team, lab/radiology, billing, refunds, subscription renewals and security events?
3. Which clinical and patient-facing events may be sent, what patient consent applies, and what safe minimal message text is approved?
4. What volume/urgency policy prevents noisy queue, status and shift notifications?
5. Should owner onboarding actions become persisted inbox items, or remain a separately acknowledged workflow? Current localStorage read override is not durable.
6. What server-issued, authorized deep-link contract should notifications carry?
7. What retention/archive period and event deduplication identity should apply? Clear currently hides from this recipient’s active inbox while retaining source and delivery audit rows.

## Technical / environment blockers

- No authenticated browser E2E account and running API/browser session were available in this execution, so live role-by-role click-through, logout/login, multi-device and real-time reconnection were not performed.
- There is no SSE/WebSocket implementation in the current notification module. Current bounded polling (30 seconds), focus refetch and same-browser BroadcastChannel provide eventual synchronization, not immediate cross-device push.
- The notification table lacks dedupe key, priority, archive timestamp and deep-link metadata. Adding them before event semantics are approved risks creating unused or misleading state; no speculative migration was added.
- Backend build artifacts indicate Java 25 is required by the current environment; Java 21 compatibility remains unverified.

## Explicit safety result

No remote repository/GitHub access, Git operation, database reset/drop/truncate/seed, credentials or hardcoded identity values were used. Existing business rules were preserved. Notification-only authorization and read/clear visibility fixes are documented in the defect report.

