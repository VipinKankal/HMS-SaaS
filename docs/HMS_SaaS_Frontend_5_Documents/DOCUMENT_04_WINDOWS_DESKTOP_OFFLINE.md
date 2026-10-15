# 📘 DOCUMENT #4 — COMPLETE WINDOWS DESKTOP APPLICATION, OFFLINE & SYNCHRONIZATION SPECIFICATION

**Project:** HMS SaaS Frontend / Windows Desktop
**Document purpose:** Independent Windows Electron engineering document; Phase 03 and desktop-specific production requirements
**Status:** Proposed engineering specification — implementation not verified
**Backend status:** Existing and complete; integration only
**Scope boundary:** Infrastructure and engineering; UI/UX design deferred

---

## Governing Principles

1. The Java Spring Boot REST backend and PostgreSQL database are **already implemented**; this project plans only frontend and Windows desktop engineering.
2. Existing `/api/v1` OpenAPI contracts, permissions, tenant rules and response schemas are authoritative. Never invent an endpoint or assume an offline-specific API exists.
3. PostgreSQL is the system of record. Electron SQLite is an encrypted, scoped cache and durable outbox for *approved* offline operations.
4. A single React UI and component architecture serves browser and Electron renderer; desktop-specific capabilities are isolated behind a typed-by-contract JavaScript adapter.
5. The frontend does not grant authorization, calculate authoritative financial values, or finalize clinical records independently of the backend.
6. No UI/UX design system, dashboards, visual mockups, or HMS module screens are in scope for these documents. DOCUMENT #6 is explicitly deferred.
7. All status labels in these documents are **planned**, not claims of implementation or successful tests.

## Known Backend Integration Baseline

- Backend: Java Spring Boot modular monolith; PostgreSQL; HTTPS REST at `/api/v1`; OpenAPI/Swagger contract.
- Authentication: `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`; short-lived access tokens and revocable refresh tokens.
- Tenant context: company, organization, branch, user. The server validates every scope and operation.
- Success envelope: `success`, `data`, `message`, `timestamp`, `requestId`.
- Error envelope: `success:false`, `error:{code,message,details}`, `timestamp`, `requestId`.
- Request correlation: `X-Request-Id`. Pagination defaults to 20 and is capped at 100 unless the live contract says otherwise.
- Clinical and financial transactions require server authority; idempotency is relevant for sensitive mutations.

**Contract verification gate:** Before coding, obtain the actual OpenAPI export and compare all names, schemas, headers, security schemes, status codes, pagination semantics, tenant selection, and optimistic-concurrency capabilities. The above is the documented baseline, not a substitute for the exported contract.

---

## 01. Desktop Product Scope

Windows `.exe` application using Electron + shared React renderer. Supports normal online HMS operation and **approved** offline reads/drafts. Desktop-only capabilities: encrypted local SQLite, outbox, sync, OS credential protection, native notifications where approved, packaging and updates. It must not create an independent hospital backend.


## 02. Runtime Architecture

```text
Shared React Renderer (sandboxed)
       | safe window.hmsDesktop API
       v
Preload contextBridge (allowlist + validation)
       | IPC invoke/response
       v
Electron Main (privileged, policy-enforcing)
       +--> OS credential adapter
       +--> encrypted SQLite repository
       +--> durable operation outbox
       +--> sync coordinator -> existing HTTPS Spring Boot API
       +--> updater and logging
```
Network API access from the shared React layer uses existing Axios services; sync ownership must be single-instance to avoid duplicate replay.


## 03. Electron Security Baseline

`nodeIntegration:false`, `contextIsolation:true`, `sandbox:true`, restrictive CSP, no remote module, no arbitrary shell execution, blocked untrusted navigation/new windows, strict permissions, validated external links, and disabled production devtools unless support policy permits. Check Electron security guidance against chosen version.


## 04. Preload / IPC Contract

Proposed narrow calls: `getAppVersion`, `getConnectivityStatus`, `getSyncSummary`, `requestSync`, `getPendingOperations`, `getApprovedOfflineRecord`, `saveApprovedDraft`. Each call must have a schema, authorized caller, rate limit where needed, bounded payload, structured result and audit policy. No `executeSql`, arbitrary path access or generic shell commands.


## 05. Main Process Responsibilities

Create/own windows, enforce navigation/security, initialize encrypted DB, manage native credentials, enforce single-instance behavior, coordinate background sync, perform update lifecycle, handle OS power/network events and crash recovery. Keep long tasks off the renderer thread; consider workers/utility processes where appropriate.


## 06. Desktop Folder Structure

```text
apps/desktop/
  src/main/index.js
  src/main/security/
  src/main/ipc/
  src/main/credentials/
  src/main/database/{connection,migrations,repositories}/
  src/main/offline/{policy,outbox,cache}/
  src/main/sync/{scheduler,processor,conflicts,recovery}/
  src/main/updater/
  src/main/telemetry/
  src/preload/index.js
  src/renderer/main.jsx
  forge.config.js
```
Keep native SQLite binaries and migration assets correctly packaged.


## 07. Database Technology Decision

Choose a maintained SQLite binding and a real at-rest encryption solution (for example, an approved SQLCipher-compatible implementation) only after validating Electron ABI, native module rebuild, Windows packaging, maintenance and licensing. Plain SQLite with encrypted columns alone is not automatically equivalent to whole-database encryption.


## 08. Encryption & Key Lifecycle

Generate unique local DB key material; protect it using Windows OS-backed credential protection or approved enterprise key management. Never embed keys in JS, renderer state, logs or `.env`. Document initialization, rotation, lost-key behavior, secure deletion, backup and recovery. Test that copied DB files cannot be read without the key.


## 09. Local Data Classification

Maintain an explicit offline allowlist per domain/field. Cache only minimum necessary data for authorized staff, organization and branch. Store retention timestamps, ownership and server version. Exclude or tightly restrict high-risk PHI, attachments and bulk exports until approved by security and clinical stakeholders.


## 10. Local Schema

Suggested tables: `schema_migrations`, `cached_entities`, `outbox_operations`, `sync_checkpoints`, `sync_conflicts`, `device_state`, `local_audit_events`. All records include scope identifiers and schema version as applicable. Use transactional migrations, indexes for queue order and scope, and bounded retention.


## 11. Offline Operation Policy

| Operation | Proposed default |
|---|---|
| View previously authorized cached data | Allowed with offline access policy |
| Create local draft | Conditional on domain approval |
| Queue appointment/patient changes | Only with backend idempotency/version support |
| Finalize clinical result | Online only by default |
| Post payment/refund | Online only by default |
| Bed assignment / resource allocation | Online only by default |
| Role/permission/subscription changes | Online only |
| Bulk PHI export | Online and separately authorized |
A draft is visibly `LOCAL_PENDING`, never represented as centrally saved.


## 12. Outbox Record Contract

```text
operationId (UUID)
operationType / entityType / localEntityId
companyId / organizationId / branchId / userId
payload (encrypted at rest)
idempotencyKey
baseServerVersion / dependencies
status / retryCount / nextAttemptAt
createdAt / updatedAt / lastErrorCode
```
Freeze original scope and identity at creation; never silently reassign operations after login or branch switch.


## 13. Atomic Local Write

Validate offline eligibility and payload -> begin SQLite transaction -> save approved local draft/cache -> enqueue outbox operation -> commit. If any step fails, roll back. Do not show success until durable local commit. Distinguish `Saved on this device` from `Synced to server`.


## 14. Sync State Machine

```text
PENDING -> IN_FLIGHT -> ACKNOWLEDGED -> SYNCED
                 |            |
                 v            v
          RETRY_PENDING    RECONCILED
                 |
                 +-> CONFLICT / REJECTED / AUTH_REQUIRED
```
Crash recovery must safely re-evaluate `IN_FLIGHT` using stable idempotency keys and server reconciliation where supported.


## 15. Synchronization Preconditions

Before replay: authenticated authorized identity, valid device/session policy, matching tenant/branch, backend reachability, supported API operation, valid schema version and satisfied dependencies. Revalidate permission on server; if revoked, quarantine pending work and surface safe remediation.


## 16. Sync Algorithm

1. Acquire single sync lease. 2. Check connectivity/session. 3. Read eligible pending operations in dependency order. 4. Mark in-flight transactionally. 5. Send with original idempotency key and version precondition. 6. Parse server response. 7. On confirmed success, map temporary IDs, reconcile local state, checkpoint. 8. On transient error, back off with jitter. 9. On 409/412, quarantine conflict. 10. On 401/403 or permanent validation error, stop or reject according to policy. 11. Release lease and report summary.


## 17. Idempotency & Ambiguous Results

A timeout does not mean failure. Retries of one logical mutation reuse its original key. If backend idempotency or lookup/reconciliation is unavailable, do not enable risky queued mutations. Never claim exactly-once transport; aim for effectively-once business effect with server support.


## 18. Conflict Detection

Prefer backend version/ETag/conditional update support; timestamps alone are insufficient. Conflicts include server changes, deleted records, changed ownership, revoked permission, expired subscription and invalid state transition. Capture minimal metadata without duplicating sensitive record contents in diagnostics.


## 19. Conflict Resolution Policy

No uncontrolled last-write-wins for clinical, billing or audit-sensitive data. Auto-merge only explicitly approved commutative fields. Other conflicts require authorized review, safe discard, or server-side amendment workflow. Maintain traceable resolution events. UI design for conflict center is deferred; its state and actions are specified here.


## 20. Connectivity & Backoff

Differentiate OS network availability from authenticated API availability. States: ONLINE, OFFLINE, DEGRADED, AUTH_REQUIRED, SERVICE_UNAVAILABLE. Use bounded exponential backoff with jitter for transient errors and respect `Retry-After`. Avoid busy loops and sync storms after reconnection.


## 21. Offline Authentication Policy

No unrestricted offline access after token expiry or revocation. Decide whether a bounded offline grace window is allowed through formal risk approval, protected local unlock and cached permission snapshot; otherwise require online authentication. On logout, revoke local access and apply approved data retention/purge policy without destroying unsynced work invisibly.


## 22. Multi-Tenant Isolation

Partition caches/outbox by company, organization, branch and user as required. Switching identity/scope must not expose another scope’s cached PHI. Pending operations remain bound to their original scope; sync requires matching authorization. Test shared Windows workstation scenarios.


## 23. Crash, Power & Corruption Recovery

Use SQLite WAL/transactions as appropriate, integrity checks, migration backups and atomic queue updates. Simulate power loss during enqueue, upload, acknowledgment and update. Preserve unsynced work or clearly surface irrecoverable conditions. Never silently overwrite the database after failed decryption.


## 24. Retention, Purge & Device Loss

Define TTL per data class, secure purge on policy events, device deauthorization, workstation disposal and encrypted backup policy. Ensure cleanup never discards pending mutations without a documented authorized resolution path. Windows shared-machine use requires explicit profile isolation.


## 25. Desktop Observability

Track sanitized startup, DB migration, sync batch ID, queue counts, failure categories, request IDs and app version. Never record clinical payloads, passwords, tokens or keys. Support opt-in diagnostics export with redaction and access control.


## 26. Native Windows Features

Scope notifications, printing, file selection, deep links and protocol registration only when approved. Validate file types/paths, avoid exposing raw PHI in OS notifications, and use controlled print/export authorization. No general native API bridge.


## 27. Packaging & Native Dependencies

Use Electron Forge with approved Windows maker. Rebuild native modules for exact Electron version/architecture; verify SQLite encryption library packaged correctly. Run clean-machine install and packaged smoke tests. Decide x64/ARM64 support explicitly; do not assume both.


## 28. Code Signing & Installer

Production release should sign approved binaries/installers using protected certificate access. Test install, uninstall, repair, upgrade, shortcut behavior and user-data preservation. Define policy for data remaining after uninstall, especially unsynced clinical drafts.


## 29. Desktop Update Strategy

Choose updater compatible with maker/distribution. Verify signed update metadata, integrity and rollback constraints. Do not update during critical sync/DB migration without safe coordination. Migration changes must be forward-compatible or have a documented recovery path. Test offline update interruption.


## 30. Desktop Security Test Matrix

Test renderer cannot access Node/SQLite directly; IPC rejects malformed and cross-scope input; external navigation blocked; DB unreadable without key; tokens not logged; unauthorized cached data unavailable; branch/user switch isolates cache; expired credentials stop replay; signed update verification enforced.


## 31. Offline Failure Test Matrix

Test: offline startup; draft durability; app crash before/after enqueue; timeout after server commit; duplicate replay; 409 conflict; 401 refresh failure; 403 revoked permission; rate limiting; out-of-order dependent operations; low disk space; DB corruption; interrupted migration; reconnect storm; branch switch with pending outbox.


## 32. Backend Capability Gap Register

Verify before enabling offline mutation: idempotency header semantics, optimistic concurrency/versioning, read-after-write reconciliation, stable server IDs, domain-specific offline eligibility, permission refresh, attachment upload support, device revocation. If absent, mark feature **blocked**; backend remains out of this frontend project’s implementation scope.


## 33. Desktop Acceptance Criteria

- [ ] Secure Electron boundaries tested
- [ ] Encrypted DB cannot be opened without key
- [ ] Native SQLite works in packaged `.exe`
- [ ] Scope-isolated cache and outbox verified
- [ ] Draft durability and recovery verified
- [ ] No unauthorized offline action allowed
- [ ] Idempotent retry behavior confirmed against backend
- [ ] Conflict quarantine tested
- [ ] Pending operations survive restart/update
- [ ] Installer and signed update process validated
- [ ] No PHI or secrets in logs
- [ ] All gaps tracked and blocking features disabled


## 34. Final Desktop Architecture Decision

The Windows client is a secure Electron host for the shared React application, with strictly limited native APIs and encrypted, policy-scoped offline capability. The completed Spring Boot backend remains the only authority for permanent HMS state and protected business actions.

---

## Final Acceptance Statement

This document is accepted only after its decisions have been reviewed against the existing backend contract, the specified checks have been executed, and evidence is recorded. Creating folders or passing a local build alone does not constitute completion.
