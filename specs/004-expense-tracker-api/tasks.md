# Tasks: Expense Tracker API Backend

**Input**: Design documents from `/specs/004-expense-tracker-api/`  
**Scope**: Phases 1, 2, 3, and 5 of the implementation plan  
**Prerequisites**: plan.md ✅ · spec.md ✅ · research.md ✅ · data-model.md ✅ · contracts/ ✅

---

## Phase 1: Foundation (Blocking Prerequisites)

**Purpose**: Establish the exception hierarchy, org-context resolution, JWT fix, and entity updates that every subsequent phase depends on. No user story work begins until this phase is complete.

**⚠️ CRITICAL**: All Phase 2+ tasks depend on this phase being complete.

### Group A — can start in parallel immediately

- [ ] T001 [P] Create sealed `ApplicationException` class and all subtypes (`ValidationException`, `AuthenticationException`, `AuthorizationException`, `NotFoundException`, `ConflictException`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/exception/ApplicationException.kt`
- [ ] T002 [P] Add `app.jwt.secret` (Base64-encoded 256-bit key) to `src/main/resources/application.properties` and update `JwtUtil` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/utils/JwtUtil.kt` to read it via `@Value` instead of generating a random key per startup
- [ ] T003 [P] Create Flyway migration `src/main/resources/db/migration/V2__Add_Organization_Type.sql` — adds `type ENUM('PERSONAL','SHARED') NOT NULL DEFAULT 'SHARED'` column to `Organization` table
- [ ] T004 [P] Create `OrganizationType` enum (`PERSONAL`, `SHARED`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/OrganizationType.kt`

### Group B — depends on Group A

- [ ] T005 Create `GlobalExceptionHandler` (`@RestControllerAdvice`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/exception/GlobalExceptionHandler.kt` — maps each `ApplicationException` subtype to its HTTP status code (400/401/403/404/409); returns a unified error response DTO with `status`, `error`, `message`, `timestamp` fields. Also handles `MethodArgumentNotValidException` → 400 for Bean Validation failures. Depends on T001.
- [ ] T006 [P] Add `type: OrganizationType` field to `Organization` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Organization.kt` — map to the `type` DB column added in T003. Depends on T003, T004.
- [ ] T007 [P] Create `OrganizationSecurityService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationSecurityService.kt` — inject `OrganizationUserMappingRepository`; expose `requireRole(orgId: Long, userId: Long, minRole: OrganizationRole)` that loads the user's membership, compares role rank (OWNER > ADMIN > MEMBER), and throws `AuthorizationException` if insufficient. Depends on T001.
- [ ] T008 [P] Create `OrganizationContextHolder` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationContextHolder.kt` — reads `X-Organization-Id` header from the current `HttpServletRequest`; throws `ValidationException` (400) if header is missing; throws `AuthorizationException` (403) if the authenticated user is not a member of that org. Expose `resolve(currentUser: User): Organization`. Depends on T001, T006.

### Group C — depends on Group B

- [ ] T009 Refactor `AuthController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/AuthController.kt` — replace all `badRequest().build()` and bare `orElseThrow()` calls with typed exception throws (`ConflictException` for duplicate email, `AuthenticationException` for bad credentials); on successful registration call `organizationService.createOrganizationWithOwner(name, owner, OrganizationType.PERSONAL)` to create the personal workspace; update `RegisterRequestDTO` to remove optional `organizationName` (personal org is always created); update `AuthResponseDTO` to include `personalOrganizationId`. Add Bean Validation annotations (`@NotBlank`, `@Email`, `@Size`) to all auth DTOs. Depends on T001, T005, T006.
- [ ] T010 [P] Refactor `OrganizationService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationService.kt` — update `createOrganizationWithOwner` to accept `OrganizationType` parameter and persist it; replace bare `orElseThrow()` calls with `NotFoundException`; update `addUserToOrganization` to throw `NotFoundException` (user/org not found) and `ConflictException` (duplicate membership). Depends on T001, T006.
- [ ] T011 [P] Create `UserController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/UserController.kt` — single endpoint `GET /api/users/me` that reads the authenticated `CustomUserDetails` from `SecurityContext` and returns `{ id, email, displayName }`. No service layer needed — directly reads from `CustomUserDetails`. Depends on T005.

**Checkpoint**: Build passes (`./gradlew build`). Flyway V2 applies cleanly. `POST /api/auth/register` returns `personalOrganizationId`. `GET /api/users/me` returns current user. JWT secret survives app restarts.

---

## Phase 2: Organization & Membership Management

**User Story**: US3 — Organization Management (Priority: P3)  
**Goal**: Full organization lifecycle and member management for shared organizations.

**Independent Test**: Create a shared org → verify creator has OWNER role → list members → invite a second user → verify membership → remove member → verify removal.

### Group A — can start in parallel after Phase 1 completes

- [ ] T012 [P] [US3] Add query methods to `OrganizationRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/OrganizationRepository.kt` — add `findByIdAndMembersContaining(id: Long, user: User): Optional<Organization>` (or equivalent JPQL `@Query`) so membership can be checked during org lookup. Also add `existsByNameAndType(name: String, type: OrganizationType): Boolean` for duplicate name validation on SHARED orgs.
- [ ] T013 [P] [US3] Add query methods to `OrganizationUserMappingRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/OrganizationUserMappingRepository.kt` — add `findByOrganizationIdAndUserId(orgId: Long, userId: Long): Optional<OrganizationUserMapping>` (for single-member role lookup) and `findByOrganizationId(orgId: Long): List<OrganizationUserMapping>` (for member list).

### Group B — depends on Group A

- [ ] T014 [US3] Expand `OrganizationService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/OrganizationService.kt` — implement the following methods (all must throw typed exceptions):
  - `createSharedOrganization(name: String, owner: User): Organization` — validates name not blank; creates org with `type = SHARED`; creates OWNER mapping; seeds default categories (call `CategoryService.seedDefaultCategories(org, owner)`)
  - `getUserOrganizations(user: User): List<OrganizationWithRole>` — returns all orgs the user belongs to, including their role
  - `getOrganizationById(orgId: Long, currentUser: User): Organization` — throws `NotFoundException` if not found, `AuthorizationException` if user not a member
  - `updateOrganization(orgId: Long, name: String, currentUser: User): Organization` — requires OWNER or ADMIN via `OrganizationSecurityService`; throws `NotFoundException` if not found
  - `getMembers(orgId: Long, currentUser: User): List<OrganizationUserMapping>` — requires membership
  - `removeMember(orgId: Long, targetUserId: Long, currentUser: User)` — requires OWNER or ADMIN; throws `ConflictException` if target is the OWNER
  - `updateMemberRole(orgId: Long, targetUserId: Long, newRole: OrganizationRole, currentUser: User): OrganizationUserMapping` — requires OWNER only
  Depends on T012, T013.

### Group C — depends on Group B

- [ ] T015 [US3] Replace/rewrite `OrganizationController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/OrganizationController.kt` — implement all endpoints per contracts/api-endpoints.md using `X-Organization-Id` header (via `OrganizationContextHolder`) for org-scoped endpoints:
  - `POST /api/organizations` — create SHARED org (no `X-Organization-Id` needed)
  - `GET /api/organizations` — list user's orgs (no `X-Organization-Id` needed)
  - `GET /api/organizations/{id}` — get org detail; user must be member (uses path variable, not header)
  - `PUT /api/organizations/current` — update org name; reads org from `X-Organization-Id` header
  - `GET /api/organizations/members` — list members; reads org from `X-Organization-Id` header
  - `DELETE /api/organizations/members/{userId}` — remove member; reads org from `X-Organization-Id` header
  - `PUT /api/organizations/{id}/members/{userId}/role` — update member role
  Add DTOs: `CreateOrganizationRequestDTO` (name, description?), `OrganizationResponseDTO` (id, name, type, role?), `MemberResponseDTO` (userId, displayName, email, role, joinedAt), `UpdateRoleRequestDTO` (role). All request DTOs must have Bean Validation annotations. Depends on T014.
- [ ] T016 [US3] Create `CategoryService.seedDefaultCategories(org: Organization, createdBy: User)` stub in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/CategoryService.kt` — creates a predefined set of INCOME and EXPENSE categories for a newly created organization (e.g., INCOME: "Salary", "Freelance", "Investment"; EXPENSE: "Food & Groceries", "Transport", "Housing", "Entertainment", "Healthcare"). This stub will be fully fleshed out in Phase 5 (Categories); for now it must be callable from `OrganizationService` without compilation errors. Requires `Category` entity and `CategoryRepository` to exist — create minimal versions: entity `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Category.kt` mapping to the existing `Category` table, and repository `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/CategoryRepository.kt`. Depends on T014.

**Checkpoint**: Build passes. `POST /api/organizations` creates a shared org with default categories. `GET /api/organizations` lists both PERSONAL and SHARED orgs for the user. `GET /api/organizations/members` (with `X-Organization-Id` header) returns member list. `DELETE /api/organizations/members/{userId}` removes a member. Non-member access to org endpoints returns 403.

---

## Phase 3: Invitation System

**User Story**: US4 — Organization Invitations (Priority: P4)  
**Goal**: Full invite/accept/decline/cancel flow including support for non-registered invitees.

**Independent Test**: OWNER invites `bob@example.com` → verify PENDING invitation created → Bob registers (same email) → response includes pending invitation count → Bob calls `POST /api/invitations/{token}/accept` → Bob appears in org member list → duplicate acceptance returns 409 → expired invitation acceptance returns 400.

### Group A — can start in parallel after Phase 2 completes

- [ ] T017 [P] [US4] Create `InvitationStatus` enum (`PENDING`, `ACCEPTED`, `DECLINED`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/InvitationStatus.kt`

### Group B — depends on T017

- [ ] T018 [US4] Create `Invitation` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Invitation.kt` — maps to the `OrganizationInvite` DB table (from V1 migration); fields: `id` (Long PK), `organization` (ManyToOne → Organization), `email` (String, not null), `token` (String, UUID, unique), `role` (OrganizationRole), `status` (InvitationStatus, default PENDING), `expiresAt` (LocalDateTime, set to `now + 7 days` at creation), `createdBy` (ManyToOne → User), `createdAt` (LocalDateTime, auto-set, non-updatable). Use `@Column(name = "invite_id")` etc. to match the existing V1 column names. Depends on T017.

### Group C — depends on T018

- [ ] T019 [US4] Create `InvitationRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/InvitationRepository.kt` — extend `JpaRepository<Invitation, Long>`; add: `findByToken(token: String): Optional<Invitation>`, `findByOrganizationId(orgId: Long): List<Invitation>`, `existsByOrganizationIdAndEmailAndStatus(orgId: Long, email: String, status: InvitationStatus): Boolean` (duplicate PENDING check), `findByEmailAndStatus(email: String, status: InvitationStatus): List<Invitation>` (discover pending invitations on registration). Depends on T018.

### Group D — depends on T019

- [ ] T020 [US4] Create `InvitationService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/InvitationService.kt` — implement all invitation business logic:
  - `inviteUser(orgId, email, role, currentUser)` — requires OWNER or ADMIN via `OrganizationSecurityService`; throws `ConflictException` if PENDING invitation already exists for (org, email) or if email already belongs to an org member; generates UUID token; sets `expiresAt = now + 7 days`; persists `Invitation` with status PENDING
  - `listInvitations(orgId, currentUser)` — requires OWNER or ADMIN
  - `resendInvitation(orgId, invitationId, currentUser)` — requires OWNER or ADMIN; throws `ValidationException` if status ≠ PENDING; resets `expiresAt = now + 7 days`
  - `cancelInvitation(orgId, invitationId, currentUser)` — requires OWNER or ADMIN; throws `ValidationException` if status ≠ PENDING; deletes the invitation record
  - `acceptInvitation(token, currentUser)` — finds invitation by token (`NotFoundException` if not found); validates status == PENDING (`ValidationException` otherwise); validates `expiresAt > now` (`ValidationException` if expired); checks user email matches invitation email (`AuthorizationException` if not); checks not already a member (`ConflictException` if duplicate); creates `OrganizationUserMapping` with specified role; sets status = ACCEPTED
  - `declineInvitation(token, currentUser)` — same validations as accept but sets status = DECLINED without creating membership
  - `discoverPendingInvitations(email)` — returns all PENDING non-expired invitations for a given email (called after user registration)
  Depends on T019.

### Group E — depends on T020

- [ ] T021 [US4] Create `InvitationController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/InvitationController.kt` — implement all invitation endpoints per contracts/api-endpoints.md:
  - `POST /api/organizations/{id}/invitations` → `inviteUser`; request DTO: `InviteRequestDTO` (`@NotBlank email`, `@Email email`, `@NotNull role`)
  - `GET /api/organizations/{id}/invitations` → `listInvitations`
  - `POST /api/organizations/{id}/invitations/{invitationId}/resend` → `resendInvitation`
  - `DELETE /api/organizations/{id}/invitations/{invitationId}` → `cancelInvitation`
  - `POST /api/invitations/{token}/accept` → `acceptInvitation` (no `X-Organization-Id` header needed — uses path token only)
  - `POST /api/invitations/{token}/decline` → `declineInvitation` (same — no org header)
  Add response DTO: `InvitationResponseDTO` (invitationId, email, role, status, expiresAt). These token-based endpoints belong under `/api/invitations/**` which must be added to the public permit-all list in `SecurityConfig` — wait, they require the user to be authenticated (they need `currentUser`); update `SecurityConfig` to keep `/api/invitations/**` behind auth but not behind org-header validation. Depends on T020.
- [ ] T022 [P] [US4] Update `AuthController` registration flow in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/AuthController.kt` — after creating the user and personal org, call `invitationService.discoverPendingInvitations(email)` and include `pendingInvitations` count (and optionally the invitation token list) in the `AuthResponseDTO` so the client knows to prompt the user to accept pending org invitations. Depends on T020.

**Checkpoint**: Build passes. `POST /api/organizations/{id}/invitations` creates a PENDING invitation. `POST /api/invitations/{token}/accept` adds the user as a member. Duplicate accept returns 409. Expired token acceptance returns 400. `POST /api/auth/register` response includes `pendingInvitations` count.

---

## Phase 5: Categories & Tags

**User Story**: US5 — Categories & Tags (Priority: P5)  
**Goal**: Full category and tag lifecycle within an organization, including hierarchy support, uniqueness enforcement, deletion guards, and auto-seeded default categories.

**Independent Test**: Create org → verify default categories exist → create a custom EXPENSE category "Dining" → create a child category "Fast Food" under "Dining" → create a tag "recurring" → verify `GET /api/categories` returns tree with "Fast Food" nested under "Dining" → attempt to delete "Dining" with no transactions → success → attempt to create duplicate category name → 409.

### Group A — can start in parallel after Phase 2 completes (no Phase 3 or 4 dependency)

- [ ] T023 [P] [US5] Create `CategoryType` enum (`INCOME`, `EXPENSE`) in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/enums/CategoryType.kt`
- [ ] T024 [P] [US5] Create `Tag` entity in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Tag.kt` — maps to `Tag` DB table; fields: `id` (Long PK), `organization` (ManyToOne → Organization), `name` (String, max 50, not null), `createdBy` (ManyToOne → User), `createdAt` (LocalDateTime, auto-set, non-updatable). Add `@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["organization_id", "name"])])` to enforce org-scoped name uniqueness at DB level.

### Group B — depends on Group A

- [ ] T025 [US5] Expand `Category` entity from T016 minimal stub to full implementation in `src/main/kotlin/com/bananaleaf/childcare/trackify/model/entity/Category.kt` — add all missing fields: `type` (CategoryType, not null), `parentCategory` (ManyToOne → Category, nullable, `@JoinColumn(name = "parent_category_id")`), `createdBy` (ManyToOne → User), `updatedBy` (ManyToOne → User), `createdAt` (LocalDateTime, auto-set), `updatedAt` (LocalDateTime, auto-set). Add `@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["organization_id", "name"])])`. Depends on T023.
- [ ] T026 [P] [US5] Create `TagRepository` in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/TagRepository.kt` — extend `JpaRepository<Tag, Long>`; add: `findByOrganizationId(orgId: Long): List<Tag>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Tag>`, `existsByOrganizationIdAndName(orgId: Long, name: String): Boolean`. Depends on T024.

### Group C — depends on Group B

- [ ] T027 [US5] Expand `CategoryRepository` from T016 minimal stub in `src/main/kotlin/com/bananaleaf/childcare/trackify/repository/CategoryRepository.kt` — add: `findByOrganizationIdAndParentCategoryIsNull(orgId: Long): List<Category>` (top-level categories), `findByOrganizationId(orgId: Long): List<Category>` (all, for tree building), `findByOrganizationIdAndType(orgId: Long, type: CategoryType): List<Category>`, `findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Category>`, `existsByOrganizationIdAndNameAndIdNot(orgId: Long, name: String, id: Long): Boolean` (uniqueness check on update), `existsByOrganizationIdAndName(orgId: Long, name: String): Boolean` (uniqueness check on create). Depends on T025.
- [ ] T028 [P] [US5] Create `TagService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/TagService.kt` — implement: `createTag(orgId, name, currentUser)` (validates org membership via `OrganizationContextHolder`; throws `ConflictException` if name already exists in org via `TagRepository.existsByOrganizationIdAndName`; persists tag), `listTags(orgId, currentUser)` (validates membership; returns all tags for org), `deleteTag(orgId, tagId, currentUser)` (validates membership; throws `NotFoundException` if tag not in org; deletes). Depends on T024, T026.

### Group D — depends on Group C

- [ ] T029 [US5] Fully implement `CategoryService` in `src/main/kotlin/com/bananaleaf/childcare/trackify/service/CategoryService.kt` — replace T016 stub with complete implementation:
  - `createCategory(orgId, name, type, parentCategoryId?, currentUser)` — validates membership; throws `ConflictException` if name already exists in org; if `parentCategoryId` provided, verify parent belongs to same org and has same type; persists
  - `listCategories(orgId, type?, currentUser)` — validates membership; loads all categories; builds tree structure in memory (set children list on each parent; return only top-level nodes, each with populated `children` list)
  - `getCategoryById(orgId, id, currentUser)` — validates membership; throws `NotFoundException` if not found
  - `updateCategory(orgId, id, name, parentCategoryId?, currentUser)` — validates membership; throws `ConflictException` on duplicate name (excluding self); if new parent provided, verify it's in same org, same type, and not a descendant (cycle prevention — traverse parent chain upward to check); persists
  - `deleteCategory(orgId, id, currentUser)` — validates membership; deletion guard: log a warning that transaction reference check is deferred to Phase 6 (inject `TransactionRepository` as `@Autowired(required = false)` and skip check if null — this keeps service compilable before Transaction entity exists); throws `NotFoundException` if not found; delete
  - `seedDefaultCategories(org, createdBy)` — fully implement what T016 stubbed: persist INCOME categories ("Salary", "Freelance", "Investment", "Other Income") and EXPENSE categories ("Food & Groceries", "Transport", "Housing", "Entertainment", "Healthcare", "Education", "Other Expense") as top-level categories with null parent
  Depends on T027.
- [ ] T030 [P] [US5] Create `TagController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/TagController.kt` — implement `POST /api/tags`, `GET /api/tags`, `DELETE /api/tags/{id}`; all read `X-Organization-Id` via `OrganizationContextHolder`; add DTOs: `CreateTagRequestDTO` (`@NotBlank name`), `TagResponseDTO` (id, name). Depends on T028.

### Group E — depends on Group D

- [ ] T031 [US5] Create `CategoryController` in `src/main/kotlin/com/bananaleaf/childcare/trackify/controller/CategoryController.kt` — implement all category endpoints per contracts/api-endpoints.md:
  - `POST /api/categories` — request DTO: `CreateCategoryRequestDTO` (`@NotBlank name`, `@NotNull type: CategoryType`, `parentCategoryId: Long?`)
  - `GET /api/categories` — optional `?type=INCOME|EXPENSE` query param; response returns tree structure
  - `GET /api/categories/{id}`
  - `PUT /api/categories/{id}` — request DTO: `UpdateCategoryRequestDTO` (`name: String?`, `parentCategoryId: Long?`)
  - `DELETE /api/categories/{id}`
  Add response DTO: `CategoryResponseDTO` (id, name, type, parentCategoryId, children: List<CategoryResponseDTO>). All endpoints read org from `X-Organization-Id` header. Depends on T029.

**Checkpoint**: Build passes. `GET /api/categories` on a new org returns the seeded default categories. `POST /api/categories` with duplicate name returns 409. Creating a child category with a different `parentCategoryId` returns it nested in the list response. `DELETE /api/tags/{id}` on a non-existent tag returns 404. `POST /api/tags` with duplicate name in same org returns 409.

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

---

## Parallel Execution Examples

### Phase 1 — Group A (launch together)

```
Task T001: Create ApplicationException sealed class hierarchy
Task T002: Externalize JWT secret in JwtUtil + application.properties
Task T003: Create V2 migration SQL file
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
4. Each phase adds one independently testable capability without breaking previous phases

### Parallel Team Opportunity (Phases 3 and 5)

Once Phase 2 is done, Phases 3 and 5 have **no dependency on each other** and can be built in parallel:

```
Phase 2 complete
    ├── Developer A: Phase 3 (T017 → T018 → T019 → T020 → T021/T022)
    └── Developer B: Phase 5 (T023/T024 → T025/T026 → T027/T028 → T029 → T030 → T031)
```

---

## Notes

- `[P]` marks tasks that operate on different files and can run in parallel
- `[US3]` maps to User Story 3, `[US4]` to User Story 4, `[US5]` to User Story 5 (priorities from spec.md)
- The `CategoryService` stub in T016 is intentionally minimal — T029 replaces it with the full implementation
- T029's deletion guard uses `@Autowired(required = false)` on `TransactionRepository` — this means the guard is safely skipped until Phase 6 creates the entity; no compilation failure
- Phase 3 and Phase 5 have no inter-dependency and can run in parallel after Phase 2
- All request DTOs must use `@NotBlank`, `@NotNull`, `@Positive`, `@Email` as appropriate; controllers must annotate params with `@Valid` to trigger `GlobalExceptionHandler`'s validation error mapping
- Never modify `V1__Initial_Schema.sql` — V2 migration must be a new file
- The `Invitation` entity maps to the `OrganizationInvite` table (V1 name) — verify column names match before persisting
