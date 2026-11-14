# Create New Branch demo

Route: `/hospital-owner/create-branch`. The fourth sidebar entry uses the existing Hospital Owner layout. One page (`CreateNewBranchPage.jsx`) and its separate CSS use the existing MUI theme. The wizard has exactly 9 + 10 + 1 fields, six boolean facilities, and no additional main form.

Validation lives in `../../schemas/branchRequestSchema.js`; persistence lives in `../../services/branchRequestService.js`; form/navigation behavior lives in `../../hooks/useBranchRequest.js`. React Hook Form, Zod, the Zod resolver, react-hot-toast and Lucide are added dependencies. Existing React Router 7 is retained. MUI and scoped CSS handle presentation; unused Tailwind, Axios and TanStack Query integrations are not added to this local-only workflow.

## Current boundary

The retired demo context and local-storage service test are no longer part of this workflow. The page must use the authenticated Hospital Owner runtime and server-backed onboarding submission before it is treated as production-ready.

## Backend integration gap

The existing `BranchOnboardingCreateRequest` DTO does not match the approved 20 fields: `systemUsersEstimate` is required but absent in this UI, `monthlyVisitsEstimate` is required in the DTO but optional here, `planId` requires a backend UUID, and `branchCategory` / daily-patient estimates are not direct DTO fields. Clinical facilities also require supported backend mapping. These conflicts must be resolved before real integration; no extra fields, endpoints or backend changes were introduced. Branch name, phone, address and city/state length validation follows the existing DTO limits.

Submission only records `Submitted` locally. No approval, site visit, recommendation, payment verification, admin invitation or subscription activation is simulated. Payment verification alone must never activate a subscription; the existing eligible Hospital Admin first-login rule remains untouched.

## Checks

Run from the frontend directory:

```sh
npm run build
```

The removed legacy test command must not be used as evidence of API integration. Add authenticated API tests for submit, authorization, organization isolation, failed-save, and reload persistence before approval.
