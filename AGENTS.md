# Repository instructions

## Authentication URL configuration is protected

Do not change the password-reset or staff-invitation URL templates in
`backend/src/main/resources/application.yml` or `backend/src/main/resources/application-dev.yml`
without explicit approval from the repository owner.

These URLs are part of the local tenant-routing and email-delivery contract. If a hostname,
protocol, path, or token placeholder must change, first explain the reason, identify every affected
environment, and obtain approval. Preserve the `?token=__TOKEN__` placeholder and verify generated
links end-to-end after an approved change.

Suggested commit message for an approved configuration change:

`config(auth): update reset and invitation URL templates with approval`
