# Local Gmail SMTP testing

This applies only to the `dev` profile. Production retains its own environment-only mail configuration and HTTPS origins.

1. Use a disposable recipient and create a Gmail **app password**. Never use or store the Google account password.
2. In the terminal that starts the backend, set process-scoped values. Do not commit a password-bearing `.env` file.

```powershell
$env:SPRING_PROFILES_ACTIVE='dev'
$env:HMS_MAIL_ENABLED='true'
$env:HMS_MAIL_PASSWORD='<Gmail app password>'
$env:HMS_TENANT_BASE_DOMAIN='localhost'
$env:HMS_INVITATION_ACCEPT_URL_TEMPLATE='http://{slug}.localhost:5173/accept-invitation?token=__TOKEN__'
$env:HMS_TENANT_LOGIN_URL_TEMPLATE='http://{slug}.localhost:5173/login'
$env:HMS_SECURITY_CORS_ALLOWED_ORIGINS='http://localhost:5173,http://city-care.localhost:5173'
```

3. Start Vite with `npm run dev -- --host localhost --port 5173`. Tenant hosts use
   `http://<hospital-slug>.localhost:5173`; no hosts-file entry is required. When testing
   another tenant slug, update the exact origin in `HMS_SECURITY_CORS_ALLOWED_ORIGINS`.

4. A provisioning response of `QUEUED` means only that the durable post-commit queue entry exists. Confirm the notification record becomes `SENT` and receive the email before claiming Gmail delivery. Verify its hospital name, hospital URL, and one-time invitation URL; accept it, set a password, then sign in through the tenant host.
