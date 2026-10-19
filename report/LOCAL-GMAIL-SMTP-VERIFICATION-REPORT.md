# Local Gmail SMTP verification report

## Configuration applied

- Reused the existing `hms.mail` properties; no credentials are committed.
- Default local SMTP endpoint is `smtp.gmail.com:587`; sender/username default to `vishukankal007@gmail.com`; password is read only from `HMS_MAIL_PASSWORD`.
- Fixed the provider to authenticate explicitly with JavaMail `Transport.connect(host, port, username, password)` and to use STARTTLS correctly on port 587 (no implicit-SSL socket factory).
- Hardened SMTP error redaction so blank credentials are never used as an empty regular expression.
- Development profile enables mail only when `HMS_MAIL_ENABLED=true`, uses HTTP tenant URLs only in `dev`, and has an exact local tenant CORS origin. Production configuration remains environment-only and HTTPS-restricted.
- Added [backend/LOCAL-GMAIL-SMTP-TESTING.md](backend/LOCAL-GMAIL-SMTP-TESTING.md) with non-secret setup and Windows hosts-file instructions.

## Results

| Verification | Result |
|---|---|
| `mvn -q -DskipTests compile` | Passed |
| `mvn -q "-Dtest=HospitalOwnerInvitationServiceTest,NotificationDeliveryServiceTest" test` | Passed |
| TCP connection to `smtp.gmail.com:587` | Reachable |
| `city-care.vishukankal.com` local resolution | Failed: no Windows hosts-file mapping exists on this machine |
| Gmail authentication / sent notification / mailbox receipt | Not attempted: `HMS_MAIL_PASSWORD` is not set in this process |

## Remaining required local actions

Set the Gmail app password as the process-only `HMS_MAIL_PASSWORD`, set `HMS_MAIL_ENABLED=true`, add `127.0.0.1 city-care.vishukankal.com` to the elevated Windows hosts file, then run a disposable-recipient provisioning flow. Treat delivery as successful only after both the durable notification is `SENT` and the disposable mailbox receives and renders the expected invitation.
