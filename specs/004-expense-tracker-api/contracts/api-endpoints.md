# API Endpoint Contracts

**Base URL**: `/api`  
**Auth header**: `Authorization: Bearer <jwt-token>` (all endpoints except `/auth/**`)  
**Org context header**: `X-Organization-Id: <org-id>` (all org-scoped endpoints)  
**Content-Type**: `application/json`

---

## Authentication

### POST /api/auth/register
Register a new user. Automatically creates a PERSONAL organization.

**Request**
```json
{ "email": "user@example.com", "password": "secret123", "displayName": "Alice" }
```
**Response 201**
```json
{ "token": "<jwt>", "displayName": "Alice", "personalOrganizationId": 1 }
```
**Errors**: 409 email already registered, 400 validation error

---

### POST /api/auth/login
**Request**
```json
{ "email": "user@example.com", "password": "secret123" }
```
**Response 200**
```json
{ "token": "<jwt>", "displayName": "Alice" }
```
**Errors**: 401 invalid credentials

---

## Organizations
All organization-specific endpoints use X-Organization-Id header instead of path variable.
All resources (accounts, categories, tags, transactions, budgets, goals) must belong to the organization provided in X-Organization-Id header. Otherwise return 403.

### POST /api/organizations
Create a SHARED organization. Caller becomes OWNER.

**Request**
```json
{ "name": "Family Budget", "description": "optional" }
```
**Response 201**
```json
{ "id": 2, "name": "Family Budget", "type": "SHARED" }
```

---

### GET /api/organizations
List all organizations the authenticated user belongs to.

**Response 200**
```json
[{ "id": 1, "name": "Alice Personal", "type": "PERSONAL", "role": "OWNER" },
 { "id": 2, "name": "Family Budget", "type": "SHARED", "role": "MEMBER" }]
```

---

### GET /api/organizations/{id}
Get organization detail. User must be a member.

**Response 200**
```json
{ "id": 2, "name": "Family Budget", "type": "SHARED", "memberCount": 3 }
```
**Errors**: 403 not a member, 404 not found

### GET /api/users/me
Get current authenticated user

**Response 200**
{
"id": 1,
"email": "user@example.com",
"displayName": "Alice"
}

---

### PUT /api/organizations/current
Update organization name. Requires OWNER or ADMIN role.

**Request**: `{ "name": "New Name" }`  
**Response 200**: updated organization object  
**Errors**: 403 insufficient role, 404 not found

---

### GET /api/organizations/members
List members with roles. User must be a member.

**Response 200**
```json
[{ "userId": 1, "displayName": "Alice", "email": "a@x.com", "role": "OWNER", "joinedAt": "2026-04-24" }]
```

---

### DELETE /api/organizations/members/{userId}
Remove a member. Requires OWNER or ADMIN. Cannot remove the OWNER.

**Response 204**  
**Errors**: 403 insufficient role, 409 cannot remove owner

---

### PUT /api/organizations/{id}/members/{userId}/role
Change a member's role. Requires OWNER only.

**Request**: `{ "role": "ADMIN" }`  
**Response 200**: updated member object

---

## Invitations

### POST /api/organizations/{id}/invitations
Invite by email. Requires OWNER or ADMIN.

**Request**: `{ "email": "bob@example.com", "role": "MEMBER" }`  
**Response 201**: `{ "invitationId": 5, "email": "...", "status": "PENDING", "expiresAt": "..." }`  
**Errors**: 409 duplicate invitation or already a member, 403 insufficient role

---

### GET /api/organizations/{id}/invitations
List all invitations for the org. Requires OWNER or ADMIN.

**Response 200**: array of invitation objects

---

### POST /api/organizations/{id}/invitations/{invitationId}/resend
Resend invitation email (resets expiry). Requires OWNER or ADMIN.

**Response 200**: updated invitation object  
**Errors**: 400 invitation not in PENDING state

---

### POST /api/invitations/{token}/accept
Accept invitation by token. No `X-Organization-Id` header needed.

**Response 200**: `{ "organizationId": 2, "role": "MEMBER" }`  
**Errors**: 404 token not found, 400 expired or not pending, 409 already a member

---

### POST /api/invitations/{token}/decline
Decline invitation by token.

**Response 200**: `{ "status": "DECLINED" }`  
**Errors**: 404 token not found, 400 expired or not pending

### DELETE /api/organizations/{id}/invitations/{invitationId}
Cancel invitation

---

## Accounts
*All require `X-Organization-Id` header. User must be a member of that org.*

### POST /api/accounts
**Request**: `{ "name": "Checking Account", "initialBalance": 1000.00 }`  
**Response 201**: account object

### GET /api/accounts
**Response 200**: array of account objects for the org

### GET /api/accounts/{id}
**Response 200**: account object  
{
"id": 1,
"name": "Checking",
"balance": 1200.50
}
**Errors**: 403 org mismatch, 404 not found

### PUT /api/accounts/{id}
Update name. Requires OWNER or ADMIN.  
**Request**: `{ "name": "New Name" }`  
**Response 200**: updated account

### DELETE /api/accounts/{id}
Delete account. Requires OWNER or ADMIN. Fails if account has transactions.  
**Response 204**  
**Errors**: 409 account has transactions

---

## Categories
*All require `X-Organization-Id` header.*

### POST /api/categories
**Request**: `{ "name": "Groceries", "type": "EXPENSE", "parentCategoryId": null }`  
**Response 201**: category object

### GET /api/categories
Optionally filter by `?type=INCOME|EXPENSE`. Returns tree structure (children nested under parents).  
**Response 200**: array of category objects

### GET /api/categories/{id}
**Response 200**: category object

### PUT /api/categories/{id}
**Request**: `{ "name": "New Name" }`  
**Response 200**: updated category
Errors:
- 400 cannot change type if transactions exist
- 400 cannot set parent to descendant (prevent cycles)

### DELETE /api/categories/{id}
**Response 204** 

**Errors**: 
- 409 category in use by transactions
- 409 category with same name already exists in organization
- 
---

## Tags
*All require `X-Organization-Id` header.*

### POST /api/tags
**Request**: `{ "name": "urgent" }`  
**Response 201**: tag object  
**Errors**: 409 name already exists in org

### GET /api/tags
**Response 200**: array of tag objects

### DELETE /api/tags/{id}
**Response 204**

---

## Transactions
*All require `X-Organization-Id` header.*

**Rules**:
- Updating a transaction must fully reverse previous balance impact and apply new values

### POST /api/transactions
**Request**
```json
{
  "accountId": 1,
  "type": "EXPENSE",
  "amount": 50.00,
  "categoryId": 3,
  "transactionDate": "2026-04-24",
  "description": "Optional note",
  "tagIds": [1, 2]
}
```
**Response 201**: transaction object  
**Errors**: 400 category required for INCOME/EXPENSE, 403 account not in org

### POST /api/transactions/transfer
Create a linked TRANSFER_OUT + TRANSFER_IN pair.

**Request**
```json
{
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 200.00,
  "transactionDate": "2026-04-24",
  "description": "Optional"
}
```
**Response 201**: `{ "transferId": "<uuid>", "out": { ... }, "in": { ... } }`

### GET /api/transactions
Query parameters: `startDate`, `endDate`, `categoryId`, `tagId`, `type`, `accountId`, `page` (0-based), `size` (default 20)  
**Response 200**: paginated transaction list
```json
{
  "content": [
    {
      "id": 101,
      "accountId": 1,
      "type": "EXPENSE",
      "amount": 50.00,
      "categoryId": 3,
      "transactionDate": "2026-04-24",
      "description": "Groceries",
      "tagIds": [1, 2]
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 120,
  "totalPages": 6
}
```

### GET /api/transactions/{id}
**Response 200**: transaction object

### PUT /api/transactions/{id}
Update amount, category, date, description, tags. Recalculates account balance delta.  
**Response 200**: updated transaction

### DELETE /api/transactions/{id}
Reverses balance impact before deletion.  
**Response 204**

Validation rules:
- categoryId required for INCOME and EXPENSE
- categoryId must be null for TRANSFER types
- account must belong to organization
- tags must belong to organization

Transfer validation rules:
- fromAccountId != toAccountId
- both accounts must belong to same organization

---

## Budgets
*All require `X-Organization-Id` header.*

### POST /api/budgets
**Request**
```json
{
  "categoryId": 3,
  "budgetAmount": 500.00,
  "periodType": "MONTHLY",
  "periodStart": "2026-04-01"
}
```
**Response 201**: budget object (includes computed `currentSpending`)

### GET /api/budgets
**Response 200**: array of budgets with `currentSpending` and `remaining`

### GET /api/budgets/{id}
**Response 200**: budget detail

### DELETE /api/budgets/{id}
**Response 204**

---

## Goals
*All require `X-Organization-Id` header.*

### POST /api/goals
**Request**: `{ "goalName": "Emergency Fund", "targetAmount": 5000.00, "targetDate": "2026-12-31" }`  
**Response 201**: goal object with `status`

### GET /api/goals
**Response 200**: array of goals with computed `status`

### GET /api/goals/{id}
**Response 200**: goal detail

### PUT /api/goals/{id}
Update currentAmount, targetDate, goalName.  
**Response 200**: updated goal

### DELETE /api/goals/{id}
**Response 204**

---

## Scheduled Transactions
*All require `X-Organization-Id` header.*

### POST /api/scheduled-transactions
Create recurring transaction.

**Request**
{
"accountId": 1,
"categoryId": 3,
"amount": 100.00,
"frequency": "MONTHLY",
"startDate": "2026-05-01",
"endDate": "2026-12-31",
"description": "Rent"
}

**Response 201**: scheduled transaction object

---

### GET /api/scheduled-transactions
List all schedules

---

### GET /api/scheduled-transactions/{id}
Get schedule details

---

### PUT /api/scheduled-transactions/{id}
Update schedule

---

### DELETE /api/scheduled-transactions/{id}
Delete schedule

---

## Reports
*Requires `X-Organization-Id` header.*

### GET /api/reports/aggregated
Query parameters:
- `startDate` (required, LocalDate)
- `endDate` (required, LocalDate)
- `groupBy` (optional, default `CATEGORY`): `CATEGORY | TYPE | NONE`
- `transactionType` (optional, default `ALL`): `INCOME | EXPENSE | ALL`
- `topN` (optional, 1–50): return top N groups; remaining rows merged into an `isOther=true` "Other" group
- `accountIds` (optional, comma-separated Longs)
- `categoryIds` (optional, comma-separated Longs)
- `tagIds` (optional, comma-separated Longs)
- `compareWith` (optional): `PREVIOUS_PERIOD | PREVIOUS_YEAR | CUSTOM`
- `comparePeriodStart` / `comparePeriodEnd` (required when `compareWith=CUSTOM`)

**Response 200**
```json
{
  "organizationId": 2,
  "dateRange": { "startDate": "2026-04-01", "endDate": "2026-04-30" },
  "totalIncome": 3000.00,
  "totalExpenses": 1200.00,
  "netBalance": 1800.00,
  "groups": [
    {
      "groupKey": "Groceries", "groupId": 3, "amount": 450.00,
      "percentage": 37.5, "transactionCount": 5, "isOther": false,
      "chartPoint": { "label": "Groceries", "value": 450.00, "comparisonValue": null, "delta": null }
    }
  ],
  "totalsComparison": {
    "currentAmount": 1800.00, "comparedAmount": 1500.00,
    "deltaAmount": 300.00, "changePercentage": 20.0
  }
}
```
**Errors**: 400 missing/invalid dates or startDate > endDate; 403 non-member org

---

### GET /api/reports/trend
Query parameters:
- `startDate` (required, LocalDate)
- `endDate` (required, LocalDate)
- `interval` (required): `DAY | WEEK | MONTH | QUARTER`
- `metrics` (required, 1–3 items): `INCOME | EXPENSE | BALANCE`
- `categoryId` (optional, Long): filter to one category
- `compareWith` (optional): `PREVIOUS_PERIOD | PREVIOUS_YEAR | CUSTOM`
- `comparePeriodStart` / `comparePeriodEnd` (required when `compareWith=CUSTOM`)

**Response 200**
```json
{
  "organizationId": 2,
  "dateRange": { "startDate": "2026-01-01", "endDate": "2026-03-31" },
  "interval": "MONTH",
  "series": [
    {
      "metric": "INCOME",
      "points": [
        { "date": "2026-01-01", "amount": 3000.00, "chartPoint": { "label": "2026-01-01", "value": 3000.00, "comparisonValue": null, "delta": null } },
        { "date": "2026-02-01", "amount": 0.00,    "chartPoint": { "label": "2026-02-01", "value": 0.00,    "comparisonValue": null, "delta": null } }
      ]
    }
  ],
  "comparisonSeries": null
}
```
**Errors**: 400 if metrics.size < 1 or > 3; 403 non-member org

---

### GET /api/reports/budgets
Query parameters:
- `budgetIds` (optional, comma-separated Longs): filter to specific budgets; omit for all org budgets
- `categoryIds` (optional, comma-separated Longs): filter to budgets linked to these categories

**Response 200**
```json
{
  "organizationId": 2,
  "budgets": [
    {
      "budgetId": 1, "budgetName": "Groceries Q1",
      "budgetAmount": 500.00, "spentAmount": 420.00,
      "remainingAmount": 80.00, "progressPercentage": 84.0,
      "isOverBudget": false,
      "startDate": "2026-01-01", "endDate": "2026-03-31",
      "periodType": "QUARTERLY"
    }
  ]
}
```
**Errors**: 403 non-member org

---

## Error Response Format

All errors return:
```json
{
  "status": 400,
  "error": "Validation Error",
  "message": "Human-readable description",
  "timestamp": "2026-04-24T10:00:00"
}
```
