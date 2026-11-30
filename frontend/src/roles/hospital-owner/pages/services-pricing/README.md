# Owner Services & Pricing

The owner workspace includes Doctor Management, a read-only Staff Management directory, and five services-pricing entry pages. Shared workspace chrome and the pricing workflow live in `ServicesPricingLayout.jsx` and `ServicesPricingLayout.css`.

Doctor Management, Staff Management, and the five pricing sections share the route-aware workspace in `ServicesPricingLayout.jsx`. Canonical nested browser paths are declared in `../../routes/index.jsx` and `../../routes/paths.js`; sidebar navigation updates the URL, so direct links and browser history remain consistent.

Ward / Room / Bed Pricing uses the authenticated owner IPD pricing API for branch selection, ward/room/bed catalogs, version history, price previews, and publication. Updates are versioned through the backend preview-and-publish workflow; no local fallback is used if an API request fails.

The other pricing sections and Owner staff profiles still use illustrative local data. Their API endpoint contracts are proposed only and must be mapped to the deployed backend before production use.
