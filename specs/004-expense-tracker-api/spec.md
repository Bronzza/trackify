# Feature Specification: Expense Tracker API Backend

**Feature Branch**: `004-expense-tracker-api`  
**Created**: 2026-04-24  
**Status**: Draft  
**Input**: User description: "We are building an API-only backend service for an expense tracking application that enables users to manage both expenses and incomes in a structured and organized way. Users can register, authenticate, and operate within one or multiple organizations, where all financial data is properly scoped. Each user has a personal workspace by default and can also create or join shared organizations such as family or business groups. The system supports inviting users to organizations via email, allowing them to join and collaborate with appropriate roles. The goal is to provide a simple and reliable system for tracking financial activities and generating useful reports for individuals and small teams."

## User Scenarios & Testing *(mandatory)*

### User Story 1 — User Registration & Authentication (Priority: P1)

A new user provides an email and password to create an account. Upon successful registration, a personal organization workspace is automatically created for them. The user then authenticates to receive a session token, which they use to access all protected resources.

**Why this priority**: Without authentication, no other functionality is accessible. This is the entry point for all users and the foundation of data isolation.

**Independent Test**: Can be fully tested by registering, logging in, and accessing a protected endpoint. Delivers a working auth system with personal workspace creation.

**Acceptance Scenarios**:

1. **Given** a new email and valid password, **When** the user registers, **Then** an account is created and a personal organization is auto-created for that user.
2. **Given** a registered email and correct password, **When** the user logs in, **Then** a valid session token is returned.
3. **Given** an already-registered email, **When** a second registration is attempted, **Then** the system rejects it with a conflict error.
4. **Given** an invalid token or no token, **When** the user accesses a protected resource, **Then** access is denied with an authentication error.

---

### User Story 2 — Transaction Management (Priority: P2)

A logged-in user records a financial transaction (expense or income) within one of their organizations. They can specify the amount, type, date, category, and optional tags. They can later view, update, or delete their transactions.

**Why this priority**: Core value proposition of the product — without transaction recording, the application has no purpose.

**Independent Test**: Can be fully tested by creating, reading, updating, and deleting transactions within a personal organization. Delivers the primary financial tracking capability.

**Acceptance Scenarios**:

1. **Given** a logged-in user, **When** they submit a valid transaction (amount, type, date, category), **Then** the transaction is saved and returned with an assigned ID.
2. **Given** an existing transaction, **When** the user updates the amount or category, **Then** the transaction reflects the new values.
3. **Given** an existing transaction, **When** the user deletes it, **Then** it is permanently removed and no longer appears in listings.
4. **Given** a user with no access to an organization, **When** they attempt to access its transactions, **Then** access is denied.

---

### User Story 3 — Organization Management (Priority: P3)

A user creates a shared organization (e.g., a family or business group) and becomes its owner. They can view and manage organization details, and can see all members and their roles.

**Why this priority**: Enables the multi-user collaboration use case. Without this, the system only supports personal workspaces.

**Independent Test**: Can be fully tested by creating an organization, viewing its details, and verifying the creator is assigned the OWNER role.

**Acceptance Scenarios**:

1. **Given** a logged-in user, **When** they create an organization with a name, **Then** the organization is created and the user is assigned the OWNER role.
2. **Given** an organization owner, **When** they view the organization, **Then** they see the member list with roles.
3. **Given** a non-member, **When** they attempt to access an organization's data, **Then** access is denied.

---

### User Story 4 — Organization Invitations (Priority: P4)

An organization owner or admin invites a user by email to join their organization. The invited user receives a notification, accepts the invitation, and gains access to the organization's financial data with the assigned role.

**Why this priority**: Enables collaborative use (family/business); required for shared organizations to have more than one member.

**Independent Test**: Can be fully tested by inviting a user, accepting the invitation, and verifying the new member appears in the organization with the correct role.

**Acceptance Scenarios**:

1. **Given** an organization owner, **When** they invite a user by email with a role, **Then** an invitation is created in PENDING state.
2. **Given** a PENDING invitation, **When** the invited user accepts it, **Then** they are added to the organization with the specified role.
3. **Given** a PENDING invitation, **When** the invited user declines it, **Then** the invitation status becomes DECLINED and no membership is created.
4. **Given** an already-member user, **When** they are invited again to the same organization, **Then** the system rejects the duplicate invitation.
5. **Given** an invitation that has expired, **When** the user attempts to accept it, **Then** the system rejects it with an appropriate error.

---

### User Story 5 — Categories & Tags (Priority: P5)

A user creates categories (e.g., "Groceries", "Salary") and tags (e.g., "urgent", "recurring") within an organization to organize their transactions. They can assign categories and tags when recording transactions and filter transactions by them.

**Why this priority**: Enables meaningful organization of financial data; required before budgets and reports can work effectively.

**Independent Test**: Can be fully tested by creating categories and tags, assigning them to transactions, and filtering transactions by category or tag.

**Acceptance Scenarios**:

1. **Given** a logged-in user, **When** they create a category within an organization, **Then** the category is saved and available for use in transactions.
2. **Given** a transaction, **When** the user assigns a category and one or more tags, **Then** the transaction is retrievable by those filters.
3. **Given** a category being used by transactions, **When** the user attempts to delete it, **Then** the system prevents deletion or requires reassignment.

---

### User Story 6 — Budgets & Goals (Priority: P6)

A user sets a spending budget for a category over a time period and a savings goal with a target amount and deadline. The system tracks current spending against budgets and progress toward goals.

**Why this priority**: Adds proactive financial management on top of passive tracking.

**Independent Test**: Can be fully tested by creating a budget with two categories, recording EXPENSE transactions in those categories, and verifying `currentSpending` equals the correct sum without double-counting. Goal progress is tested by creating INCOME transactions with `goalId` set, then verifying the computed `currentSavedAmount` and status.

**Acceptance Scenarios**:

1. **Given** a user, **When** they create a budget with one or more categories and a spending limit, **Then** the budget is saved and `currentSpending` is computed dynamically from EXPENSE transactions whose category is in the budget's category set, plus any EXPENSE transactions directly assigned to the budget via `budgetId` on the transaction.
2. **Given** a user, **When** they create a savings goal (target amount, deadline), **Then** the goal is saved and progress is trackable by recording INCOME or TRANSFER_IN transactions with `goalId` set to this goal's ID.
3. **Given** a budget with transactions, **When** the sum of qualifying EXPENSE transactions exceeds the spending limit, **Then** the client can determine the overage by comparing `currentSpending` to `budgetAmount` in the response.
4. **Given** a goal with INCOME/TRANSFER_IN transactions assigned to it totalling at or above the target, **When** the goal is retrieved, **Then** its status is `ACHIEVED`; if the deadline has passed without reaching the target, its status is `EXPIRED`; otherwise `ACTIVE`.
5. **Given** a transaction create or update request where `goalId` is set and the transaction type is EXPENSE, **When** the request is submitted, **Then** the system rejects it with a validation error — only INCOME and TRANSFER_IN transactions may be assigned to a goal; similarly, only EXPENSE transactions may be assigned to a budget via `budgetId`.

---

### User Story 7 — Financial Reports (Priority: P7)

A user requests a financial summary report for a given period (e.g., monthly, yearly) within an organization. The report includes total income, total expenses, net balance, and a breakdown by category.

**Why this priority**: Provides the insight and value that motivates users to record transactions consistently.

**Independent Test**: Can be fully tested by creating transactions and requesting a report for the period, verifying aggregated totals match manually calculated values.

**Acceptance Scenarios**:

1. **Given** transactions in an organization, **When** the user requests a monthly report, **Then** the report includes total income, total expenses, net balance, and per-category breakdown.
2. **Given** no transactions in a period, **When** the user requests a report for that period, **Then** an empty report with zero totals is returned.
3. **Given** a user with access to multiple organizations, **When** they request a report, **Then** only data from the specified organization is included.

---

### Edge Cases

- What happens when a user tries to access a personal organization of another user?
- How does the system handle an invitation sent to a non-registered email address?
- What happens when a user is removed from an organization — are their transactions preserved?
- How does the system handle transactions in a category that gets deleted?
- What happens when a goal's deadline passes without reaching the target?
- How does the system behave when an organization has no transactions and a report is requested?
- What happens when a user belongs to multiple organizations but no organization context is provided?
- What happens if a user tries to access an organization they were removed from?
- What happens when an invitation is accepted twice?

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST allow users to register with a unique email address and password
- **FR-002**: System MUST authenticate users and return a session token valid for subsequent requests
- **FR-003**: System MUST automatically create a personal organization for each user upon registration
- **FR-004**: Users MUST be able to create shared organizations with a name and optional description
- **FR-005**: Users MUST be able to invite other users to their organization by email with a specified role
- **FR-006**: Invited users MUST be able to accept or decline a pending invitation
- **FR-007**: Users MUST be able to record transactions of type INCOME, EXPENSE, and transfers between accounts
- **FR-008**: Each transaction MUST be assigned to an account; category is required for INCOME/EXPENSE and optional for transfers
- **FR-009**: Users MUST be able to view, update, and delete their own transactions
- **FR-010**: System MUST scope all financial data (transactions, categories, tags, budgets, goals) to an organization
- **FR-011**: Users MUST be able to create, view, and delete categories within an organization
- **FR-012**: Users MUST be able to create, view, and delete tags within an organization
- **FR-013**: Users MUST be able to create spending budgets for one or more categories over a defined period; current spending is computed dynamically and includes both category-matched and manually linked EXPENSE transactions
- **FR-014**: Users MUST be able to create and track savings goals with a target amount and deadline
- **FR-015**: Users MUST be able to generate financial summary reports for a specified date range within an organization
- **FR-016**: System MUST enforce role-based access:
    - OWNER: full control including organization management and member roles
    - ADMIN: can invite users and manage financial data
    - MEMBER: can create and manage financial data but cannot manage members
- **FR-017**: System MUST prevent non-members from accessing any organization data
- **FR-018**: Personal organizations MUST NOT be deletable
- **FR-019**: All organization-scoped requests MUST explicitly include an organization context (e.g., via request parameter, header, or token claim)
- **FR-020**: The system MUST support invitations for both existing and non-registered users; non-registered users must be able to register and then accept the invitation
- **FR-021**: Each user MUST always have at least one organization (personal workspace)
- **FR-022**: Categories MAY support hierarchical structure (parent-child relationship)
- **FR-023**: Users MAY define recurring (scheduled) transactions that automatically generate future transactions based on a defined frequency
- **FR-024**: Transfers MUST create two linked transactions: TRANSFER_OUT and TRANSFER_IN
- **FR-025**: Organization admins MUST be able to resend pending invitations
- **FR-026**: If no organization context is provided, the system MUST reject the request with a validation error
- **FR-027**: Reports MUST support grouping by category
- **FR-028**: Reports MUST support filtering by date range
- **FR-029**: Users MUST be able to create, view, update, and delete financial accounts within an organization; account deletion MUST be blocked if the account has associated transactions

### Key Entities *(include if feature involves data)*

- **User**: Represents an individual account holder; identified by email; holds authentication credentials
- **Organization**: A workspace scoping all financial data; can be PERSONAL (auto-created) or SHARED (user-created)
- **OrganizationUserMapping**: Associates a user with an organization; carries a role (OWNER, ADMIN, MEMBER)
- **Invitation**: A pending request to join an organization; has a status (PENDING, ACCEPTED, DECLINED) and expiry
- **Account**: A financial account (e.g., bank, cash wallet) within an organization; tracks a balance
- **Transaction**: A financial event (expense or income); has amount, type, date, category, optional tags, and account
- **Category**: A classification for transactions (e.g., Groceries, Salary); scoped to an organization
- **Tag**: A flexible label for transactions; scoped to an organization
- **Budget**: A spending limit for one or more categories over a time period; `budgetAmount` is the limit; current spending is computed dynamically from EXPENSE transactions whose category matches a linked category, plus EXPENSE transactions directly assigned via the `budget_id` FK on Transaction (duplicates excluded via DISTINCT); no stored spending field
- **BudgetCategoryMapping**: Associates a budget with a category; a budget may have multiple such mappings
- **Goal**: A savings target with an amount and deadline; progress (`currentSavedAmount`) is computed dynamically from INCOME and TRANSFER_IN transactions whose `goal_id` FK references this goal; status is one of ACTIVE, ACHIEVED, or EXPIRED — never stored

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A new user can register, authenticate, and record their first transaction in under 3 minutes
- **SC-002**: All financial data remains strictly isolated between organizations — no cross-organization data leakage
- **SC-003**: The invitation flow from sending to membership activation requires zero manual admin intervention
- **SC-004**: Financial reports for up to 12 months of data are returned in under 2 seconds
- **SC-005**: Role-based access control is correctly enforced for 100% of protected operations across all roles
- **SC-006**: System correctly handles concurrent requests from multiple users within the same organization without data corruption
- **SC-007**: Users can switch between organizations without re-authentication

## Data Relationships

- A **User** can belong to one or multiple **Organizations**
- An **Organization** represents a workspace and contains all financial data
- Each **Organization** can have one or multiple **Accounts**
- All **Transactions** are linked to an **Account**, and therefore indirectly to an **Organization**
- **Categories** are scoped to an **Organization** and can form a hierarchical structure (parent-child)
- **Tags** are optional and scoped to an **Organization**, and can be assigned to transactions

## Assumptions

- Authentication is stateless JWT-based, matching the existing infrastructure (subject = user email)
- Personal workspaces are automatically created on registration and cannot be deleted
- Shared organization deletion is out of scope for v1; the `DELETE /api/organizations/{id}` endpoint does not exist; FR-018 applies only to the personal org guard
- The system operates in a single currency per organization (multi-currency support is out of scope for v1)
- Invitation emails are sent via an external SMTP/email service; the backend generates the invitation token only
- Users invited by email but not yet registered can register and then accept the invitation by token
- Google OAuth2 is present in the dependency stack but not fully implemented — email/password is the primary auth method for v1
- Soft-delete behavior for transactions (preserving data after member removal) is out of scope for v1; removed members lose access but data persists
- The API is consumed by an external client (mobile or web); no server-side rendering or UI is in scope
- Pagination is assumed to be required for all list endpoints returning potentially large datasets
- Organization context MUST be provided via a dedicated HTTP header (e.g., X-Organization-Id)
- JWT token contains only user identity, not organization context
- Organization creator is automatically assigned OWNER role
- Ownership is defined by role, not by created_by field
