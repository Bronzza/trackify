# Trackify Constitution
**Version:** 1.0.0 | **Ratified:** 2026-04-01 | **Last Amended:** 2026-04-01

## 1. General Constraints & Rules

### Separation of Concerns
* Each layer (controller, service, repository) has a single responsibility.
* No business logic in controllers. No persistence logic in services.

### Explicit Boundaries
* Components communicate through well-defined interfaces (DTOs, APIs).
* Internal models must not leak outside their boundaries.

### Simplicity Over Complexity
* Prefer simple, readable solutions over over-engineered ones.
* Build only what is needed for current requirements.
* Refactor when complexity grows, not before.

### Test Coverage
* Public methods on the service layer must be covered with unit tests.

### Observability
* System behavior must be traceable via logs and errors.
* Failures must be diagnosable without guesswork.

### Minimalist Architecture (Philosophy)
* **No Over-engineering:** Do not implement features outside the current scope (e.g., no multi-currency support, no complex budgeting tools) unless explicitly requested.

---

## 2. Project-Specific Constraints & Rules (Trackify)

### Statelessness & Authentication
* The backend must remain entirely stateless.
* All protected routes must require a valid JWT in the `Authorization: Bearer` header.
* Users can only CRUD data that belongs to their specific `user_id`. Cross-user data leakage is a critical failure.

### API Contract & Communication
* The API communicates exclusively via JSON.
* **RESTful Standards:** Use standard HTTP verbs (POST for create, GET for read, PUT/PATCH for update, DELETE for removal).
* All error responses must return a consistent structure (e.g., `{ "error": "message" }`) with appropriate HTTP status codes (401 for Unauth, 422 for Validation, etc.).

### Clear Ownership via Organization
* Every expense must belong to an organization.
* Access to data is always scoped by organization.
* No cross-organization data leakage.

### Mobile-First Optimization
* **Payload Minimization:** Keep JSON payloads lean to ensure fast loading on mobile data connections. Avoid sending unnecessary nested objects unless the UI specifically requires them for that view.
* **Efficiency:** Transactions must be returned in paginated lists (defaulting to the "Last 7 Days" or "Last 10 items" logic requested for the UI).

---