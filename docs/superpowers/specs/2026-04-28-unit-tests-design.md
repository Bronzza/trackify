# Unit Tests for Service Layer — Design Spec

**Date**: 2026-04-28  
**Scope**: Pure unit tests (no Spring context) for the five Phase 1 service/component classes  
**Mocking library**: mockito-kotlin 5.4.0 (added as `testImplementation`)

---

## Dependency Change

`build.gradle.kts` — add one line to the `dependencies` block:

```kotlin
testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")
```

---

## Test Structure

All test files mirror the source package layout under `src/test/kotlin/`.

```
src/test/kotlin/com/bananaleaf/childcare/trackify/
├── service/
│   ├── OrganizationServiceTest.kt
│   ├── OrganizationSecurityServiceTest.kt
│   └── OrganizationContextHolderTest.kt
├── service/utils/
│   └── JwtUtilTest.kt
└── exception/
    └── GlobalExceptionHandlerTest.kt
```

---

## Test Class Conventions

- All classes annotated `@ExtendWith(MockitoExtension::class)`
- Dependencies declared with `@Mock`, subject under test with `@InjectMocks`
- `JwtUtil` requires `ReflectionTestUtils.setField` in `@BeforeEach` to inject `secretKeyBase64` only — `expirationMs` has an inline default of `3600000` and resolves correctly without Spring
- `GlobalExceptionHandler` has no dependencies — instantiated directly with `val handler = GlobalExceptionHandler()`
- Assertions use JUnit 5 `assertThrows` + AssertJ `assertThat` (both provided by `spring-boot-starter-test`)

---

## OrganizationServiceTest

**Mocks**: `OrganizationRepository`, `OrganizationUserMappingRepository`, `UserRepository`

| Test | Input | Expected |
|------|-------|----------|
| `createOrganizationWithOwner saves org with correct type` | name, user, `PERSONAL` | `organizationRepository.save()` called with `type = PERSONAL`; OWNER mapping saved |
| `createOrganizationWithOwner returns saved org` | any valid input | returns the repository-saved object |
| `addUserToOrganization happy path` | valid email + org name | finds user and org, saves mapping, returns it |
| `addUserToOrganization throws NotFoundException when user not found` | unknown email | `NotFoundException` with message containing email |
| `addUserToOrganization throws NotFoundException when org not found` | unknown org name | `NotFoundException` with message containing org name |
| `addUserToOrganization throws ConflictException when already a member` | existing membership | `ConflictException` |
| `getUserOrganizations returns mapped orgs` | user with 2 mappings | list of 2 organizations |
| `getUserOrganizations returns empty list when no memberships` | user with no mappings | empty list |

---

## OrganizationSecurityServiceTest

**Mocks**: `OrganizationUserMappingRepository`

| Test | Input | Expected |
|------|-------|----------|
| `requireRole passes when user role rank meets requirement` | user is OWNER, requires MEMBER | no exception |
| `requireRole passes when user role exactly meets requirement` | user is ADMIN, requires ADMIN | no exception |
| `requireRole throws AuthorizationException when rank too low` | user is MEMBER, requires ADMIN | `AuthorizationException` |
| `requireRole throws AuthorizationException when ADMIN requires OWNER` | user is ADMIN, requires OWNER | `AuthorizationException` |
| `requireRole throws NotFoundException when not a member` | no mapping found | `NotFoundException` |
| `getUserRole returns correct role` | ADMIN mapping exists | returns `ADMIN` |
| `getUserRole throws NotFoundException when not a member` | no mapping found | `NotFoundException` |

---

## JwtUtilTest

**No mocks** — `JwtUtil` is instantiated directly; `ReflectionTestUtils.setField` injects a test secret.

Test secret: any valid Base64-encoded string of at least 32 bytes, e.g. `"dGVzdFNlY3JldEtleUZvclRlc3RpbmdQdXJwb3Nlc09ubHk="`.

| Test | Input | Expected |
|------|-------|----------|
| `generateToken returns non-blank string` | any username | non-blank, non-null string |
| `generateToken encodes the username as subject` | `"alice@example.com"` | extracted subject equals input |
| `extractUsername roundtrips correctly` | generate then extract | matches original username |
| `validateToken returns true for matching user` | valid token + matching UserDetails | `true` |
| `validateToken returns false for mismatched username` | valid token + wrong UserDetails | `false` |

---

## OrganizationContextHolderTest

**Mocks**: `OrganizationRepository`, `OrganizationUserMappingRepository`  
**Also mocked**: `HttpServletRequest` (from `jakarta.servlet.http`)

| Test | Header value | Expected |
|------|-------------|----------|
| `resolve throws ValidationException when header is missing` | null | `ValidationException` |
| `resolve throws ValidationException when header is not numeric` | `"abc"` | `ValidationException` |
| `resolve throws NotFoundException when org not found` | `"99"`, org absent | `NotFoundException` |
| `resolve throws AuthorizationException when user is not a member` | `"1"`, org found, not a member | `AuthorizationException` |
| `resolve returns organization on happy path` | `"1"`, org found, is a member | the Organization object |

---

## GlobalExceptionHandlerTest

**No mocks** — `GlobalExceptionHandler` instantiated directly.

| Test | Input | Expected HTTP status | Expected error field |
|------|-------|---------------------|----------------------|
| `ValidationException maps to 400` | `ValidationException("bad input")` | 400 | `"Validation Error"` |
| `AuthenticationException maps to 401` | `AuthenticationException("denied")` | 401 | `"Authentication Error"` |
| `AuthorizationException maps to 403` | `AuthorizationException("forbidden")` | 403 | `"Authorization Error"` |
| `NotFoundException maps to 404` | `NotFoundException("not found")` | 404 | `"Not Found"` |
| `ConflictException maps to 409` | `ConflictException("conflict")` | 409 | `"Conflict"` |
| `MethodArgumentNotValidException maps to 400 with field errors` | mock with one field error | 400, message contains field name | — |

---

## What Is NOT Covered

- `AuthController` — involves HTTP layer and Spring Security context; better suited to integration tests
- `OrganizationController`, `UserController` — same reason
- `JpaUserDetailsService` — thin wrapper around repository; tested adequately by integration
- Repository layer — Spring Data auto-implementation; not unit-testable without a real DB
