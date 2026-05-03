# Prompt: Budget & Goal Improvements + Refactoring (Pre-Test Phase)

## Context
We are refining and extending existing Budget, Goal, and Transaction logic **before moving to test implementation**.

⚠️ Important:
- DO NOT create new tasks or restructure existing tasks.md
- DO NOT implement tests
- Focus only on logic, validation, and refactoring

---

## 🚨 Database Migration Rule (Important)

For this iteration:

- Modify **existing Flyway schema** instead of creating a new migration version
- Update current schema files directly (no V5, V6, etc.)
- This is temporary and acceptable at current stage

---

## 1. Budget & Goal Naming + Uniqueness

### Add field:
- `name: String` to:
    - Budget
    - Goal

### Validation:
- `@NotBlank`
- max length 100

### Uniqueness:
- Enforce uniqueness per organization:
    - `(organization_id, name, status)` at DB level

### Service-level rule:
- Only ACTIVE entities should conflict

Example:
```kotlin
throw ConflictException("Budget with this name already exists")

