# HMS SaaS — SUPER_ADMIN Command Center (Modular Static Frontend)

A responsive React 19 + Vite + Tailwind CSS static dashboard using fictional demo data. The **approved dashboard design and existing page behavior have been preserved** while moving pages, shared UI, navigation, and state management into separate modules.

## Run on Windows

```powershell
cd D:\HMS-SaaS\frontend
npm install
npm run dev
```

Open the URL printed by Vite (usually `http://localhost:5173/login`). The demo login form is prefilled; select **Enter Command Center**. It does **not** authenticate against Spring Boot.

**Important:** Back up your current frontend directory before replacing any files. This ZIP is a full standalone `frontend/` project, not a patch to the live GitHub repository. It does not modify your backend or GitHub `main` branch.

## Source architecture

```text
src/
├── App.jsx                        # Router + provider composition only
├── main.jsx                       # Browser entry point
├── app/
│   └── DashboardRouter.jsx        # All 13 page routes
├── config/
│   └── navigation.jsx             # Sidebar navigation and page titles
├── context/
│   └── DemoStore.jsx              # Local demo state, persistence and actions
├── layouts/
│   ├── SuperAdminLayout.jsx       # Protected demo shell, notifications, logout modal
│   ├── Sidebar.jsx                # Responsive/collapsible sidebar
│   └── Header.jsx                 # Top bar, alert bell and profile menu
├── pages/
│   ├── auth/Login.jsx             # Static login screen
│   └── super-admin/               # 13 independent page components
│       ├── Overview.jsx
│       ├── Hospitals.jsx
│       ├── CreateHospital.jsx
│       ├── HospitalDetails.jsx
│       ├── Subscriptions.jsx
│       ├── Storage.jsx
│       ├── Alerts.jsx
│       ├── Backups.jsx
│       ├── UsersAndInvitations.jsx
│       ├── Analytics.jsx
│       ├── Security.jsx
│       ├── Settings.jsx
│       └── Profile.jsx
├── components/                    # 11 reusable UI components + barrel export
├── data/demoData.js               # Fictional hospitals, plans and derived alerts
├── utils/formatters.js            # Currency, date and slug utilities
├── lib/                           # Existing API/session infrastructure (unchanged)
└── index.css                      # Existing approved responsive visual design
```

## What the demo does

- Overview KPIs, storage visualization, subscription distribution and alerts.
- Hospital search and filtering, and FLOW-01/FLOW-02 hospital creation wizard.
- Hospital details, independent branch subscriptions, renewal demo.
- Storage add-on orders that remain pending until **explicitly simulated** payment. These are not real purchases.
- Subscription/storage alert thresholds, notification read state and demo audit activity.
- Backup status marked **unverified**; no real backup or restore integration.
- Invitation drafts; no email is actually sent.
- Profile, settings, demo reset and logout confirmation.
- Responsive sidebar and mobile navigation.

Demo state is persisted in browser `localStorage`; login uses a `sessionStorage` demo flag. This is **not production authentication or tenant security**.

## Verification

```powershell
npm run test:static
npm run build
npm run lint
```

The static Node.js test suite checks demo data invariants, all 13 independent pages, navigation coverage, and local import resolution. Run the full Vite build and ESLint after installing dependencies. This environment could not complete `npm ci` because dependency fetching was unavailable, so **full Vite build, ESLint and browser E2E are not claimed as verified here**.

## Backend integration later

Use the preserved `src/lib/` API infrastructure to integrate actual Spring Boot endpoints. Keep tenant/branch authorization on the backend. Replace `DemoStore` with properly scoped API hooks/services incrementally; do not mistake the demo actions for real payment verification, invitation delivery, storage accounting, backup execution or authentication.

The app uses the approved portal pattern: `https://admin.vishukankal.com/login` for SUPER_ADMIN and `https://{hospital-slug}.vishukankal.com/login` for tenant users, but this static frontend does not configure DNS, TLS or tenant resolution.
