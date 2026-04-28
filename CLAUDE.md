# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

```bash
# Build
./gradlew build

# Run application
./gradlew bootRun

# Run all tests
./gradlew test

# Run a single test class
./gradlew test --tests "com.bananaleaf.childcare.trackify.SomeTest"

# Run a single test method
./gradlew test --tests "com.bananaleaf.childcare.trackify.SomeTest.methodName"
```

The app requires a MySQL instance at `localhost:3306/trackify` (configured in `application.properties`). Flyway runs migrations automatically on startup from `src/main/resources/db/migration/`.

## Architecture Overview

**Stack:** Kotlin + Spring Boot 3.5.5 + Gradle, Java 17, MySQL, Flyway, JWT (JJWT 0.11.5)

**Package root:** `com.bananaleaf.childcare.trackify`

### Authentication & Security

- Stateless JWT auth. Token subject = user email, also stored as a custom `email` claim.
- `JwtAuthenticationFilter` extracts Bearer token → validates → loads `UserDetails` by email → sets `SecurityContext`.
- `/api/auth/**` and `/actuator/**` are public. All other routes require a valid JWT.
- Passwords use BCrypt. Auth provider is `EMAIL` or `GOOGLE` (OAuth2 client dependency present but not fully wired).

### Multi-Organization Model

Every piece of business data (Account, Category, Transaction, Tag, Budget, Goal) is scoped to an `organization_id`. The `organization_user_mapping` table is the many-to-many between users and organizations, with roles `OWNER | ADMIN | MEMBER`. Users can belong to multiple organizations.

### Dual Persistence Layer

JPA (Hibernate) handles all entity CRUD. MyBatis is available for complex queries via XML mappers placed at `classpath*:mybatismappers/*.xml`. Both share a single HikariCP `DataSource` (max pool: 10) defined in `DataSourceConfig`. DDL auto is **disabled** — Flyway owns schema changes exclusively.

### Exception Handling

`ApplicationException` is a sealed class with subtypes that map to HTTP codes via `GlobalExceptionHandler`:
- `ValidationException` → 400
- `AuthenticationException` → 401
- `AuthorizationException` → 403
- `NotFoundException` → 404
- `ConflictException` → 409

Always throw the appropriate subtype rather than returning error strings.

### Schema Migrations

Add new migrations as `V{N}__Description.sql` in `src/main/resources/db/migration/`. Never modify existing migration files. All business tables use `created_by` / `updated_by` (FK to `user_id`) and `created_at` / `updated_at` audit columns.

<!-- SPECKIT START -->
For additional context about technologies to be used, project structure,
shell commands, and other important information, read the current plan
at `specs/004-expense-tracker-api/plan.md`
<!-- SPECKIT END -->
