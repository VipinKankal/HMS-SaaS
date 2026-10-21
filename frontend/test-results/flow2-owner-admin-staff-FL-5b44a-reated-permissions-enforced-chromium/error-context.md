# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: flow2-owner-admin-staff.spec.js >> FLOW-02: hospital owner, administrator and staff (browser) >> owner accepts, administrator is scoped to a branch, staff is created, permissions enforced
- Location: e2e\flow2-owner-admin-staff.spec.js:51:3

# Error details

```
AggregateError: apiRequestContext.post: connect ECONNREFUSED ::1:8080
connect ECONNREFUSED 127.0.0.1:8080
Call log:
  - → POST http://localhost:8080/api/v1/auth/login
    - user-agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.8078.4 Safari/537.36
    - accept: application/json
    - accept-encoding: gzip,deflate,br
    - content-type: application/json
    - content-length: 67

```