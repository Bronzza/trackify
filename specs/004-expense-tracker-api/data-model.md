# Data Model: Expense Tracker API

All entities map to existing Flyway V1 schema tables (plus V2 migration for `Organization.type`).

---

## Entities

### User *(already implemented)*
**Table**: `User`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.User`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK, auto-increment |
| email | String | unique, not null |
| passwordHash | String | BCrypt |
| displayName | String | max 50 |
| role | String | Spring role, default "ROLE_USER" |
| authProvider | AuthProvider | EMAIL \| GOOGLE |
| createdAt | LocalDateTime | auto-set |
| updatedAt | LocalDateTime | auto-set |

---

### Organization *(partially implemented — missing `type` field)*
**Table**: `Organization`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Organization`  
**Migration needed**: V2 adds `type ENUM('PERSONAL','SHARED') NOT NULL DEFAULT 'SHARED'`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| name | String | not null |
| type | OrganizationType | PERSONAL \| SHARED; needed for FR-018 |
| createdBy | User | FK → User |
| updatedBy | User | FK → User |
| createdAt | Timestamp | auto-set |
| updatedAt | Timestamp | auto-set |

---

### OrganizationUserMapping *(already implemented)*
**Table**: `organizationusermapping`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping`

| Field | Type | Notes |
|-------|------|-------|
| organization | Organization | composite PK |
| user | User | composite PK |
| role | OrganizationRole | OWNER \| ADMIN \| MEMBER |
| joinedAt | Timestamp | default now |

---

### Invitation *(new entity)*
**Table**: `OrganizationInvite`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Invitation`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| organization | Organization | FK, many-to-one |
| email | String | invitee email (may not be registered) |
| token | String | UUID, unique — used for accept/decline URLs |
| role | OrganizationRole | role to assign on acceptance |
| status | InvitationStatus | PENDING \| ACCEPTED \| DECLINED |
| expiresAt | LocalDateTime | default +7 days from creation |
| createdBy | User | inviter |
| createdAt | LocalDateTime | auto-set |

**Validation rules**:
- Only one PENDING invitation per (organization, email) pair — ConflictException if duplicate
- Accept/decline only if status == PENDING and expiresAt > now
- On accept: create OrganizationUserMapping with specified role, set status = ACCEPTED

---

### Account *(new entity)*
**Table**: `Account`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Account`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| organization | Organization | FK, scoped to org |
| name | String | max 100, not null |
| balance | BigDecimal | current balance, updated incrementally |
| currency | String | ISO 4217 (e.g., USD, THB), required |
| createdBy | User | FK |
| updatedBy | User | FK |
| createdAt | LocalDateTime | auto-set |
| updatedAt | LocalDateTime | auto-set |


---

### Category *(new entity)*
**Table**: `Category`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Category`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| organization | Organization | FK, scoped to org |
| name | String | max 100, not null |
| type | CategoryType | INCOME \| EXPENSE |
| parentCategory | Category? | FK self-referential, nullable — hierarchy (FR-022) |
| createdBy | User | FK |
| updatedBy | User | FK |
| createdAt | LocalDateTime | auto-set |
| updatedAt | LocalDateTime | auto-set |

**Validation rules**:
- Cannot delete if transactions reference this category (ConflictException)
- Parent category must belong to the same organization
- Category is unique in organization scope (unique index org_id,name)
- **Default Categories**:
- System must automatically create a predefined set of categories when a new organization is created
- Default categories must include both INCOME and EXPENSE types

---

### Tag *(new entity)*
**Table**: `Tag`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Tag`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| organization | Organization | FK, scoped to org |
| name | String | max 50, not null, unique per org |
| createdBy | User | FK |
| createdAt | LocalDateTime | auto-set |

- Tag name must be unique within the same organization
---

### Transaction *(new entity)*
**Table**: `Transaction`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Transaction`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| account | Account | FK, not null |
| type | TransactionType | INCOME \| EXPENSE \| TRANSFER_OUT \| TRANSFER_IN |
| amount | BigDecimal | positive, not null |
| currency | String | default "USD", max 3 |
| category | Category? | nullable for TRANSFER_* types |
| transferId | String? | UUID shared between TRANSFER_OUT + TRANSFER_IN pair |
| transactionDate | LocalDate | not null |
| description | String? | max 500 |
| tags | Set\<Tag\> | many-to-many via TransactionTagMapping |
| createdBy | User | FK |
| updatedBy | User | FK |
| createdAt | LocalDateTime | auto-set |
| updatedAt | LocalDateTime | auto-set |

**State transitions**:
- On create INCOME: account.balance += amount
- On create EXPENSE: account.balance -= amount
- On create TRANSFER: TRANSFER_OUT account.balance -= amount; TRANSFER_IN account.balance += amount
- On delete: reverse the balance change
- On update:
    - Reverse previous balance impact
    - Apply new balance impact based on updated values
- Transfers must always be created as a pair (TRANSFER_OUT and TRANSFER_IN) sharing the same transferId
- System must prevent creation of a single-sided transfer

---

### ScheduledTransaction *(new entity)*
**Table**: `ScheduledTransaction`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.ScheduledTransaction`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| account | Account | FK, not null |
| category | Category | FK, not null |
| description | String? | max 500 |
| amount | BigDecimal | positive, not null |
| frequency | ScheduleFrequency | DAILY \| WEEKLY \| MONTHLY \| YEARLY \| CUSTOM |
| startDate | LocalDate | not null |
| endDate | LocalDate? | nullable |
| lastGeneratedDate | LocalDate? | last execution timestamp |
| createdBy | User | FK |
| updatedBy | User | FK |
| createdAt | LocalDateTime | auto-set |
| updatedAt | LocalDateTime | auto-set |

**Behavior rules**:
- Generates `Transaction` records based on frequency
- Generated transactions:
    - set `isRecurringInstance = true`
    - set `recurringScheduleId`
- Generation must be idempotent (no duplicates for same period)
- If `endDate` is reached → stop generating

**Notes**:
- This is a **scheduler-driven entity**, not user-triggered per request
- Requires background job / cron processing (out of scope for spec, but relevant for design)

---

### Budget *(new entity)*
**Table**: `Budget`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Budget`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| organization | Organization | FK, scoped to org |
| category | Category | FK, not null |
| budgetAmount | BigDecimal | spending limit, positive |
| periodType | BudgetPeriodType | MONTHLY \| YEARLY \| CUSTOM |
| periodStart | LocalDate | not null |
| periodEnd | LocalDate? | required for CUSTOM, derived for MONTHLY/YEARLY |
| createdBy | User | FK |
| createdAt | LocalDateTime | auto-set |

**Computed field** (not stored): `currentSpending` — sum of EXPENSE transactions in this category within period, queried via MyBatis on read

---

### Goal *(new entity)*
**Table**: `Goal`  
**Entity**: `com.bananaleaf.childcare.trackify.model.entity.Goal`

| Field | Type | Notes |
|-------|------|-------|
| id | Long | PK |
| organization | Organization | FK, scoped to org |
| goalName | String | max 100, not null |
| targetAmount | BigDecimal | positive, not null |
| currentAmount | BigDecimal | default 0, updated manually |
| targetDate | LocalDate | deadline |
| createdBy | User | FK |
| updatedBy | User | FK |
| createdAt | LocalDateTime | auto-set |
| updatedAt | LocalDateTime | auto-set |

**Status** (computed): ACTIVE (targetDate >= today, currentAmount < targetAmount), ACHIEVED (currentAmount >= targetAmount), EXPIRED (targetDate < today, not achieved)

---

## Enums

| Enum | Values |
|------|--------|
| AuthProvider | EMAIL, GOOGLE |
| OrganizationRole | OWNER, ADMIN, MEMBER |
| OrganizationType | PERSONAL, SHARED |
| InvitationStatus | PENDING, ACCEPTED, DECLINED |
| TransactionType | INCOME, EXPENSE, TRANSFER_OUT, TRANSFER_IN |
| CategoryType | INCOME, EXPENSE |
| BudgetPeriodType | MONTHLY, YEARLY, CUSTOM |
| ScheduleFrequency | DAILY, WEEKLY, MONTHLY, YEARLY, CUSTOM |

---

## Schema Migrations Needed

| Version | Description |
|---------|-------------|
| V2 | Add `type` column to Organization table |
| V3 | Add `transfer_id`, `transaction_date`, `description` columns to Transaction; add `period_start`, `period_end` to Budget |

> Note: Check V1 schema carefully before creating V2/V3 — some columns may already exist. Never modify V1.

---
## Data Scoping Rules

- All entities except User must be scoped to an Organization
- Every request operating on scoped entities must include an organization context
- Access must be validated via OrganizationUserMapping before performing any operation

## Key Relationships

```
User ──< OrganizationUserMapping >── Organization
                                          │
                    ┌───────────────┬───────────────┬───────────────┐
                    │               │               │               │
                 Account         Category          Tag          Invitation
                    │               │               │
                    └──────── Transaction ──────────┘
                                   │
                              TransactionTagMapping
                    
Organization ──< Budget >── Category
Organization ──< Goal
```
