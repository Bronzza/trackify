# Research: Expense Tracker API

## Decision Log

### 1. Organization Context Delivery
- **Decision**: `X-Organization-Id` HTTP header on every org-scoped request
- **Rationale**: Explicitly stated in spec assumptions; avoids polluting the JWT with org context, enabling seamless org switching without re-auth (SC-007)
- **Alternatives considered**: Path variable (`/api/orgs/{id}/...`) — rejected because it duplicates org ID across all resource paths and complicates routing; JWT claim — rejected because it would require token reissue on org switch

### 2. JWT Secret Externalization
- **Decision**: Externalize to `app.jwt.secret` property (Base64-encoded 256-bit key); read via `@Value` in `JwtUtil`
- **Rationale**: Current `Keys.secretKeyFor(SignatureAlgorithm.HS256)` generates a new random key on every restart, invalidating all existing tokens
- **Alternatives considered**: Spring Vault / AWS Secrets Manager — out of scope for v1; environment variable only — acceptable but property file with profile override is simpler to configure

### 3. Role-Based Access Enforcement
- **Decision**: `OrganizationSecurityService` helper bean; injected into services/controllers to verify user's role in the current organization before performing sensitive operations
- **Rationale**: Spring `@PreAuthorize` + SpEL can express simple auth checks but poorly handles dynamic org-scoped role lookups; centralizing the check in a service makes it testable and reusable
- **Alternatives considered**: Custom `@OrgRole` annotation + AOP aspect — more elegant but adds complexity; keeping checks in controllers — violates service encapsulation

### 4. Invitation Flow for Non-Registered Users
- **Decision**: Invitations are stored by email + unique UUID token; on registration, the system automatically discovers and presents pending invitations for that email; a separate `POST /api/invitations/{token}/accept` endpoint allows explicit acceptance by token
- **Rationale**: FR-020 requires support for non-registered invitees; decoupling discovery from acceptance allows flexibility
- **Alternatives considered**: Auto-join on registration — rejected because the user should have agency over which orgs they join

### 5. Transfer Transactions
- **Decision**: A transfer creates two `Transaction` rows (TRANSFER_OUT + TRANSFER_IN) linked by a shared `transfer_id` UUID stored in both rows; the `POST /api/transactions/transfer` endpoint creates both atomically in a single `@Transactional` service call
- **Rationale**: FR-024 requires linked pairs; a shared ID enables listing both sides and prevents orphaned halves
- **Alternatives considered**: Single row with to/from account fields — rejected because it breaks the uniform transaction model used by budgets/reports

### 6. Category Deletion Guard
- **Decision**: Service checks for any transactions referencing the category; throws `ConflictException` if found
- **Rationale**: Spec acceptance scenario 3 (User Story 5) requires preventing deletion of in-use categories
- **Alternatives considered**: Cascade delete transactions — dangerous; set category to null — loses historical context

### 7. Budget Current Spending Computation
- **Decision**: `current_spending` on the Budget entity is computed on-read by summing EXPENSE transactions in the budget's category and period using a MyBatis query; not stored as a column
- **Rationale**: Avoids stale data from event-sourced sum; MyBatis is already available for complex queries
- **Alternatives considered**: Storing `current_spending` column updated on every transaction write — adds coupling and consistency risk

### 8. Report Generation
- **Decision**: MyBatis XML mapper (`ReportMapper.xml`) handles aggregation queries; `ReportService` orchestrates period logic and delegates SQL to mapper
- **Rationale**: Aggregation queries (SUM by category, date bucketing) are complex enough to benefit from explicit SQL; MyBatis XML mappers are already the designated tool for this per architecture (CLAUDE.md)
- **Alternatives considered**: JPQL with `@Query` — acceptable for simple sums but less readable for multi-column aggregations

### 9. Pagination
- **Decision**: Spring Data `Pageable` on all list endpoints; default page size 20, max 100; returned as `Page<T>` with `content`, `totalElements`, `totalPages`, `number`
- **Rationale**: Spec assumption requires pagination for all list endpoints returning large datasets (SC-004)

### 10. Recurring Transactions (ScheduledTransaction)
- **Decision**: Supported in v1 as a persistence + API feature, but without background execution
- **Rationale**:
  The system allows users to define recurring transactions (e.g., rent, salary), but does not automatically generate them via scheduler in v1. Generation may be triggered manually or handled in future versions.
- **Alternatives considered**:
    - Full scheduler (Spring @Scheduled / Quartz) — postponed due to infrastructure complexity
    - Ignoring feature entirely — rejected because schema already includes it

### 11. Organization Type (PERSONAL vs SHARED)
- **Decision**: Add `type` enum column (`PERSONAL`, `SHARED`) via V2 migration; personal orgs created on registration set `type = PERSONAL`; FR-018 (non-deletable personal org) enforced by service check against this column
- **Rationale**: The V1 schema does not have an `is_personal` or `type` column on Organization; this must be added to enforce FR-018 and FR-003
- **Trade-off**:
  Incorrect assignment (PERSONAL vs SHARED) may restrict functionality; however, this is mitigated by defaulting to PERSONAL only during registration and SHARED via explicit user action.

### 12. Account Balance Tracking
- **Decision**: `balance` column on Account is updated incrementally on each transaction write/update/delete in `TransactionService`
- **Rationale**: Balance must stay current for display; recomputing from all transactions on every read is expensive
- **Alternatives considered**: Event sourcing / recompute on read — acceptable for correctness but poor performance at scale

### 13. Category Uniqueness per Organization
- **Decision**: Category name must be unique within an organization (organization_id + name)
- **Rationale**:
  Prevents duplicate categories like "Food" and "Food" within the same organization, while allowing different organizations to have their own category sets.
- **Alternatives considered**:
    - Global uniqueness — rejected (organizations are isolated)
    - Allow duplicates — rejected due to UX confusion and reporting ambiguity

### 14. Tag Uniqueness per Organization
- **Decision**: Tag name must be unique within an organization
- **Rationale**:
  Avoid duplicate tags and simplify filtering and UI selection
- **Alternatives considered**:
    - Allow duplicates — rejected due to ambiguity

### 15. Transaction Balance Consistency
- **Decision**: All transaction updates must fully reverse previous balance impact before applying new values
- **Rationale**:
  Prevents drift in account balances when transactions are edited
- **Alternatives considered**:
    - Partial delta updates — error-prone and hard to maintain