# API & Service Communication Contracts

The repository is a modular Spring Boot API with a React/Vite client. Frontend
communication is primarily synchronous HTTP through shared API wrappers, with
role-specific adapters for clinical and operational screens.

## Service Catalog

| Service | Port | Category | Purpose |
| --- | --- | --- | --- |
| HMS backend | 8080 | API Layer and Business | Spring MVC controllers, role services and persistence |
| HMS frontend | 3039 dev / 4333 test | Client | React routes, forms, tables and API consumers |
| PostgreSQL | configured externally | Infrastructure | Platform and HMS persistence |

## API Endpoints Inventory

| Service/controller family | Methods | Representative paths | Request/response contract |
| --- | --- | --- | --- |
| Auth and session | GET, POST, DELETE | `/api/v1/auth/*`, `/api/v1/me/*` | Auth/session DTOs and profile responses |
| Organizations and branches | GET, POST, PUT, DELETE | `/api/v1/organizations`, `/api/v1/branches` | Organization/branch request and response DTOs |
| Super Admin onboarding | GET, POST | `/api/v1/super-admin/onboarding`, `/api/v1/super-admin/branch-registrations` | Workflow action payloads and onboarding responses |
| Plans and add-ons | GET, POST, PUT, DELETE | `/api/v1/plans`, `/api/v1/add-ons`, `/api/v1/features` | Plan, add-on and feature DTOs |
| Subscriptions | GET, POST | `/api/v1/subscriptions` and lifecycle subpaths | Subscription lifecycle request/response DTOs |
| Invitations | GET, POST | `/api/v1/invitations`, `/api/v1/staff/invitations/*` | Invitation validation and acceptance DTOs |
| Notifications | GET, POST, PATCH | `/api/v1/notifications/*` | Recipient-scoped notification responses and actions |
| Clinical/operations | GET, POST, PUT, PATCH | role-specific `/api/v1/*` families | Branch-scoped clinical and operational DTOs |

## Management & Observability Endpoints

| Service | Endpoint | Custom metrics |
| --- | --- | --- |
| HMS backend | `/actuator/health` | Not established in this static slice |
| HMS backend | `/actuator/*` configured management surface | Requires runtime exposure verification |

## DTOs & Contracts

The backend uses controller request/response DTOs and common API response
wrappers. Java records and DTO classes are present; field-level compatibility,
validation and immutability must be checked against each frontend mutation.

## Communication Patterns

- Frontend-to-backend communication is synchronous HTTP.
- Shared requests use `apiFetch`; role adapters use `roleApiFetch`.
- The backend is a modular monolith with direct in-process service calls; no
  service-discovery or message-broker contract was confirmed in this slice.
- JWT/session authentication and role/tenant/branch authorization are part of
  the backend contract and require negative-test evidence.
- TLS and deployment-level transport configuration were not verified here.

## Service Technology Matrix

| Service | Web | Data access | Discovery | Gateway | Actuator | Cache | Metrics |
| --- | --- | --- | --- | --- | --- | --- | --- |
| HMS backend | Spring MVC | JPA/JDBC | None confirmed | None confirmed | Present | Not verified | Not verified |
| HMS frontend | React/Vite | API client | N/A | N/A | N/A | Query/client state | Not verified |

## Service Communication Sequence

<!-- mermaid-checked: every participant uses `participant Id as "Label"`, no \n in aliases/messages/notes, every alt/opt/loop closed by end, no `:` inside any alias -->
~~~mermaid
sequenceDiagram
    participant Client as "React Client"
    participant Api as "Shared API Client"
    participant Controller as "Spring Controller"
    participant Service as "Domain Service"
    participant Db as "PostgreSQL"

    Client->>Api: GET or mutation request with session token
    Api->>Controller: Authenticated HTTP request
    Controller->>Service: Validate scope and execute workflow
    Service->>Db: Read or write tenant-scoped data
    Db-->>Service: Persisted result
    Service-->>Controller: DTO response
    Controller-->>Api: HTTP status and API payload
    Api-->>Client: Response or actionable error
    alt Authorization or validation failure
        Controller-->>Api: 401, 403 or 400 response
        Api-->>Client: Error state without fake success
    end
~~~

