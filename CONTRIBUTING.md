# Contributing

Create a topic branch and keep changes focused. Use conventional commit subjects, for example `feat:`, `fix:`, `test:`, `docs:`, or `chore:`.

Before opening a pull request, run the relevant checks:

```powershell
cd backend
mvn test

cd ../frontend
npm run lint
npm test
npm run build
```

PRs should include a clear summary, test results, any required environment/migration notes, and screenshots for user-interface changes. Do not commit `.env` files, credentials, private keys, database dumps, generated build output, or local editor settings.
