# API layer

`apiClient.js` uses the shared HMS API client, which attaches the current role session, CSRF token, and handles token refresh. Ward / Room / Bed pricing is connected to `/api/v1/owner/ipd-pricing`; `servicePricingApi.js` still contains provisional paths for the other pricing sections.

The remaining Doctor Management and pricing API contracts must be mapped to existing Spring Boot controllers before wiring them to production data.
