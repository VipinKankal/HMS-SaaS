# Local Gmail SMTP testing

This applies only to the `dev` profile. Production retains its own environment-only mail configuration and HTTPS origins.

1. Use a disposable recipient and create a Gmail **app password**. Never use or store the Google account password.
2. In the terminal that starts the backend, set process-scoped values. Do not commit a password-bearing `.env` file.

```powershell
$env:SPRING_PROFILES_ACTIVE='dev'
$env:HMS_MAIL_ENABLED='true'
$env:HMS_MAIL_PASSWORD='<Gmail app password>'
$env:HMS_INVITATION_ACCEPT_URL_TEMPLATE='http://city-care.vishukankal.com:5173/accept-invitation?token=__TOKEN__'
$env:HMS_TENANT_LOGIN_URL_TEMPLATE='http://{slug}.vishukankal.com:5173/login'
```

3. From an elevated editor, add the test tenant to the Windows hosts file:

```text
127.0.0.1 city-care.vishukankal.com
```

Windows hosts files do not support wildcards. Add one explicit line per local test slug. Start Vite with `npm run dev -- --host 0.0.0.0`; add the exact corresponding tenant origin to `HMS_SECURITY_CORS_ALLOWED_ORIGINS` when testing a slug other than `city-care`.

4. A provisioning response of `QUEUED` means only that the durable post-commit queue entry exists. Confirm the notification record becomes `SENT` and receive the email before claiming Gmail delivery. Verify its hospital name, hospital URL, and one-time invitation URL; accept it, set a password, then sign in through the tenant host.
