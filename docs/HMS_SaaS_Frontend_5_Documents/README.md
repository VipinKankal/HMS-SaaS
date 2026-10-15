# HMS SaaS — Frontend Infrastructure Documentation Pack

**Five professional English Markdown engineering specifications.** Backend is already complete. This pack plans only the React Web + Electron Windows Desktop frontend and related infrastructure. UI/UX design (DOCUMENT #6) is on hold.

1. `DOCUMENT_01_COMPLETE_FRONTEND_ARCHITECTURE.md` — Master architecture, boundaries and four-phase roadmap.
2. `DOCUMENT_02_PHASE_01_FOUNDATION.md` — Windows toolchain, monorepo, React/Vite/Electron bootstrap.
3. `DOCUMENT_03_PHASE_02_APPLICATION_CORE.md` — Integration with existing Spring Boot API, sessions, RBAC, tenancy, routing, validation.
4. `DOCUMENT_04_WINDOWS_DESKTOP_OFFLINE.md` — Standalone Windows desktop specification: Electron, encryption, offline queue, sync, packaging.
5. `DOCUMENT_05_PHASE_04_PRODUCTION.md` — Tests, CI/CD, security, performance, web/Windows releases.

**Scope note:** DOCUMENT #4 is the dedicated desktop specification and covers Phase 03. It is intentionally separate and comprehensive. No backend implementation or UI design document is included.

**Status:** Proposed specifications; no implementation or verification is claimed. Align each contract with the real backend OpenAPI export before development.
