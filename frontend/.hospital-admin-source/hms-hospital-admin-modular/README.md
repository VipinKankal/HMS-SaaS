# HMS SaaS — HOSPITAL_ADMIN Frontend (Modular Demo)

React 18 + Vite 5 + Tailwind CSS 3 + JavaScript. **11 separate page components**, reusable UI, shared in-memory demo state, responsive sidebar.

## Run

```bash
npm install
npm run dev
npm run build
```

This is a **standalone static demo**. No API calls, real email, uploads, JWT session, password reset, secure audit storage, or database persistence occur. Refresh resets demo state. The `staffApi.js` file is an endpoint reference, not a wired HTTP client. The existing Spring Boot backend is **not integrated**. Do not use this demo to administer real staff accounts.

To integrate into `D:\HMS-SaaS\frontend`, first audit that repository's router, authentication, Axios client, TanStack Query, permissions, and styles. Port the feature pages and wire actual API contracts/DTOs. Keep authorization on the server. Avoid overwriting existing app files.
