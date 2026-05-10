# Tasks: Expense Tracker API Backend

**Input**: Design documents from `/specs/004-expense-tracker-api/`  
**Scope**: Phases 1–8 of the implementation plan (Accounts implemented within Phase 6)  
**Prerequisites**: plan.md ✅ · spec.md ✅ · research.md ✅ · data-model.md ✅ · contracts/ ✅

---

## Phase 1: Foundation (Blocking Prerequisites)

**Purpose**: Establish the exception hierarchy, org-context resolution, JWT fix, and entity updates that every subsequent phase depends on. No user story work begins until this phase is complete.

**⚠️ CRITICAL**: All Phase 2+ tasks depend on this phase being complete.

### Group A — can start in parallel immediately

- [x] T001 [P] Create sealed `ApplicationException` class and all subtypes (`ValidationException`, `AuthenticationException`, `AuthorizationException`, `NotFoundException`, `ConflictException`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/exception/ApplicationException.kt`
- [x] T002 [P] Add `app.jwt.secret` (Base64-encoded 256-bit key) to `src/main/resources/application.properties` and update `JwtUtil` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/utils/JwtUtil.kt` to read it via `@Value` instead of generating a random key per startup
- [x] T003 [P] Add `type ENUM('PERSONAL','SHARED') NOT NULL DEFAULT 'SHARED'` column to `Organization` table in `V1__Initial_Schema.sql`
- [x] T004 [P] Create `OrganizationType` enum (`PERSONAL`, `SHARED`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/OrganizationType.kt`

### Group B — depends on Group A

- [x] T005 Create `GlobalExceptionHandler` (`@RestControllerAdvice`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/exception/GlobalExceptionHandler.kt` — maps each `ApplicationException` subtype to its HTTP status code (400/401/403/404/409); returns a unified error response DTO with `status`, `error`, `message`, `timestamp` fields. Also handles `MethodArgumentNotValidException` → 400 for Bean Validation failures. Depends on T001.
- [x] T006 [P] Add `type: OrganizationType` field to `Organization` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Organization.kt` — map to the `type` DB column added in T003. Depends on T003, T004.
- [x] T007 [P] Create `OrganizationSecurityService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationSecurityService.kt` — inject `OrganizationUserMappingRepository`; expose `requireRole(orgId: Long, userId: Long, minRole: OrganizationRole)` that loads the user's membership, compares role rank (OWNER > ADMIN > MEMBER), and throws `AuthorizationException` if insufficient. Depends on T001.
- [x] T008 [P] Create `OrganizationContextHolder` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationContextHolder.kt` — reads `X-Organization-Id` header from the current `HttpServletRequest`; throws `ValidationException` (400) if header is missing; throws `AuthorizationException` (403) if the authenticated user is not a member of that org. Expose `resolve(currentUser: User): Organization`. Depends on T001, T006.

### Group C — depends on Group B

- [x] T009 Refactor `AuthController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/AuthController.kt` — replace all `badRequest().build()` and bare `orElseThrow()` calls with typed exception throws (`ConflictException` for duplicate email, `AuthenticationException` for bad credentials); on successful registration call `organizationService.createOrganizationWithOwner(name, owner, OrganizationType.PERSONAL)` to create the personal workspace; update `RegisterRequestDTO` to remove optional `organizationName` (personal org is always created); update `AuthResponseDTO` to include `personalOrganizationId`. Add Bean Validation annotations (`@NotBlank`, `@Email`, `@Size`) to all auth DTOs. Depends on T001, T005, T006.
- [x] T010 [P] Refactor `OrganizationService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationService.kt` — update `createOrganizationWithOwner` to accept `OrganizationType` parameter and persist it; replace bare `orElseThrow()` calls with `NotFoundException`; update `addUserToOrganization` to throw `NotFoundException` (user/org not found) and `ConflictException` (duplicate membership). Depends on T001, T006.
- [x] T011 [P] Create `UserController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/UserController.kt` — single endpoint `GET /api/users/me` that reads the authenticated `CustomUserDetails` from `SecurityContext` and returns `{ id, email, displayName }`. No service layer needed — directly reads from `CustomUserDetails`. Depends on T005.

**Checkpoint**: Build passes (`./gradlew build`). `POST /api/auth/register` returns `personalOrganizationId`. `GET /api/users/me` returns current user. JWT secret survives app restarts.

---

## Phase 2: Organization & Membership Management

**User Story**: US3 — Organization Management (Priority: P3)  
**Goal**: Full organization lifecycle and member management for shared organizations.

**Independent Test**: Create a shared org → verify creator has OWNER role → list members → invite a second user → verify membership → remove member → verify removal.

### Group A — can start in parallel after Phase 1 completes

- [x] T012 [P] [US3] Add query methods to `OrganizationRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/OrganizationRepository.kt` — add `findByIdAndMembersContaining(id: Long, user: User): Optional<Organization>` (or equivalent JPQL `@Query`) so membership can be checked during org lookup. Also add `existsByNameAndType(name: String, type: OrganizationType): Boolean` for duplicate name validation on SHARED orgs.
- [x] T013 [P] [US3] Add query methods to `OrganizationUserMappingRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/OrganizationUserMappingRepository.kt` — add `findByOrganizationIdAndUserId(orgId: Long, userId: Long): Optional<OrganizationUserMapping>` (for single-member role lookup) and `findByOrganizationId(orgId: Long): List<OrganizationUserMapping>` (for member list).

### Group B — depends on Group A

- [x] T014 [US3] Expand `OrganizationService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationService.kt` — implement the following methods (all must throw typed exceptions):
  - `createSharedOrganization(name: String, owner: User): Organization` — validates name not blank; creates org with `type = SHARED`; creates OWNER mapping; seeds default categories (call `CategoryService.seedDefaultCategories(org, owner)`)
  - `getUserOrganizations(user: User): List<OrganizationWithRole>` — returns all orgs the user belongs to, including their role
  - `getOrganizationById(orgId: Long, currentUser: User): Organization` — throws `NotFoundException` if not found, `AuthorizationException` if user not a member
  - `updateOrganization(orgId: Long, name: String, currentUser: User): Organization` — requires OWNER or ADMIN via `OrganizationSecurityService`; throws `NotFoundException` if not found
  - `getMembers(orgId: Long, currentUser: User): List<OrganizationUserMapping>` — requires membership
  - `removeMember(orgId: Long, targetUserId: Long, currentUser: User)` — requires OWNER or ADMIN; throws `ConflictException` if target is the OWNER
  - `updateMemberRole(orgId: Long, targetUserId: Long, newRole: OrganizationRole, currentUser: User): OrganizationUserMapping` — requires OWNER only
  Depends on T012, T013.

### Group C — depends on Group B

- [x] T015 [US3] Replace/rewrite `OrganizationController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/OrganizationController.kt` — implement all endpoints per contracts/api-endpoints.md using `X-Organization-Id` header (via `OrganizationContextHolder`) for org-scoped endpoints:
  - `POST /api/organizations` — create SHARED org (no `X-Organization-Id` needed)
  - `GET /api/organizations` — list user's orgs (no `X-Organization-Id` needed)
  - `GET /api/organizations/{id}` — get org detail; user must be member (uses path variable, not header)
  - `PUT /api/organizations/current` — update org name; reads org from `X-Organization-Id` header
  - `GET /api/organizations/members` — list members; reads org from `X-Organization-Id` header
  - `DELETE /api/organizations/members/{userId}` — remove member; reads org from `X-Organization-Id` header
  - `PUT /api/organizations/{id}/members/{userId}/role` — update member role
  Add DTOs: `CreateOrganizationRequestDTO` (name, description?), `OrganizationResponseDTO` (id, name, type, role?), `MemberResponseDTO` (userId, displayName, email, role, joinedAt), `UpdateRoleRequestDTO` (role). All request DTOs must have Bean Validation annotations. Depends on T014.
- [x] T016 [US3] Create `CategoryService.seedDefaultCategories(org: Organization, createdBy: User)` stub in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/CategoryService.kt` — creates a predefined set of INCOME and EXPENSE categories for a newly created organization (e.g., INCOME: "Salary", "Freelance", "Investment"; EXPENSE: "Food & Groceries", "Transport", "Housing", "Entertainment", "Healthcare"). This stub will be fully fleshed out in Phase 5 (Categories); for now it must be callable from `OrganizationService` without compilation errors. Requires `Category` entity and `CategoryRepository` to exist — create minimal versions: entity `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Category.kt` mapping to the existing `Category` table, and repository `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/CategoryRepository.kt`. Depends on T014.

**Checkpoint**: Build passes. `POST /api/organizations` creates a shared org with default categories. `GET /api/organizations` lists both PERSONAL and SHARED orgs for the user. `GET /api/organizations/members` (with `X-Organization-Id` header) returns member list. `DELETE /api/organizations/members/{userId}` removes a member. Non-member access to org endpoints returns 403.

---

## Phase 3: Invitation System

**User Story**: US4 — Organization Invitations (Priority: P4)  
**Goal**: Full invite/accept/decline/cancel flow including support for non-registered invitees.

**Independent Test**: OWNER invites `bob@example.com` → verify PENDING invitation created → Bob registers (same email) → response includes pending invitation count → Bob calls `POST /api/invitations/{token}/accept` → Bob appears in org member list → duplicate acceptance returns 409 → expired invitation acceptance returns 400.

### Group A — can start in parallel after Phase 2 completes

- [x] T017 [P] [US4] Create `InvitationStatus` enum (`PENDING`, `ACCEPTED`, `DECLINED`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/InvitationStatus.kt`

### Group B — depends on T017

- [x] T018 [US4] Create `Invitation` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Invitation.kt` — maps to the `OrganizationInvite` DB table (from V1 migration); fields: `id` (Long PK), `organization` (ManyToOne → Organization), `email` (String, not null), `token` (String, UUID, unique), `role` (OrganizationRole), `status` (InvitationStatus, default PENDING), `expiresAt` (LocalDateTime, set to `now + 7 days` at creation), `createdBy` (ManyToOne → User), `createdAt` (LocalDateTime, auto-set, non-updatable). Use `@Column(name = "invite_id")` etc. to match the existing V1 column names. Depends on T017.

### Group C — depends on T018

- [x] T019 [US4] Create `InvitationRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/InvitationRepository.kt` — extend `JpaRepository<Invitation, Long>`; add: `findByToken(token: String): Optional<Invitation>`, `findByOrganizationId(orgId: Long): List<Invitation>`, `existsByOrganizationIdAndEmailAndStatus(orgId: Long, email: String, status: InvitationStatus): Boolean` (duplicate PENDING check), `findByEmailAndStatus(email: String, status: InvitationStatus): List<Invitation>` (discover pending invitations on registration). Depends on T018.

### Group D — depends on T019

- [x] T020 [US4] Create `InvitationService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/InvitationService.kt` — implement all invitation business logic:
  - `inviteUser(orgId, email, role, currentUser)` — requires OWNER or ADMIN via `OrganizationSecurityService`; throws `ConflictException` if PENDING invitation already exists for (org, email) or if email already belongs to an org member; generates UUID token; sets `expiresAt = now + 7 days`; persists `Invitation` with status PENDING
  - `listInvitations(orgId, currentUser)` — requires OWNER or ADMIN
  - `resendInvitation(orgId, invitationId, currentUser)` — requires OWNER or ADMIN; throws `ValidationException` if status ≠ PENDING; resets `expiresAt = now + 7 days`
  - `cancelInvitation(orgId, invitationId, currentUser)` — requires OWNER or ADMIN; throws `ValidationException` if status ≠ PENDING; deletes the invitation record
  - `acceptInvitation(token, currentUser)` — finds invitation by token (`NotFoundException` if not found); validates status == PENDING (`ValidationException` otherwise); validates `expiresAt > now` (`ValidationException` if expired); checks user email matches invitation email (`AuthorizationException` if not); checks not already a member (`ConflictException` if duplicate); creates `OrganizationUserMapping` with specified role; sets status = ACCEPTED
  - `declineInvitation(token, currentUser)` — same validations as accept but sets status = DECLINED without creating membership
  - `discoverPendingInvitations(email)` — returns all PENDING non-expired invitations for a given email (called after user registration)
  Depends on T019.

### Group E — depends on T020

- [x] T021 [US4] Create `InvitationController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/InvitationController.kt` — implement all invitation endpoints per contracts/api-endpoints.md:
  - `POST /api/organizations/{id}/invitations` → `inviteUser`; request DTO: `InviteRequestDTO` (`@NotBlank email`, `@Email email`, `@NotNull role`)
  - `GET /api/organizations/{id}/invitations` → `listInvitations`
  - `POST /api/organizations/{id}/invitations/{invitationId}/resend` → `resendInvitation`
  - `DELETE /api/organizations/{id}/invitations/{invitationId}` → `cancelInvitation`
  - `POST /api/invitations/{token}/accept` → `acceptInvitation` (no `X-Organization-Id` header needed — uses path token only)
  - `POST /api/invitations/{token}/decline` → `declineInvitation` (same — no org header)
  Add response DTO: `InvitationResponseDTO` (invitationId, email, role, status, expiresAt). These token-based endpoints belong under `/api/invitations/**` which must be added to the public permit-all list in `SecurityConfig` — wait, they require the user to be authenticated (they need `currentUser`); update `SecurityConfig` to keep `/api/invitations/**` behind auth but not behind org-header validation. Depends on T020.
- [x] T022 [P] [US4] Update `AuthController` registration flow in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/AuthController.kt` — after creating the user and personal org, call `invitationService.discoverPendingInvitations(email)` and include `pendingInvitations` count (and optionally the invitation token list) in the `AuthResponseDTO` so the client knows to prompt the user to accept pending org invitations. Depends on T020.

**Checkpoint**: Build passes. `POST /api/organizations/{id}/invitations` creates a PENDING invitation. `POST /api/invitations/{token}/accept` adds the user as a member. Duplicate accept returns 409. Expired token acceptance returns 400. `POST /api/auth/register` response includes `pendingInvitations` count.

---

## Phase 5: Categories & Tags

**User Story**: US5 — Categories & Tags (Priority: P5)  
**Goal**: Full category and tag lifecycle within an organization, including hierarchy support, uniqueness enforcement, deletion guards, and auto-seeded default categories.

**Independent Test**: Create org → verify default categories exist → create a custom EXPENSE category "Dining" → create a child category "Fast Food" under "Dining" → create a tag "recurring" → verify `GET /api/categories` returns tree with "Fast Food" nested under "Dining" → attempt to delete "Dining" with no transactions → success → attempt to create duplicate category name → 409.

### Group A — can start in parallel after Phase 2 completes (no Phase 3 or 4 dependency)

- [x] T023 [P] [US5] Create `CategoryType` enum (`INCOME`, `EXPENSE`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/CategoryType.kt`
- [x] T024 [P] [US5] Create `Tag` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Tag.kt` — maps to `Tag` DB table; fields: `id` (Long PK), `organization` (ManyToOne → Organization), `name` (String, max 50, not null), `createdBy` (ManyToOne → User), `createdAt` (LocalDateTime, auto-set, non-updatable). Add `@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["organization_id", "name"])])` to enforce org-scoped name uniqueness at DB level.

### Group B — depends on Group A

- [x] T025 [US5] Expand `Category` entity from T016 minimal stub to full implementation in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Category.kt` — add all missing fields: `type` (CategoryType, not null), `parentCategory` (ManyToOne → Category, nullable, `@JoinColumn(name = "parent_category_id")`), `createdBy` (ManyToOne → User), `updatedBy` (ManyToOne → User), `createdAt` (LocalDateTime, auto-set), `updatedAt` (LocalDateTime, auto-set). Add `@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["organization_id", "name"])])`. Depends on T023.
- [x] T026 [P] [US5] Create `TagRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/TagRepository.kt` — extend `JpaRepository<Tag, Long>`; add: `findByOrganizationId(orgId: Long): List<Tag>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Tag>`, `existsByOrganizationIdAndName(orgId: Long, name: String): Boolean`. Depends on T024.

### Group C — depends on Group B

- [x] T027 [US5] Expand `CategoryRepository` from T016 minimal stub in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/CategoryRepository.kt` — add: `findByOrganizationIdAndParentCategoryIsNull(orgId: Long): List<Category>` (top-level categories), `findByOrganizationId(orgId: Long): List<Category>` (all, for tree building), `findByOrganizationIdAndType(orgId: Long, type: CategoryType): List<Category>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Category>`, `existsByOrganizationIdAndNameAndIdNot(orgId: Long, name: String, id: Long): Boolean` (uniqueness check on update), `existsByOrganizationIdAndName(orgId: Long, name: String): Boolean` (uniqueness check on create). Depends on T025.
- [x] T028 [P] [US5] Create `TagService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/TagService.kt` — implement: `createTag(orgId, name, currentUser)` (validates org membership via `OrganizationContextHolder`; throws `ConflictException` if name already exists in org via `TagRepository.existsByOrganizationIdAndName`; persists tag), `listTags(orgId, currentUser)` (validates membership; returns all tags for org), `deleteTag(orgId, tagId, currentUser)` (validates membership; throws `NotFoundException` if tag not in org; deletes). Depends on T024, T026.

### Group D — depends on Group C

- [x] T029 [US5] Fully implement `CategoryService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/CategoryService.kt` — replace T016 stub with complete implementation:
  - `createCategory(orgId, name, type, parentCategoryId?, currentUser)` — validates membership; throws `ConflictException` if name already exists in org; if `parentCategoryId` provided, verify parent belongs to same org and has same type; persists
  - `listCategories(orgId, type?, currentUser)` — validates membership; loads all categories; builds tree structure in memory (set children list on each parent; return only top-level nodes, each with populated `children` list)
  - `getCategoryById(orgId, id, currentUser)` — validates membership; throws `NotFoundException` if not found
  - `updateCategory(orgId, id, name, parentCategoryId?, currentUser)` — validates membership; throws `ConflictException` on duplicate name (excluding self); if new parent provided, verify it's in same org, same type, and not a descendant (cycle prevention — traverse parent chain upward to check); persists
  - `deleteCategory(orgId, id, currentUser)` — validates membership; deletion guard: log a warning that transaction reference check is deferred to Phase 6 (inject `TransactionRepository` as `@Autowired(required = false)` and skip check if null — this keeps service compilable before Transaction entity exists); throws `NotFoundException` if not found; delete
  - `seedDefaultCategories(org, createdBy)` — fully implement what T016 stubbed: persist INCOME categories ("Salary", "Freelance", "Investment", "Other Income") and EXPENSE categories ("Food & Groceries", "Transport", "Housing", "Entertainment", "Healthcare", "Education", "Other Expense") as top-level categories with null parent
  Depends on T027.
- [x] T030 [P] [US5] Create `TagController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/TagController.kt` — implement `POST /api/tags`, `GET /api/tags`, `DELETE /api/tags/{id}`; all read `X-Organization-Id` via `OrganizationContextHolder`; add DTOs: `CreateTagRequestDTO` (`@NotBlank name`), `TagResponseDTO` (id, name). Depends on T028.

### Group E — depends on Group D

- [x] T031 [US5] Create `CategoryController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/CategoryController.kt` — implement all category endpoints per contracts/api-endpoints.md:
  - `POST /api/categories` — request DTO: `CreateCategoryRequestDTO` (`@NotBlank name`, `@NotNull type: CategoryType`, `parentCategoryId: Long?`)
  - `GET /api/categories` — optional `?type=INCOME|EXPENSE` query param; response returns tree structure
  - `GET /api/categories/{id}`
  - `PUT /api/categories/{id}` — request DTO: `UpdateCategoryRequestDTO` (`name: String?`, `parentCategoryId: Long?`)
  - `DELETE /api/categories/{id}`
  Add response DTO: `CategoryResponseDTO` (id, name, type, parentCategoryId, children: List<CategoryResponseDTO>). All endpoints read org from `X-Organization-Id` header. Depends on T029.

**Checkpoint**: Build passes. `GET /api/categories` on a new org returns the seeded default categories. `POST /api/categories` with duplicate name returns 409. Creating a child category with a different `parentCategoryId` returns it nested in the list response. `DELETE /api/tags/{id}` on a non-existent tag returns 404. `POST /api/tags` with duplicate name in same org returns 409.

---

## Phase 6: Transactions

**User Story**: US2 — Transaction Management (Priority: P2)  
**Goal**: Core financial tracking — Account CRUD (prerequisite), Transaction CRUD with balance-delta logic, transfer pairs, pagination, and dynamic filtering.

**Independent Test**: Create account → record EXPENSE → verify account balance decremented → update transaction amount → verify balance re-adjusted → delete transaction → verify balance restored → create TRANSFER between two accounts → verify both balances updated atomically → filter transactions by category and date range.

### Group A — can start in parallel immediately after Phase 5 checkpoint

- [x] T032 [P] Ensure `V1__Initial_Schema.sql` includes the following columns and indexes: on `Transaction`: `transfer_id VARCHAR(36) NULL` (links TRANSFER_OUT + TRANSFER_IN pair by shared UUID), `organization_id INT NULL REFERENCES Organization(organization_id)` (denormalized shortcut; populated on every insert to enable DB-level composite constraint), `idempotency_key VARCHAR(255) NULL`, `UNIQUE KEY uq_transaction_org_idempotency_key (organization_id, idempotency_key)` (scopes idempotency per org so the same client key can be reused across different organizations); on `Account`: `currency CHAR(3) NOT NULL DEFAULT 'USD'`; performance indexes on `Transaction`: `CREATE INDEX idx_transaction_account_id ON Transaction(account_id)`, `CREATE INDEX idx_transaction_category_id ON Transaction(category_id)`, `CREATE INDEX idx_transaction_date ON Transaction(transaction_date)`, `CREATE INDEX idx_transaction_type ON Transaction(transaction_type)`
- [x] T033 [P] Create `TransactionType` enum (`INCOME`, `EXPENSE`, `TRANSFER_OUT`, `TRANSFER_IN`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/TransactionType.kt`

### Group B — depends on Group A

- [x] T034 [US2] Create `Account` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Account.kt` — maps to `Account` DB table; fields: `id` (Long PK, `@Column(name = "account_id")`), `organization` (ManyToOne → Organization, `@JoinColumn(name = "organization_id")`), `name` (String, max 100, not null), `balance` (BigDecimal, `@Column(name = "balance", precision = 19, scale = 2)`, default `BigDecimal.ZERO` — precision 19 accommodates large sums; scale 2 matches cent-level monetary arithmetic — consistent with single-currency v1 scope), `currency` (String, max 3, not null, `@Column(name = "currency")` — defined in V1__Initial_Schema.sql), `createdBy` (ManyToOne → User, nullable, `@JoinColumn(name = "created_by")`), `updatedBy` (ManyToOne → User, nullable, `@JoinColumn(name = "updated_by")`), `createdAt` (LocalDateTime, `@Column(updatable = false)`, auto-set), `updatedAt` (LocalDateTime, auto-set). Depends on T032.
- [x] T035 [P] [US2] Create `Transaction` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Transaction.kt` — maps to `Transaction` DB table; fields: `id` (Long PK, `@Column(name = "transaction_id")`), `account` (ManyToOne → Account, not null, `@JoinColumn(name = "account_id")`), `type` (TransactionType, `@Column(name = "transaction_type")`, `@Enumerated(EnumType.STRING)`), `amount` (BigDecimal, not null, `@Column(name = "amount", precision = 19, scale = 2)` — scale 2 aligns with Account.balance; both use cent-level precision), `currency` (String, nullable, `@Column(name = "currency_code")`), `category` (ManyToOne → Category, nullable, `@JoinColumn(name = "category_id")` — **must be non-null for INCOME/EXPENSE; must be null for TRANSFER_OUT/TRANSFER_IN** — validated in TransactionService), `transferId` (String, nullable, `@Column(name = "transfer_id")` — shared UUID between TRANSFER_OUT + TRANSFER_IN pair; if non-null, the transaction is part of a linked pair and cannot be updated independently), `organization` (ManyToOne → Organization, nullable, `@JoinColumn(name = "organization_id")` — denormalized from `account.organization`; populated on every create to enable the DB-level composite unique constraint on `(organization_id, idempotency_key)`), `idempotencyKey` (String, nullable, `@Column(name = "idempotency_key")` — client-supplied key for duplicate-request protection; uniqueness enforced by `UNIQUE KEY uq_transaction_org_idempotency_key (organization_id, idempotency_key)` in V4 migration), `transactionDate` (LocalDate, not null, `@Column(name = "transaction_date")`), `description` (String, nullable, max 500), `tags` (`@ManyToMany` via `@JoinTable(name = "TransactionTagMapping", joinColumns = [@JoinColumn(name = "transaction_id")], inverseJoinColumns = [@JoinColumn(name = "tag_id")])`), `isRecurringInstance` (Boolean, default false, `@Column(name = "is_recurring_instance")`), `recurringScheduleId` (Long, nullable, `@Column(name = "recurring_schedule_id")`), `createdBy` (ManyToOne → User, nullable), `updatedBy` (ManyToOne → User, nullable), `createdAt` (LocalDateTime, auto-set, non-updatable), `updatedAt` (LocalDateTime, auto-set). Depends on T033, T034.

### Group C — depends on Group B

- [x] T036 [P] [US2] Create `AccountRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/AccountRepository.kt` — extend `JpaRepository<Account, Long>`; add: `findByOrganizationId(orgId: Long): List<Account>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Account>`, `findByIdAndOrganizationId(id: Long, orgId: Long): Optional<Account>` (org-scoped single-account lookup used by service to replace repeated manual membership + exists checks), `existsByOrganizationIdAndId(orgId: Long, id: Long): Boolean`, `@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("SELECT a FROM Account a WHERE a.id = :id AND a.organization.id = :orgId") findByIdWithLockAndOrgId(@Param("id") id: Long, @Param("orgId") orgId: Long): Optional<Account>` — the org-scoped lock variant is required for all balance mutations; filtering by both `id` and `organization.id` guarantees org isolation even within a locked row (prevents cross-org balance mutations if an id is somehow passed from a different org context). Depends on T034.
- [x] T037 [P] [US2] Create `TransactionRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/TransactionRepository.kt` — extend `JpaRepository<Transaction, Long>` **and** `JpaSpecificationExecutor<Transaction>` (enables dynamic multi-filter queries without custom JPQL); add named query methods: `findByIdAndAccountOrganizationId(id: Long, orgId: Long): Optional<Transaction>`, `existsByAccountId(accountId: Long): Boolean` (account deletion guard), `existsByCategoryId(categoryId: Long): Boolean` (category deletion guard — replaces the T029 `required=false` workaround), `findByOrganizationIdAndIdempotencyKey(orgId: Long, key: String): Optional<Transaction>` (org-scoped idempotency duplicate check — same key in different orgs is allowed), `findByTransferIdAndIdNot(transferId: String, excludeId: Long): Optional<Transaction>` (finds the paired transaction when deleting one side of a transfer). Depends on T035.
- [x] T038 [US2] Update `CategoryService.deleteCategory` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/CategoryService.kt` — fully remove the `@Autowired(required = false)` `TransactionRepository` field and any null-guard around the deletion check (this workaround was added in T029 to keep the service compilable before Transaction existed; it must be completely replaced, not kept alongside); inject `TransactionRepository` via primary constructor (Kotlin constructor injection); update `deleteCategory` to unconditionally call `transactionRepository.existsByCategoryId(id)` — if true, throw `ConflictException("Category is in use by existing transactions")` and abort deletion; verify no null-check or early-return remains that would allow deletion to proceed if TransactionRepository somehow returns null or is unavailable. Depends on T037.

### Group D — depends on Group C

- [x] T039 [US2] Create `AccountService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/AccountService.kt` — implement:
  - `createAccount(orgId, name, initialBalance, currency, currentUser)` — validates org membership via `OrganizationContextHolder`; sets `balance = initialBalance` (default `0` if null); defaults `currency` to `"USD"` if blank; persists Account
  - `listAccounts(orgId, currentUser)` — validates membership; returns all accounts for org via `accountRepository.findByOrganizationId(orgId)`
  - `getAccountById(orgId, id, currentUser)` — validates membership; throws `NotFoundException` if `accountRepository.findByOrganizationIdAndId(orgId, id)` returns empty
  - `updateAccount(orgId, id, name, currentUser)` — requires OWNER or ADMIN via `OrganizationSecurityService`; throws `NotFoundException` if not found; updates name; persists
  - `deleteAccount(orgId, id, currentUser)` — requires OWNER or ADMIN; throws `ConflictException("Account has associated transactions")` if `transactionRepository.existsByAccountId(id)` is true; deletes
  Depends on T036, T037.
- [x] T040 [US2] Create `TransactionService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/TransactionService.kt` — implement all transaction business logic; annotate ALL balance-modifying methods (`createTransaction`, `createTransfer`, `updateTransaction`, `deleteTransaction`) with `@Transactional`; all balance mutations must use `accountRepository.findByIdWithLockAndOrgId(id, orgId)` (org-scoped pessimistic write lock — guarantees org isolation and prevents concurrent balance corruption simultaneously):
  - **Amount pre-processing** (extract as private helper, call at the start of every write method): validate `amount > BigDecimal.ZERO` at service level even if DTO validation passed (`ValidationException("Amount must be positive")`); normalize to scale 2 — `val normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP)` — use `normalizedAmount` for all balance math
  - **Category enforcement rule** (apply consistently across `createTransaction` and `updateTransaction`): for INCOME/EXPENSE — `categoryId` must be non-null; validate category belongs to org via `categoryRepository.findByOrganizationIdAndId(orgId, categoryId)` and throw `NotFoundException("Category not found in organization")` if absent; for TRANSFER_OUT/TRANSFER_IN — `categoryId` must be null, throw `ValidationException("Transfer transactions must not have a category")` if provided
  - **Idempotency check** (apply in `createTransaction` before any other logic): if `idempotencyKey` is non-null, call `transactionRepository.findByOrganizationIdAndIdempotencyKey(orgId, idempotencyKey)`; if present, return existing transaction immediately without creating a new one
  - `createTransaction(orgId, accountId, type, amount, categoryId?, transactionDate, description?, tagIds?, idempotencyKey?, currentUser)` `@Transactional`: apply idempotency check first; load account via `accountRepository.findByIdAndOrganizationId` (`NotFoundException`); apply category enforcement rule; validate all tagIds belong to org (`NotFoundException` for unknown tag); normalize amount; acquire lock via `findByIdWithLockAndOrgId`; set `transaction.currency = account.currency` (currency is never user-supplied — always derived from the account); apply balance delta (INCOME: `+= normalizedAmount`, EXPENSE: `-= normalizedAmount`); set `transaction.organization = account.organization` (for composite idempotency constraint); persist Transaction and updated account
  - `createTransfer(orgId, fromAccountId, toAccountId, amount, transactionDate, description?, currentUser)` `@Transactional`: validate `fromAccountId ≠ toAccountId` (`ValidationException`); load both accounts via `findByIdAndOrganizationId` (`NotFoundException` if either missing); validate `fromAccount.currency == toAccount.currency`, else throw `ValidationException("Cross-currency transfers not supported")`; normalize amount; generate UUID `transferId`; acquire locks on both accounts via `findByIdWithLockAndOrgId`; create TRANSFER_OUT row (fromAccount, `-= normalizedAmount`, `transferId`, `category = null`) and TRANSFER_IN row (toAccount, `+= normalizedAmount`, same `transferId`, `category = null`) — both rows share identical `amount` and `transferId`; set `organization` on both rows; return `Pair<Transaction, Transaction>`
  - `listTransactions(orgId, filters, pageable, currentUser)`: validate membership; build `Specification<Transaction>` from non-null filters (`organization.id = orgId`, plus optional: `account.id`, `category.id`, `tags.id`, `type`, `transactionDate >= startDate`, `transactionDate <= endDate`); return `Page<Transaction>` from `transactionRepository.findAll(spec, pageable)`
  - `getTransactionById(orgId, id, currentUser)`: validate membership; throw `NotFoundException` if not found in org
  - `updateTransaction(orgId, id, updatedFields, currentUser)` `@Transactional`: **if `transaction.transferId != null` → immediately throw `ValidationException("Transfers cannot be updated — delete and recreate instead")`**; validate membership; load existing transaction; normalize new amount if provided; apply category enforcement rule for updated values; reverse previous balance impact via `findByIdWithLockAndOrgId(oldAccount.id, orgId)` (INCOME: `-= oldNormalizedAmount`, EXPENSE: `+= oldNormalizedAmount`); if account changed, load new account via `findByIdAndOrganizationId`, validate currencies match; acquire lock on new account and apply new balance delta; persist
  - `deleteTransaction(orgId, id, currentUser)` `@Transactional`: validate membership; load transaction; if `transferId` is non-null — load paired row via `transactionRepository.findByTransferIdAndIdNot(transferId, id)` (`NotFoundException` if missing — indicates data corruption); acquire org-scoped locks on both accounts via `findByIdWithLockAndOrgId`; reverse both balances (TRANSFER_OUT account `+= amount`, TRANSFER_IN account `-= amount`); delete both rows atomically; if `transferId` is null — acquire lock on account via `findByIdWithLockAndOrgId`; reverse balance delta (INCOME: `-= normalizedAmount`, EXPENSE: `+= normalizedAmount`); delete single row
  Depends on T036, T037, T039; also injects `CategoryRepository` (available from T027) for category org-scope validation and `TagRepository` (available from T026) for tag org-scope validation.

### Group E — depends on Group D

- [x] T041 [P] [US2] Create account DTOs and `AccountController` — create DTOs in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/dto/account/`: `CreateAccountRequestDTO` (`@NotBlank name: String`, `initialBalance: BigDecimal = BigDecimal.ZERO`, `currency: String = "USD"`), `UpdateAccountRequestDTO` (`@NotBlank name: String`), `AccountResponseDTO` (id, name, balance, currency, organizationId); create `AccountController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/AccountController.kt` implementing per contracts/api-endpoints.md: `POST /api/accounts` → 201, `GET /api/accounts` → 200, `GET /api/accounts/{id}` → 200, `PUT /api/accounts/{id}` → 200, `DELETE /api/accounts/{id}` → 204; all endpoints resolve org via `OrganizationContextHolder`. Depends on T039.
- [x] T042 [US2] Create transaction DTOs and `TransactionController` — create DTOs in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/dto/transaction/`: `CreateTransactionRequestDTO` (`@NotNull accountId: Long`, `@NotNull type: TransactionType`, `@Positive @NotNull amount: BigDecimal`, `categoryId: Long?`, `@NotNull transactionDate: LocalDate`, `description: String? (max 500)`, `tagIds: List<Long>?`, `idempotencyKey: String?`), `CreateTransferRequestDTO` (`@NotNull fromAccountId: Long`, `@NotNull toAccountId: Long`, `@Positive @NotNull amount: BigDecimal`, `@NotNull transactionDate: LocalDate`, `description: String?`), `UpdateTransactionRequestDTO` (`amount: BigDecimal?`, `categoryId: Long?`, `transactionDate: LocalDate?`, `description: String?`, `tagIds: List<Long>?`), `TransactionResponseDTO` (id, accountId, type, amount, currency, categoryId, transferId, transactionDate, description, tagIds: List<Long>, isRecurringInstance, createdAt), `TransferResponseDTO` (transferId, `out`: TransactionResponseDTO, `in`: TransactionResponseDTO), `PagedTransactionResponseDTO` (content: List<TransactionResponseDTO>, page, size, totalElements, totalPages); create `TransactionController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/TransactionController.kt` with endpoints: `POST /api/transactions`, `POST /api/transactions/transfer` → 201 with TransferResponseDTO, `GET /api/transactions` (query params: `startDate: LocalDate?`, `endDate: LocalDate?`, `categoryId: Long?`, `tagId: Long?`, `type: TransactionType?`, `accountId: Long?`, `page: Int = 0`, `size: Int = 20`, `sort: String = "transactionDate,desc"`; resolve via Spring MVC `Pageable` argument with `@PageableDefault(size = 20, sort = ["transactionDate"], direction = Sort.Direction.DESC)` — allows clients to override sort field and direction via `?sort=amount,asc` while defaulting to `transactionDate DESC`), `GET /api/transactions/{id}`, `PUT /api/transactions/{id}`, `DELETE /api/transactions/{id}` → 204; all endpoints resolve org via `OrganizationContextHolder`. Depends on T040, T041.

**Checkpoint**: Build passes (`./gradlew build`). `POST /api/accounts` creates account with default balance 0. `POST /api/transactions` with `type=EXPENSE` decrements account balance. `PUT /api/transactions/{id}` with a new amount fully reverses old delta and re-applies new delta — account balance reflects only the updated amount. `DELETE /api/transactions/{id}` restores account balance to pre-transaction value. `POST /api/transactions/transfer` updates both fromAccount and toAccount balances atomically. `GET /api/transactions?categoryId=3&startDate=2026-04-01&endDate=2026-04-30` returns a paginated response with correct `totalElements`. Deleting an account that has transactions returns 409. Deleting a category that has transactions returns 409 (CategoryService deferred guard now active via T038). Attempting to `PUT /api/transactions/{id}` on a transfer transaction returns 400.

### Out of Scope — ScheduledTransaction (FR-023)

The API contract defines 5 endpoints at `/api/scheduled-transactions` (POST, GET, GET/{id}, PUT/{id}, DELETE/{id}) and `research.md` decision #10 confirms recurring transactions are supported in v1 as a "persistence + API feature, but without background execution." However, `ScheduledTransaction` entity, `ScheduleFrequency` enum, `ScheduledTransactionRepository`, `ScheduledTransactionService`, and `ScheduledTransactionController` are **intentionally deferred to a future phase** after Phase 6 is stable. The `Transaction` entity already carries `isRecurringInstance` and `recurringScheduleId` fields (T035) to remain forward-compatible. FR-023 uses MAY (not MUST), so deferral does not violate the spec. When implementing: create `ScheduleFrequency` enum alongside the entity, note that no background scheduler is wired in v1.

### Group F — depends on Group E (test tasks)

- [x] T043 [P] [US2] Write unit tests for `TransactionService` core CRUD in `src/test/kotlin/com/bananaleaf/childcare/trackify/service/TransactionServiceTest.kt` — use `@ExtendWith(MockitoExtension::class)`, mock `AccountRepository`, `TransactionRepository`, `CategoryRepository`, `TagRepository`, `OrganizationContextHolder`; cover: `createTransaction` with type=INCOME verifies `account.balance += amount` and transaction persisted; `createTransaction` with type=EXPENSE verifies `account.balance -= amount`; `updateTransaction` verifies old delta reversed then new delta applied (test: change amount from 100 to 150, verify balance changes by net +50 not +150); `deleteTransaction` verifies balance restored to pre-transaction value; `updateTransaction` with `transferId != null` throws `ValidationException`; `createTransaction` with INCOME and null `categoryId` throws `ValidationException`; `createTransaction` with TRANSFER type and non-null `categoryId` throws `ValidationException`. Depends on T040.
- [x] T044 [P] [US2] Write unit tests for transfer operations in `TransactionServiceTest.kt` — `createTransfer` creates exactly 2 `Transaction` rows (TRANSFER_OUT and TRANSFER_IN) sharing the same non-null `transferId`; `createTransfer` applies `-= amount` to fromAccount balance and `+= amount` to toAccount balance; `deleteTransaction` on a TRANSFER_OUT row loads paired TRANSFER_IN via `findByTransferIdAndIdNot` and deletes both; both accounts' balances are correctly reversed on paired delete; `createTransfer` with `fromAccount.currency != toAccount.currency` throws `ValidationException`. Depends on T040.
- [x] T045 [P] [US2] Write unit tests for idempotency in `TransactionServiceTest.kt` — `createTransaction` with a non-null `idempotencyKey` that already exists in `transactionRepository.findByOrganizationIdAndIdempotencyKey` returns the existing transaction without calling `save`; `createTransaction` with the same `idempotencyKey` in a different org (different `orgId`) creates a new transaction (confirming org-scoped uniqueness); `createTransaction` with `idempotencyKey = null` skips the idempotency check entirely. Depends on T040.
- [x] T046 [US2] Write an integration test for concurrent balance updates in `src/test/kotlin/com/bananaleaf/childcare/trackify/service/TransactionServiceConcurrencyTest.kt` — extend `AbstractIntegrationTest`; set up one account with initial balance `1000.00`; launch 10 concurrent threads each calling `transactionService.createTransaction(... EXPENSE, amount=10.00 ...)`; use `CountDownLatch` to start all threads simultaneously; after all complete, assert `account.balance == 0.00` (no lost updates) — this test verifies the pessimistic write lock in `findByIdWithLockAndOrgId` prevents race conditions. Depends on T040.

---

## Phase 7: Budgets & Goals

**User Story**: US6 — Budget & Goal Management (Priority: P6)
**Goal**: Dynamic budget tracking across multiple categories and manually linked transactions; goal progress computed from linked INCOME transactions only.

**Independent Test**: Create budget with 2 categories → link EXPENSE transaction manually → verify spending computed correctly without double-counting → verify EXPENSE-only enforcement; Create goal → link INCOME transaction → verify progress computed → verify status transitions (ACTIVE → ACHIEVED → EXPIRED).

**Schema note**: All tables (`Budget`, `BudgetCategoryMapping`, `BudgetTransactionMapping`, `Goal`, `GoalTransactionMapping`) must exist in `V1__Initial_Schema.sql`. No new Flyway migration files are needed for this phase.

### Group A — can start in parallel after Phase 6 completes

- [x] T047 [P] Create `BudgetPeriodType` enum (`DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`, `CUSTOM`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/BudgetPeriodType.kt` — values must match the DB enum exactly as defined in V1__Initial_Schema.sql
- [x] T048 [P] Create `GoalStatus` enum (`ACTIVE`, `ACHIEVED`, `EXPIRED`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/GoalStatus.kt`

### Group B — depends on Group A

- [x] T049 [P] Create `Budget` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Budget.kt` — maps to `Budget` DB table; fields: `id` (Long PK, `@Column(name = "budget_id")`), `organization` (ManyToOne → Organization, `@JoinColumn(name = "organization_id")`), `name` (String, max 100, not null), `budgetAmount` (BigDecimal, `@Column(name = "budget_amount", precision = 19, scale = 2)`, not null), `periodType` (BudgetPeriodType, `@Enumerated(EnumType.STRING)`, `@Column(name = "period_type")`), `startDate` (LocalDate, `@Column(name = "start_date")`), `endDate` (LocalDate, `@Column(name = "end_date")`), `createdBy` (ManyToOne → User, nullable), `updatedBy` (ManyToOne → User, nullable), `createdAt` (LocalDateTime, auto-set, non-updatable), `updatedAt` (LocalDateTime, auto-set). **Do NOT add a `currentSpending` field** — spending is always computed dynamically. Depends on T047.
- [x] T050 [P] Create `Goal` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Goal.kt` — maps to `Goal` DB table; fields: `id` (Long PK, `@Column(name = "goal_id")`), `organization` (ManyToOne → Organization, `@JoinColumn(name = "organization_id")`), `name` (String, max 100, not null), `targetAmount` (BigDecimal, `@Column(name = "target_amount", precision = 19, scale = 2)`, not null), `targetDate` (LocalDate, `@Column(name = "target_date")`), `description` (String, nullable, max 500), `createdBy` (ManyToOne → User, nullable), `updatedBy` (ManyToOne → User, nullable), `createdAt` (LocalDateTime, auto-set, non-updatable), `updatedAt` (LocalDateTime, auto-set). **Do NOT add a `currentSavedAmount` field** — progress is always computed dynamically from linked transactions. Depends on T048.
- [x] T051 [P] Create `BudgetCategoryMapping` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/BudgetCategoryMapping.kt` — maps to `BudgetCategoryMapping` DB table; fields: `id` (Long PK), `budget` (ManyToOne → Budget, `@JoinColumn(name = "budget_id")`), `category` (ManyToOne → Category, `@JoinColumn(name = "category_id")`). Add `@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["budget_id", "category_id"])])`. Depends on T049.
- [x] T052 [P] ~~Create `BudgetTransactionMapping` entity~~ — **SUPERSEDED**: manual transaction-budget linking via a mapping table was replaced with a direct `budget_id` FK on `Transaction`. The entity and repository files exist but are orphaned; see T063 for cleanup. Depends on T049.
- [x] T053 [P] ~~Create `GoalTransactionMapping` entity~~ — **SUPERSEDED**: manual transaction-goal linking via a mapping table was replaced with a direct `goal_id` FK on `Transaction`. The entity and repository files exist but are orphaned; see T063 for cleanup. Depends on T050.

### Group C — depends on Group B

- [x] T054 Create `BudgetRepository` and `BudgetCategoryMappingRepository`:
  - `BudgetRepository` at `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/BudgetRepository.kt` — extend `JpaRepository<Budget, Long>`; add: `findByOrganizationId(orgId: Long): List<Budget>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Budget>`, `existsByOrganizationIdAndName(orgId: Long, name: String): Boolean`, `findByOrganizationIdAndIdIn(orgId: Long, ids: List<Long>): List<Budget>` (used by budget report `budgetIds` filter)
  - `BudgetCategoryMappingRepository` at `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/BudgetCategoryMappingRepository.kt` — extend `JpaRepository<BudgetCategoryMapping, Long>`; add: `findByBudgetId(budgetId: Long): List<BudgetCategoryMapping>`, `findByBudgetIdAndCategoryId(budgetId: Long, categoryId: Long): Optional<BudgetCategoryMapping>`, `deleteByBudgetIdAndCategoryId(budgetId: Long, categoryId: Long)`
  Note: `BudgetTransactionMappingRepository` was created but is orphaned — see T063 for removal. Depends on T051.
- [x] T055 Create `GoalRepository`:
  - `GoalRepository` at `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/GoalRepository.kt` — extend `JpaRepository<Goal, Long>`; add: `findByOrganizationId(orgId: Long): List<Goal>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Goal>`, `existsByOrganizationIdAndName(orgId: Long, name: String): Boolean`
  Note: `GoalTransactionMappingRepository` was created but is orphaned — see T063 for removal. Depends on T053.

### Group D — depends on Group C

- [x] T056 Create `BudgetDaoMapper` MyBatis interface and XML:
  - `src/main/kotlin/mybatismappers/BudgetDaoMapper.kt` — top-level package required by `@MapperScan(basePackages = ["mybatismappers"])`; annotate with `@Mapper`; declare `selectBudgetSpending(@Param("budgetId") budgetId: Long, @Param("startDate") startDate: LocalDate, @Param("endDate") endDate: LocalDate): BigDecimal?`
  - `src/main/resources/mybatismappers/BudgetDaoMapper.xml` — implement `selectBudgetSpending` using a UNION of two sources: (1) EXPENSE transactions whose `category_id` is in `BudgetCategoryMapping` for `budget_id = #{budgetId}`, (2) EXPENSE transactions where `budget_id = #{budgetId}` directly (via FK on Transaction); wrap both in a subquery selecting DISTINCT `transaction_id` before summing to guarantee no double-counting; filter by `transaction_date BETWEEN #{startDate} AND #{endDate}`
  Depends on T054.
- [x] T057 Create `BudgetService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/BudgetService.kt` — implement:
  - `createBudget(orgId, name, budgetAmount, periodType, startDate, endDate, categoryIds: List<Long>, currentUser)` — validates org membership; validates `categoryIds` non-empty (`ValidationException`); validates `startDate <= endDate`; throws `ConflictException` if name already exists in org; validates all `categoryIds` belong to org; persists `Budget`; creates `BudgetCategoryMapping` row for each categoryId
  - `listBudgets(orgId, currentUser)` — validates membership; returns all budgets
  - `getBudget(orgId, id, currentUser)` — validates membership; throws `NotFoundException` if not found
  - `updateBudget(orgId, id, name?, budgetAmount?, periodType?, startDate?, endDate?, currentUser)` — requires OWNER or ADMIN; throws `NotFoundException` if not found; throws `ConflictException` on duplicate name (excluding self); updates scalar fields only (category mappings managed via dedicated add/remove endpoints)
  - `deleteBudget(orgId, id, currentUser)` — requires OWNER or ADMIN; deletes budget (DB cascade removes mapping rows)
  - `addCategoryToBudget(orgId, budgetId, categoryId, currentUser)` — validates membership; validates category belongs to org; throws `ConflictException` if mapping already exists; persists `BudgetCategoryMapping`
  - `removeCategoryFromBudget(orgId, budgetId, categoryId, currentUser)` — validates membership; throws `NotFoundException` if mapping does not exist; deletes via `budgetCategoryMappingRepository.deleteByBudgetIdAndCategoryId`
  - `computeCurrentSpending(budgetId: Long, startDate: LocalDate, endDate: LocalDate): BigDecimal` — delegates to `budgetDaoMapper.selectBudgetSpending`; returns `BigDecimal.ZERO` if result is null
  - `toResponse(budget: Budget): BudgetResponseDTO` — calls `computeCurrentSpending` and `getCategoryIds`; encapsulates response assembly so controllers stay thin
  - `findByOrgAndId(orgId: Long, budgetId: Long): Budget` — org-scoped lookup used by `TransactionService` to validate budget existence before assigning `budget_id` FK
  Depends on T054, T056.
- [x] T058 Create `GoalService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/GoalService.kt` — implement:
  - `createGoal(orgId, name, targetAmount, targetDate, currentUser)` — validates org membership; throws `ConflictException` if name already exists in org; persists `Goal`
  - `listGoals(orgId, currentUser)` — validates membership; returns all goals; for each, computes progress and status
  - `getGoal(orgId, id, currentUser)` — validates membership; throws `NotFoundException` if not found; computes progress and status
  - `updateGoal(orgId, id, name?, targetAmount?, targetDate?, currentUser)` — requires OWNER or ADMIN; throws `NotFoundException` if not found; throws `ConflictException` on duplicate name (excluding self); updates fields
  - `deleteGoal(orgId, id, currentUser)` — requires OWNER or ADMIN; deletes goal
  - `computeCurrentSavedAmount(goalId: Long): BigDecimal` — uses JPQL `SUM(t.amount)` on Transaction where `goal.id = goalId` and `type IN (INCOME, TRANSFER_IN)` via `transactionRepository.sumAmountByGoalIdAndTypes`; returns `BigDecimal.ZERO` if null
  - `computeGoalStatus(goal: Goal, savedAmount: BigDecimal): GoalStatus` — pure function; returns `ACHIEVED` if `savedAmount >= goal.targetAmount`; returns `EXPIRED` if `goal.targetDate < LocalDate.now()` and not achieved; returns `ACTIVE` otherwise
  Note: Goal/transaction association is managed via `goalId` field on Transaction create/update — there are no separate link/unlink service methods. Type validation (INCOME/TRANSFER_IN only) is enforced in `TransactionService.resolveGoal`. Depends on T055.

### Group E — depends on Group D

- [x] T059 Create `BudgetController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/BudgetController.kt` — implement budget endpoints; add DTOs in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/dto/budget/`:
  - `POST /api/budgets` → `createBudget` → 201; `CreateBudgetRequestDTO` (`@NotBlank name`, `@NotNull @Positive budgetAmount: BigDecimal`, `periodType: BudgetPeriodType?`, `@NotNull startDate: LocalDate`, `endDate: LocalDate?`, `@NotEmpty categoryIds: List<Long>`)
  - `GET /api/budgets` → `listBudgets`
  - `GET /api/budgets/{id}` → `getBudget`
  - `PUT /api/budgets/{id}` → `updateBudget`; `UpdateBudgetRequestDTO` (all fields optional: `name?`, `budgetAmount?`, `periodType?`, `startDate?`, `endDate?`)
  - `DELETE /api/budgets/{id}` → `deleteBudget` → 204
  - `POST /api/budgets/{id}/categories` → `addCategoryToBudget`; `BudgetCategoryRequestDTO` (`@NotNull categoryId: Long`)
  - `DELETE /api/budgets/{id}/categories/{categoryId}` → `removeCategoryFromBudget` → 204
  Response DTO: `BudgetResponseDTO` (id, name, budgetAmount, periodType, startDate, endDate, currentSpending: BigDecimal, categoryIds: List<Long>). All endpoints read org from `X-Organization-Id` header. Note: budget/transaction assignment is handled via `budgetId` on Transaction create/update — no dedicated link endpoints. Depends on T057.
- [x] T060 Create `GoalController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/GoalController.kt` — implement goal endpoints; add DTOs in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/dto/goal/`:
  - `POST /api/goals` → `createGoal` → 201; `CreateGoalRequestDTO` (`@NotBlank name`, `@NotNull @Positive targetAmount: BigDecimal`, `@NotNull targetDate: LocalDate`)
  - `GET /api/goals` → `listGoals`
  - `GET /api/goals/{id}` → `getGoal`
  - `PUT /api/goals/{id}` → `updateGoal`; `UpdateGoalRequestDTO` (all fields optional: `name?`, `targetAmount?`, `targetDate?`)
  - `DELETE /api/goals/{id}` → `deleteGoal` → 204
  Response DTO: `GoalResponseDTO` (id, name, targetAmount, targetDate, currentSavedAmount: BigDecimal, status: GoalStatus). All endpoints read org from `X-Organization-Id` header. Note: goal/transaction assignment is handled via `goalId` on Transaction create/update — no dedicated link endpoints. Depends on T058.

**Checkpoint**: Build passes. `POST /api/budgets` creates budget with categories. `GET /api/budgets/{id}` returns `currentSpending` computed dynamically — only EXPENSE transactions counted, no double-counting when a transaction matches both a category mapping and a direct `budget_id` assignment. Adding the same category twice returns 409. Creating an EXPENSE transaction with `goalId` set returns 400. Creating an INCOME transaction with `goalId` set returns 201 and `GET /api/goals/{id}` reflects updated `currentSavedAmount` and correct `status`.

### Group F — depends on Group E (test tasks)

- [x] T061 [P] Write unit tests for `BudgetService` in `src/test/kotlin/com/bananaleaf/childcare/trackify/service/BudgetServiceTest.kt` — use `@ExtendWith(MockitoExtension::class)`; mock `BudgetRepository`, `BudgetCategoryMappingRepository`, `BudgetDaoMapper`, `CategoryRepository`, `OrganizationRepository`, `OrganizationUserMappingRepository`; cover: `createBudget` with 2 category IDs creates 2 `BudgetCategoryMapping` rows; `createBudget` with empty `categoryIds` throws `ValidationException`; `createBudget` with duplicate name throws `ConflictException`; `computeCurrentSpending` returns value from `budgetDaoMapper.selectBudgetSpending` (verify correct params passed); `computeCurrentSpending` returns `BigDecimal.ZERO` when mapper returns null; `addCategoryToBudget` with duplicate mapping throws `ConflictException`; `addCategoryToBudget` with category from different org throws `NotFoundException`. Depends on T057.
- [x] T062 [P] Write unit tests for `GoalService` in `src/test/kotlin/com/bananaleaf/childcare/trackify/service/GoalServiceTest.kt` — use `@ExtendWith(MockitoExtension::class)`; mock `GoalRepository`, `TransactionRepository`, `OrganizationUserMappingRepository`; cover: `computeCurrentSavedAmount` returns sum from `transactionRepository.sumAmountByGoalIdAndTypes`; `computeCurrentSavedAmount` returns `BigDecimal.ZERO` when repository returns null; `computeGoalStatus` returns `ACHIEVED` when savedAmount >= targetAmount; `computeGoalStatus` returns `EXPIRED` when targetDate is past and savedAmount < targetAmount; `computeGoalStatus` returns `ACTIVE` when targetDate is future and not achieved; `createGoal` throws `ConflictException` when name already exists in org. Depends on T058.

- [x] T063 Remove orphaned mapping files superseded by direct-FK architecture — delete the following four files which are no longer referenced by any service:
  - `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/BudgetTransactionMapping.kt`
  - `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/BudgetTransactionMappingRepository.kt`
  - `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/GoalTransactionMapping.kt`
  - `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/GoalTransactionMappingRepository.kt`
  Verify no service or test imports any of these before deleting. Depends on T059, T060.

---

## Phase 8: Financial Reports

**User Story**: US7 — Financial Reports (Priority: P7)  
**Goal**: Three reusable reporting endpoints — aggregated summaries, time-series trends, and budget progress — backed by MyBatis queries; all post-processing in the service layer.

**Independent Test**: Seed EXPENSE transactions in 3 categories → `GET /api/reports/aggregated?groupBy=CATEGORY&startDate=...&endDate=...` → verify group amounts match seeded totals and percentages sum to 100 → `GET /api/reports/trend?interval=MONTH&metrics=INCOME,EXPENSE` → verify two series with correct monthly totals and zero-filled months → seed budget + transactions → `GET /api/reports/budgets` → verify `progressPercentage` and `isOverBudget` match manually calculated values.

### Group A — can start in parallel after Phase 7 completes

- [x] T064 [P] Create five report enums in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/`: `GroupByType.kt` (CATEGORY, TYPE, NONE), `TrendInterval.kt` (DAY, WEEK, MONTH), `TrendMetric.kt` (INCOME, EXPENSE, BALANCE), `ComparisonPeriod.kt` (PREVIOUS_PERIOD, PREVIOUS_YEAR, CUSTOM), `ReportTransactionType.kt` (INCOME, EXPENSE, ALL) — do NOT reuse `TransactionType`; reports need an ALL sentinel that the domain enum lacks.

- [x] T065 [P] Create `ReportMapper.kt` in `src/main/kotlin/mybatismappers/` — annotate with `@Mapper`; declare two methods: `selectAggregatedData(@Param("orgId") orgId: Long, @Param("startDate") startDate: LocalDate, @Param("endDate") endDate: LocalDate, @Param("groupBy") groupBy: String, @Param("transactionType") transactionType: String?, @Param("accountIds") accountIds: List<Long>?, @Param("categoryIds") categoryIds: List<Long>?, @Param("tagIds") tagIds: List<Long>?): List<AggregatedDataRow>` — `transactionType` is passed as `String?` at the mapper boundary (caller passes `reportTransactionType.name` or `null` for ALL); `selectTrendSeries(@Param("orgId") orgId: Long, @Param("startDate") startDate: LocalDate, @Param("endDate") endDate: LocalDate, @Param("interval") interval: String, @Param("transactionTypes") transactionTypes: List<String>, @Param("categoryId") categoryId: Long?): List<TrendPointRow>`. Define result row data classes in the same file: `AggregatedDataRow(label: String, groupId: Long?, total: BigDecimal, count: Long)` — the `label` field holds the category name, transaction type string, or "Total" depending on groupBy mode; `TrendPointRow(period: LocalDate, total: BigDecimal)`. Follows the `BudgetDaoMapper` package convention. Depends on T064.

- [x] T066 Create all report DTOs in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/dto/report/`: `DateRangeDTO` (startDate, endDate), `ComparisonValuesDTO` (currentAmount, comparedAmount, deltaAmount, changePercentage: Double?), `ReportDataPointDTO` (label: String, value: BigDecimal, comparisonValue: BigDecimal?, delta: BigDecimal?) — standardized chart-friendly DTO reused by both aggregated and trend responses so frontend chart components render any report type without custom mapping, `AggregatedReportRequestDTO` (`@NotNull startDate/endDate`, `groupBy: GroupByType = CATEGORY`, `transactionType: ReportTransactionType = ALL` — typed enum replacing the previous raw String; validation rejects values outside the enum, `topN: Int? @Min(1) @Max(50)`, `categoryIds: List<Long> = []`, `accountIds: List<Long> = []`, `tagIds: List<Long> = []`, `compareWith: ComparisonPeriod?`, `comparePeriodStart/End: LocalDate?`), `AggregatedGroupDTO` (groupKey: String, groupId: Long?, amount: BigDecimal, percentage: Double, transactionCount: Int, isOther: Boolean, chartPoint: ReportDataPointDTO), `AggregatedReportResponseDTO` (organizationId, dateRange: DateRangeDTO, totalIncome, totalExpenses, netBalance, groups: List<AggregatedGroupDTO>, totalsComparison: ComparisonValuesDTO?), `TrendReportRequestDTO` (`@NotNull startDate/endDate`, `@NotNull interval: TrendInterval`, `@NotEmpty @Size(max=3) metrics: List<TrendMetric>`, `categoryId: Long?`, `compareWith: ComparisonPeriod?`, `comparePeriodStart/End: LocalDate?`), `TrendPointDTO` (date: LocalDate, amount: BigDecimal, chartPoint: ReportDataPointDTO), `TrendSeriesDTO` (metric: TrendMetric, points: List<TrendPointDTO>), `TrendReportResponseDTO` (organizationId, dateRange, interval, series: List<TrendSeriesDTO>, comparisonSeries: List<TrendSeriesDTO>?), `BudgetReportRequestDTO` (`budgetIds: List<Long>?`, `categoryIds: List<Long>?` — both optional; null means no filter applied), `BudgetProgressDTO` (budgetId, budgetName, budgetAmount, spentAmount, remainingAmount, progressPercentage: Double, isOverBudget: Boolean, startDate, endDate?, periodType?), `BudgetReportResponseDTO` (organizationId, budgets: List<BudgetProgressDTO>). Depends on T064.

### Group B — depends on Group A

- [x] T067 Create `ReportMapper.xml` in `src/main/resources/mybatismappers/` with namespace `mybatismappers.ReportMapper`. Implement two query IDs matching the interface method names:
  - `selectAggregatedData` — uses `<choose>/<when>/<otherwise>` on `#{groupBy}` to vary SELECT and GROUP BY: when `groupBy='CATEGORY'` → `SELECT c.name AS label, c.category_id AS groupId, SUM(t.amount) AS total, COUNT(t.transaction_id) AS count FROM Transaction t JOIN Category c ON t.category_id = c.category_id GROUP BY c.category_id, c.name`; when `groupBy='TYPE'` → `SELECT t.transaction_type AS label, NULL AS groupId, SUM(t.amount) AS total, COUNT(*) AS count GROUP BY t.transaction_type`; otherwise (`NONE`) → `SELECT 'Total' AS label, NULL AS groupId, SUM(t.amount) AS total, COUNT(*) AS count`. All branches include: `AND t.organization_id = #{orgId}` (MANDATORY — org isolation enforced at SQL level, not only by service guard), `AND t.transaction_date BETWEEN #{startDate} AND #{endDate}`, `AND t.transaction_type NOT IN ('TRANSFER_OUT', 'TRANSFER_IN')` (always excluded), optional `<if test="transactionType != null">AND t.transaction_type = #{transactionType}</if>`, optional `<foreach>` blocks for accountIds and categoryIds, and tag filtering via EXISTS: `<if test="tagIds != null and tagIds.size() > 0">AND EXISTS (SELECT 1 FROM TransactionTagMapping ttm WHERE ttm.transaction_id = t.transaction_id AND ttm.tag_id IN <foreach collection="tagIds" item="tagId" open="(" separator="," close=")">#{tagId}</foreach>)</if>` — EXISTS prevents row multiplication when a transaction has multiple matching tags.
  - `selectTrendSeries` — use `DATE_FORMAT(t.transaction_date, '%Y-%m-%d')` for DAY, `DATE_FORMAT(t.transaction_date, '%Y-%m-01')` for MONTH, `DATE_FORMAT(t.transaction_date, '%x-%v-1')` for WEEK; GROUP BY period string; include `AND t.organization_id = #{orgId}` (MANDATORY), `AND t.transaction_type NOT IN ('TRANSFER_OUT', 'TRANSFER_IN')` and optional `categoryId` filter; filter by `transactionTypes` list via `<foreach>`.
  All list params use `<if test="... != null and ....size() > 0"><foreach ...></if>` guard to avoid empty-IN errors. Depends on T065.

- [x] T068 [P] Check `V1__Initial_Schema.sql` for composite reporting indexes. If any of `idx_tx_org_date` on `(organization_id, transaction_date)`, `idx_tx_org_cat_date` on `(organization_id, category_id, transaction_date)`, or `idx_tx_org_type_date` on `(organization_id, transaction_type, transaction_date)` are absent, create `src/main/resources/db/migration/V{N}__Add_Reporting_Indexes.sql` with the missing `CREATE INDEX` statements on the `Transaction` table. Skip file creation if all three already exist in V1.

### Group C — depends on Group B

- [x] T069 Create `ReportService.kt` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/ReportService.kt` — inject `reportMapper: ReportMapper`, `budgetRepository: BudgetRepository`, `budgetDaoMapper: BudgetDaoMapper`, `orgUserMappingRepository: OrganizationUserMappingRepository`; private `requireMembership(orgId, user)` throws `AuthorizationException` if not a member. Implement three methods:
  - `getAggregatedReport(orgId, request, currentUser)` — validate `startDate <= endDate`; resolve `transactionType`: if `ReportTransactionType.ALL` pass `null` to mapper (omits type filter), otherwise pass `request.transactionType.name`; call `reportMapper.selectAggregatedData(orgId, startDate, endDate, groupBy.name, resolvedTransactionType, accountIds, categoryIds, tagIds)`; service is solely responsible for topN/"Other" bucketing: sort `AggregatedDataRow` list by total DESC, keep first `topN` rows as named groups, sum all remaining rows into one synthetic `AggregatedGroupDTO(isOther=true, groupKey="Other")`; compute percentages: each group.total / sum-of-all-rows-total × 100 (use pre-topN total, not the filtered list); for `netBalance` always make a second `selectAggregatedData` call with `groupBy="NONE"` to get canonical totals independently of active filters; map each group to `ReportDataPointDTO` for the `chartPoint` field; if `compareWith` set, resolve comparison date range (PREVIOUS_PERIOD: shift back by same duration; PREVIOUS_YEAR: subtract 1 year; CUSTOM: use `comparePeriodStart/End`) and repeat full flow for `totalsComparison`
  - `getTrendReport(orgId, request, currentUser)` — validate 1 ≤ metrics.size ≤ 3 (throw `ValidationException` if violated); for INCOME/EXPENSE metrics call `selectTrendSeries` with matching type list; for BALANCE call twice (INCOME and EXPENSE) and subtract per bucket in-memory; service is solely responsible for zero-filling: generate the complete ordered list of expected buckets between startDate and endDate at the requested interval, then merge with DB results — any bucket absent from DB results becomes `TrendPointDTO(date, BigDecimal.ZERO, chartPoint=ReportDataPointDTO(date.toString(), ZERO, null, null))`; this guarantees chart rendering receives a contiguous series without gaps; if comparison requested, repeat for comparison period as `comparisonSeries`
  - `getBudgetReport(orgId, request: BudgetReportRequestDTO, currentUser)` — load budgets: if `request.budgetIds` is non-empty call `budgetRepository.findByOrganizationIdAndIdIn(orgId, budgetIds)`, else call `budgetRepository.findByOrganizationId(orgId)`; if `request.categoryIds` is non-empty further filter to budgets that have at least one `BudgetCategoryMapping` entry in `categoryIds` (load all mappings for the budget set and exclude budgets with no overlap); for each remaining budget call `budgetDaoMapper.selectBudgetSpending(budget.id!!, budget.startDate, budget.endDate ?: LocalDate.now())`; compute `remainingAmount`, `progressPercentage`, `isOverBudget`
  Depends on T066, T067.

### Group D — depends on Group C

- [x] T070 Create `ReportController.kt` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/ReportController.kt` — annotate `@RestController @RequestMapping("/api/reports")`; inject `reportService: ReportService`, `organizationContextHolder: OrganizationContextHolder`; all three endpoints resolve org via `organizationContextHolder.resolve(httpRequest, user)` and return `ResponseEntity.ok(...)`: `GET /aggregated` binds query params to `AggregatedReportRequestDTO` via `@ModelAttribute @Valid`; `GET /trend` binds to `TrendReportRequestDTO` via `@ModelAttribute @Valid`; `GET /budgets` binds optional query params `budgetIds` (comma-separated Longs) and `categoryIds` (comma-separated Longs) into `BudgetReportRequestDTO` via `@ModelAttribute`. Also update `specs/004-expense-tracker-api/contracts/api-endpoints.md` — replace the existing `/api/reports/summary` stub with the three new endpoints (`GET /api/reports/aggregated`, `GET /api/reports/trend`, `GET /api/reports/budgets`), documenting their query parameters, response shapes, and error codes. Depends on T069.

### Group E — depends on Group D

- [ ] T071 [P] Write unit tests for `ReportService` in `src/test/kotlin/com/bananaleaf/childcare/trackify/service/ReportServiceTest.kt` — mock `ReportMapper`, `BudgetRepository`, `BudgetDaoMapper`, `OrganizationUserMappingRepository`; cover: `getAggregatedReport` with `topN=2` and 4 category rows returns 2 named groups + 1 `isOther=true` group; percentages of all groups sum to 100.0; comparison `deltaAmount` = current netBalance − compared netBalance; `getTrendReport` with BALANCE metric produces points where amount = INCOME − EXPENSE for each bucket; missing bucket produces `TrendPointDTO(date, BigDecimal.ZERO)`; `metrics.size == 4` throws `ValidationException`; `getBudgetReport` where `spentAmount > budgetAmount` sets `isOverBudget=true` and correct `progressPercentage`. Depends on T069.

- [ ] T072 Write integration tests for report endpoints in `src/test/kotlin/com/bananaleaf/childcare/trackify/` — extend `AbstractIntegrationTest`; seed org, account, and transactions (5 EXPENSE in 3 categories, 2 INCOME, across 3 months); assert `GET /api/reports/aggregated?groupBy=CATEGORY&startDate=...&endDate=...` group amounts match seeded values; assert `GET /api/reports/trend?interval=MONTH&metrics=INCOME,EXPENSE` returns two series with zero-filled months; assert `GET /api/reports/budgets` returns correct `progressPercentage` and `isOverBudget`; assert missing `X-Organization-Id` header → 400; non-member org → 403; `compareWith=PREVIOUS_PERIOD` → `totalsComparison` non-null with correct `deltaAmount`; assert SC-007 multi-org switching: same user authenticates once, calls `GET /api/reports/aggregated` with orgId-A (verify org-A data only), then calls same endpoint with orgId-B header (verify org-B data only, no re-authentication required). Depends on T070.

**Checkpoint**: Build passes (`./gradlew build`). `GET /api/reports/aggregated?groupBy=CATEGORY` returns per-category totals with percentages summing to 100. `groupBy=TYPE` returns INCOME and EXPENSE rows. `topN=2` with 4 categories returns 2 named groups + 1 "Other". `GET /api/reports/trend?interval=MONTH&metrics=INCOME,EXPENSE` returns two series with zero-filled gap months. Requesting 4 metrics returns 400. `GET /api/reports/budgets` returns `spentAmount`, `remainingAmount`, `progressPercentage` for each budget. `compareWith=PREVIOUS_PERIOD` returns `totalsComparison` with correct `deltaAmount`. Missing `X-Organization-Id` → 400; non-member org → 403.

---

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1 (Foundation)
  ├── T001, T002, T003, T004  ← parallel, no deps
  ├── T005, T006, T007, T008  ← parallel, depend on Group A
  └── T009, T010, T011        ← parallel, depend on Group B
              ↓
Phase 2 (Organization & Membership — US3)
  ├── T012, T013              ← parallel, depend on Phase 1
  ├── T014                    ← depends on T012, T013
  └── T015, T016              ← depends on T014
              ↓
Phase 3 (Invitations — US4)       Phase 5 (Categories & Tags — US5)
  ├── T017                ←——┐      ├── T023, T024          ← parallel
  ├── T018                   |      ├── T025, T026          ← parallel
  ├── T019                   |      ├── T027, T028          ← parallel
  ├── T020                   |      ├── T029                ← depends on T027
  └── T021, T022         ←—+|      ├── T030                ← depends on T028
                (both depend on Phase 2) └── T031           ← depends on T029
              ↓ (both Phase 3 and Phase 5 must complete)
Phase 6 (Transactions — US2)
  ├── T032, T033              ← parallel, no deps (schema check + enum)
  ├── T034, T035              ← parallel, depend on T032/T033
  ├── T036, T037              ← parallel, depend on T034/T035
  ├── T038                    ← depends on T037 (fix CategoryService guard)
  ├── T039, T040              ← T039 parallel after T036/T037; T040 after T036/T037/T039
  ├── T041, T042              ← T041 parallel after T039; T042 after T040/T041
  └── T043, T044, T045        ← parallel unit tests after T040; T046 depends on T040
              ↓
Phase 7 (Budgets & Goals — US6)
  ├── T047, T048              ← parallel, depend on Phase 6
  ├── T049, T050, T051, T052, T053 ← parallel, depend on T047/T048
  ├── T054, T055              ← parallel, depend on Group B
  ├── T056, T057, T058        ← T056 after T054; T057 after T054/T056; T058 after T055
  ├── T059, T060              ← T059 after T057; T060 after T058
  └── T061, T062              ← parallel unit tests after T057/T058
              ↓
Phase 8 (Reports — US7)
  ├── T064, T065, T066        ← parallel, depend on Phase 7
  ├── T067, T068              ← parallel, depend on Group A
  ├── T069                    ← depends on T066, T067
  ├── T070                    ← depends on T069
  └── T071, T072              ← parallel tests after T070
```

### Task-Level Dependencies

| Task | Depends On | Can Parallelize With |
|------|-----------|---------------------|
| T001 | — | T002, T003, T004 |
| T002 | — | T001, T003, T004 |
| T003 | — | T001, T002, T004 |
| T004 | — | T001, T002, T003 |
| T005 | T001 | T006, T007, T008 |
| T006 | T003, T004 | T007, T008 |
| T007 | T001 | T006, T008 |
| T008 | T001, T006 | T007 |
| T009 | T001, T005, T006 | T010, T011 |
| T010 | T001, T006 | T009, T011 |
| T011 | T005 | T009, T010 |
| T012 | Phase 1 complete | T013 |
| T013 | Phase 1 complete | T012 |
| T014 | T012, T013 | — |
| T015 | T014 | T016 |
| T016 | T014 | T015 |
| T017 | Phase 2 complete | T023, T024 |
| T018 | T017 | T025, T026 |
| T019 | T018 | T027 |
| T020 | T019 | T028 |
| T021 | T020 | T022, T030 |
| T022 | T020 | T021 |
| T023 | Phase 2 complete | T017, T024 |
| T024 | Phase 2 complete | T017, T023 |
| T025 | T023 | T026 |
| T026 | T024 | T025 |
| T027 | T025 | T028 |
| T028 | T024, T026 | T027 |
| T029 | T027 | T030 |
| T030 | T028 | T029 |
| T031 | T029 | — |
| T032 | — | T033 |
| T033 | — | T032 |
| T034 | T032 | T035 |
| T035 | T033, T034 | — |
| T036 | T034 | T037, T038 |
| T037 | T035 | T036, T038 |
| T038 | T037 | — |
| T039 | T036, T037 | — |
| T040 | T036, T037, T039 | — |
| T041 | T039 | — |
| T042 | T040, T041 | — |
| T043 | T040 | T044, T045 |
| T044 | T040 | T043, T045 |
| T045 | T040 | T043, T044 |
| T046 | T040 | — |
| T047 | Phase 6 complete | T048 |
| T048 | Phase 6 complete | T047 |
| T049 | T047 | T050, T051, T052 |
| T050 | T048 | T049, T053 |
| T051 | T049 | T052, T053 |
| T052 | T049 | T051, T053 |
| T053 | T050 | T051, T052 |
| T054 | T051, T052 | T055 |
| T055 | T053 | T054 |
| T056 | T054 | T057 |
| T057 | T054, T056 | T058 |
| T058 | T055 | T057 |
| T059 | T057 | T060 |
| T060 | T058 | T059 |
| T061 | T057 | T062 |
| T062 | T058 | T061 |
| T064 | Phase 7 complete | T065, T066 |
| T065 | T064 | T064, T066 |
| T066 | T064 | T064, T065 |
| T067 | T065 | T068 |
| T068 | T064 | T067 |
| T069 | T066, T067 | — |
| T070 | T069 | — |
| T071 | T069 | T072 |
| T072 | T070 | T071 |

---

## Parallel Execution Examples

### Phase 1 — Group A (launch together)

```
Task T001: Create ApplicationException sealed class hierarchy
Task T002: Externalize JWT secret in JwtUtil + application.properties
Task T003: Add Organization.type column to V1 schema
Task T004: Create OrganizationType enum
```

### Phase 1 — Group B (after Group A)

```
Task T005: Create GlobalExceptionHandler
Task T006: Add type field to Organization entity
Task T007: Create OrganizationSecurityService
Task T008: Create OrganizationContextHolder
```

### Phase 1 — Group C (after Group B)

```
Task T009: Refactor AuthController
Task T010: Refactor OrganizationService
Task T011: Create UserController
```

### Phase 2 — Group A (after Phase 1)

```
Task T012: Add queries to OrganizationRepository
Task T013: Add queries to OrganizationUserMappingRepository
```

### Phase 3 — sequential (after Phase 2)

```
Task T017: Create InvitationStatus enum
  ↓
Task T018: Create Invitation entity
  ↓
Task T019: Create InvitationRepository
  ↓
Task T020: Create InvitationService
  ↓
Task T021: Create InvitationController   ← parallel with T022
Task T022: Update AuthController
```

### Phase 5 — Group A (after Phase 2, parallel with Phase 3)

```
Task T023: Create CategoryType enum
Task T024: Create Tag entity
```

### Phase 5 — Group B (after Group A)

```
Task T025: Expand Category entity (needs T023)
Task T026: Create TagRepository (needs T024)
```

### Phase 5 — Group C and beyond (mostly sequential)

```
Task T027: Expand CategoryRepository (needs T025)
Task T028: Create TagService (needs T024, T026)   ← parallel with T027
  ↓                                                    ↓
Task T029: Fully implement CategoryService        Task T030: Create TagController
  ↓
Task T031: Create CategoryController
```

### Phase 6 — Group A (launch together)

```
Task T032: Verify V1 schema includes transfer_id, currency, idempotency columns
Task T033: Create TransactionType enum
```

### Phase 6 — Group B (after Group A)

```
Task T034: Create Account entity
Task T035: Create Transaction entity   ← parallel with T034
```

### Phase 6 — Group C (after Group B)

```
Task T036: Create AccountRepository (with pessimistic lock query)
Task T037: Create TransactionRepository (with JpaSpecificationExecutor)   ← parallel with T036
Task T038: Fix CategoryService deletion guard (needs T037)
```

### Phase 6 — Group D and E (mostly sequential)

```
Task T039: Create AccountService     ← after T036, T037
Task T040: Create TransactionService ← after T036, T037, T039
  ↓                                      ↓
Task T041: Create AccountController  Task T042: Create TransactionController (needs T040, T041)
```

### Phase 6 — Group F (unit + concurrency tests, after T040)

```
Task T043: TransactionService unit tests (CRUD + validation)   ← parallel
Task T044: TransactionService transfer tests                   ← parallel
Task T045: TransactionService idempotency tests                ← parallel
Task T046: Concurrency integration test (CountDownLatch)       ← after T043/T044 complete
```

### Phase 7 — Group A (launch together after Phase 6)

```
Task T047: Create BudgetPeriodType enum
Task T048: Create GoalStatus enum
```

### Phase 7 — Group B (after Group A, mostly parallel)

```
Task T049: Create Budget entity (no currentSpending field)
Task T050: Create Goal entity (no currentSavedAmount field)   ← parallel with T049
Task T051: Create BudgetCategoryMapping entity                ← after T049
Task T052: Create BudgetTransactionMapping entity             ← after T049, parallel with T051
Task T053: Create GoalTransactionMapping entity               ← after T050
```

### Phase 7 — Group C and beyond (sequential per stream)

```
Budget stream:                           Goal stream:
T054: Budget + mapping repositories      T055: Goal + mapping repositories
  ↓                                        ↓
T056: BudgetMapper (MyBatis + XML)       T058: GoalService
  ↓
T057: BudgetService
  ↓                                        ↓
T059: BudgetController                   T060: GoalController
  ↓                                        ↓
T061: BudgetService unit tests           T062: GoalService unit tests
```

### Phase 8 — Group A (launch together after Phase 7)

```
Task T064: Create report enums (GroupByType, TrendInterval, TrendMetric, ComparisonPeriod)
Task T065: Create ReportMapper.kt interface + result row data classes   ← parallel with T064/T066
Task T066: Create all report DTOs in model/dto/report/                  ← parallel with T064/T065
```

### Phase 8 — Group B and beyond (mostly sequential)

```
T067: ReportMapper.xml (SQL for all 4 queries)   ← after T065
T068: Verify/add reporting indexes migration     ← parallel with T067
  ↓
T069: ReportService (topN, gap-fill, comparison logic in-memory)
  ↓
T070: ReportController (3 GET endpoints)
  ↓
T071: ReportService unit tests   ← parallel with T072
T072: Integration tests          ← parallel with T071
```

---

## Implementation Strategy

### MVP (Phase 1 only)

1. Complete Phase 1 Groups A → B → C
2. **Validate**: Register → login → get `/api/users/me` → confirm JWT survives restart
3. All subsequent phases build on this foundation

### Incremental Delivery

1. Phase 1 complete → foundation ready for all org-scoped features
2. Phase 2 complete → shared org management functional; unblocks Phases 3, 5 (can run in parallel)
3. Phase 3 complete → invitation flow live; Phase 5 complete → category/tag management live
4. Phase 6 complete → core value proposition delivered: users can record, update, and delete financial transactions with live account balance tracking
5. Phase 7 complete → proactive financial management: budgets with dynamic multi-category spending and goals with computed progress
6. Phase 8 complete → reporting layer: aggregated summaries, time-series trends, and budget-progress endpoints with optional period comparison
7. Each phase adds one independently testable capability without breaking previous phases

### Parallel Team Opportunity (Phases 3 and 5)

Once Phase 2 is done, Phases 3 and 5 have **no dependency on each other** and can be built in parallel:

```
Phase 2 complete
    ├── Developer A: Phase 3 (T017 → T018 → T019 → T020 → T021/T022)
    └── Developer B: Phase 5 (T023/T024 → T025/T026 → T027/T028 → T029 → T030 → T031)
```


### Phase 6 Internal Parallelism

Within Phase 6, Groups A, B, and C offer meaningful parallelism:

```
Phase 5 + Phase 3 complete
    ↓
T032 (schema check) ── T033 (enum)                ← Group A, launch together
    ↓
T034 (Account entity) ── T035 (Transaction entity) ← Group B, parallel
    ↓
T036 (AccountRepository) ── T037 (TransactionRepository) ← Group C, parallel
                         └── T038 (Fix CategoryService)  ← sequential after T037
    ↓
T039 (AccountService)                              ← Group D start
    ↓
T040 (TransactionService)                          ← Group D end (heaviest task)
    ↓
T041 (AccountController) ── T042 (TransactionController) ← Group E, T041 parallel
```

---

## Notes

- `[P]` marks tasks that operate on different files and can run in parallel
- `[US3]` maps to User Story 3, `[US4]` to User Story 4, `[US5]` to User Story 5, `[US2]` to User Story 2, `[US6]` to User Story 6, `[US7]` to User Story 7 (priorities from spec.md)
- The `CategoryService` stub in T016 is intentionally minimal — T029 replaces it with the full implementation
- T029's deletion guard uses `@Autowired(required = false)` on `TransactionRepository` — this means the guard is safely skipped until Phase 6 creates the entity; T038 replaces this with a proper required injection
- Phase 3 and Phase 5 have no inter-dependency and can run in parallel after Phase 2
- All request DTOs must use `@NotBlank`, `@NotNull`, `@Positive`, `@Email` as appropriate; controllers must annotate params with `@Valid` to trigger `GlobalExceptionHandler`'s validation error mapping
- **All schema is defined in `V1__Initial_Schema.sql`** — Flyway migrations have been collapsed into a single file. Do NOT create new migration files (V2, V3, etc.) for any remaining phases. All Budget, Goal, and mapping tables must exist in V1.
- The `Invitation` entity maps to the `OrganizationInvite` table (V1 name) — verify column names match before persisting
- All balance mutations in `TransactionService` must acquire a pessimistic write lock via `accountRepository.findByIdWithLockAndOrgId(id, orgId)` to prevent concurrent balance corruption (SC-006); the org filter in the lock query also enforces org isolation at the row-lock level
- `updateTransaction` must fully reverse the previous balance impact before applying new values — this covers amount changes, type changes, and account changes in a single atomic operation
- `createTransfer` creates TRANSFER_OUT + TRANSFER_IN as two separate `Transaction` rows sharing the same UUID `transferId`; both rows are persisted in a single `@Transactional` call
- `TransactionRepository` extends `JpaSpecificationExecutor<Transaction>` to enable dynamic multi-filter queries without custom JPQL per filter combination
- All monetary values (Account.balance, Transaction.amount) use `BigDecimal` with `precision = 19, scale = 2` in JPA mappings — scale 2 aligns with cent-level monetary arithmetic in single-currency v1; all service-layer balance deltas normalize amounts to scale 2 with `RoundingMode.HALF_UP` before application
- Cross-currency transfers are not supported in v1 — `createTransfer` validates `fromAccount.currency == toAccount.currency` and throws `ValidationException("Cross-currency transfers not supported")` if they differ
- Idempotency is scoped per organization: the same `idempotencyKey` value may be reused in different orgs — enforced via `UNIQUE(organization_id, idempotency_key)` at the DB level; `Transaction.organization` is a denormalized FK populated on every insert to enable this constraint
- Transfer transactions (`transferId != null`) are immutable: `updateTransaction` throws `ValidationException("Transfers cannot be updated")` immediately; to correct a transfer, delete both sides (which happens atomically) and recreate
- INCOME/EXPENSE transactions must have a non-null `categoryId` that belongs to the same organization; TRANSFER_OUT/TRANSFER_IN must have `categoryId = null` — both rules are centralized in a private category enforcement helper in `TransactionService` and called from both `createTransaction` and `updateTransaction`
- All four balance-modifying methods use `accountRepository.findByIdWithLockAndOrgId(id, orgId)` — the org filter in the lock query is a defense-in-depth measure that prevents a compromised `orgId` from locking and mutating an account in a different organization
- **Budget `currentSpending` is NEVER stored** — it is always computed dynamically by `BudgetMapper.selectBudgetSpending`; the MyBatis query uses a DISTINCT subquery (UNION of category-mapped and manually-mapped transactions) to guarantee no double-counting even when a transaction matches both mappings
- **Goal `currentSavedAmount` is NEVER stored** — it is always computed by summing the `amount` of all transactions linked via `GoalTransactionMapping`; only INCOME and TRANSFER_IN transactions may be linked; `GoalService.linkTransactionToGoal` enforces this with a `ValidationException`
- `GoalService.computeGoalStatus` is pure (no DB call) — it takes `goal` and `savedAmount` as parameters and returns `ACHIEVED`, `EXPIRED`, or `ACTIVE` based on comparison to `targetAmount` and `LocalDate.now()`; this makes it trivially unit-testable
- Budget category mappings and transaction mappings have DB-level unique constraints (`@Table(uniqueConstraints)` on the entity) — service-layer `ConflictException` is a user-friendly guard, the DB constraint is the safety net
- `BudgetMapper.xml` is the only place the double-counting prevention logic lives — if the SQL changes, unit tests for `BudgetService` should mock the mapper; an integration test (optional) should verify the SQL directly against a test DB
