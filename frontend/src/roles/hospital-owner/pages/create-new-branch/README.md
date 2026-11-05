# Create New Branch demo

Route: `/hospital-owner/create-branch`. The fourth sidebar entry uses the existing Hospital Owner layout. One page (`CreateNewBranchPage.jsx`) and its separate CSS use the existing MUI theme. The wizard has exactly 9 + 10 + 1 fields, six boolean facilities, and no additional main form.

Validation lives in `../../schemas/branchRequestSchema.js`; persistence lives in `../../services/branchRequestService.js`; form/navigation behavior lives in `../../hooks/useBranchRequest.js`. React Hook Form, Zod, the Zod resolver, react-hot-toast and Lucide are added dependencies. Existing React Router 7 is retained. MUI and scoped CSS handle presentation; unused Tailwind, Axios and TanStack Query integrations are not added to this local-only workflow.

## Demo boundary

The fixed `demoOwnerContext` in the service is an explicit sample Hospital Owner principal, not authenticated identity. No real auth context exists in this frontend, so authenticated route access cannot be enforced yet. The service rejects non-owner contexts and mismatched organization records, but browser storage is not a production security boundary. Replace this context with authenticated identity and enforce owner authorization on the server before enabling real APIs.

Draft and submitted records share the versioned organization-scoped key `hms-owner-branch-requests:v1:<encoded organization ID>`. Saving preserves unrelated keys, malformed data is left untouched, duplicate submissions for an existing draft ID return the existing request, and resetting the draft preserves submitted requests. Unsaved changes trigger route and browser-unload guards. A reset requires a user-confirmed dialog. Live plan pricing, entitlements and limits are not fabricated.

## Backend integration gap

The existing `BranchOnboardingCreateRequest` DTO does not match the approved 20 fields: `systemUsersEstimate` is required but absent in this UI, `monthlyVisitsEstimate` is required in the DTO but optional here, `planId` requires a backend UUID, and `branchCategory` / daily-patient estimates are not direct DTO fields. Clinical facilities also require supported backend mapping. These conflicts must be resolved before real integration; no extra fields, endpoints or backend changes were introduced. Branch name, phone, address and city/state length validation follows the existing DTO limits.

Submission only records `Submitted` locally. No approval, site visit, recommendation, payment verification, admin invitation or subscription activation is simulated. Payment verification alone must never activate a subscription; the existing eligible Hospital Admin first-login rule remains untouched.

## Checks

Run from the frontend directory:

```sh
node --test --test-isolation=none src/roles/hospital-owner/services/branchRequestService.test.js
npm run build
```

The focused service tests cover field allocation, validation, draft restoration, submitted request persistence, idempotency, reset preservation, role/tenant scoping, stale drafts, malformed records and storage failures. Browser verification covers inline validation, navigation, plan choice, save/reload, confirmation/status, unsaved navigation and mobile overflow.
