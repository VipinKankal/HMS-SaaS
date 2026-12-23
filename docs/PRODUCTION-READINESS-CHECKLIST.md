# Production readiness checklist

The application fails fast in the `prod` profile when the JWT key, database credentials, or
exact HTTPS CORS origins are missing. Keep real values in the deployment secret manager; do not
commit `.env` files or private keys.

Before deployment:

- [ ] Set `SPRING_PROFILES_ACTIVE=prod`.
- [ ] Mount an unencrypted RSA PKCS#8 private key of at least 2048 bits outside the container.
- [ ] Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` from the secret manager.
- [ ] Set exact HTTPS values for `HMS_SECURITY_CORS_ALLOWED_ORIGINS`.
- [ ] Set `HMS_TENANT_BASE_DOMAIN` to the real tenant base domain (not `hms.com` or an example
      domain), and set matching HTTPS `HMS_TENANT_LOGIN_URL_TEMPLATE` and
      `HMS_INVITATION_ACCEPT_URL_TEMPLATE` values. The `prod` profile has no defaults for these.
- [ ] Configure production SMTP credentials and verify a test invitation email.
- [ ] Keep `HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED=false` after controlled provisioning.
- [ ] Take a PostgreSQL backup and run Flyway migration validation against a staging clone.
- [ ] Verify TLS termination, forwarded headers, DNS, and tenant wildcard certificates.
- [ ] Record the deployed reverse-proxy configuration and verify tenant `/api/*` requests remain on the tenant origin, reach the backend with the tenant host used by `TenantHostResolver`, and return the expected organization from `/api/v1/auth/tenant-context` without a cross-origin redirect.
- [ ] Run `/actuator/health` from the deployment health check.
- [ ] Run login, refresh, logout, invitation, tenant-isolation, and permission smoke tests.
- [ ] Confirm CI is green and retain the exact backend/frontend build artifacts.

The checked-in template is `backend/.env.prod.example`. It contains placeholders only and is
not a production credential store.
