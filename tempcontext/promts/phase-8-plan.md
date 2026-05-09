# Phase 8 — Reporting Module Implementation Plan

Please generate a detailed implementation plan of Phase 8 (Reporting) based on sources in folder `specs/004-expense-tracker-api` and `build.gradle.kts`.

## Context

We are building Trackify, a multi-tenant expense tracker.

The core architecture uses:
- JPA for standard entity management
- MyBatis for high-performance financial reporting

All data is scoped via an `X-Organization-Id` header.

---

# Requirements for This Plan

Update the existing 8-phase structure defined in `plan.md`.

The reporting system must support reusable generic reporting endpoints instead of many highly specific report APIs.

Frontend predefined reports should internally call the same reporting endpoints with different parameter combinations.

The reporting architecture should be designed around several core reporting concepts:

1. Aggregated reports
2. Trend/time-series reports
3. Budget/goal tracking reports
4. Future support for calendar heatmap reports

---

# Aggregated Reports

Aggregated reports should:

- Provide summarized values over a selected period

Support grouping by:
- category
- subcategory
- income/expense type
- optionally no grouping

Support:
- top N limiting
- “Other” aggregation bucket
- filtering by categories/accounts/tags
- predefined and custom date ranges

Examples:
- expenses by category
- income by category
- income vs expenses
- subcategory breakdown

---

# Trend Reports

Trend reports should:

Provide time-series data.

Support intervals:
- day
- week
- month

Support:
- income trends
- expense trends
- balance trends
- selected category trends

Support multiple metrics on one timeline with reasonable limits.

---

# Comparison Support

Reporting endpoints should optionally support comparison with:
- previous period
- previous year
- custom period

Responses should include:
- current values
- compared values
- delta values
- percentage changes

---

# Budget Reports

Budget reports should focus on:
- budget amount
- spent amount
- remaining amount
- progress percentage

Budget reporting does not need over-generalization initially.

---

# System Priorities

The reporting system should prioritize:
- reusable report primitives
- extensibility
- consistent API design
- drill-down capability
- clean DTO contracts
- future scalability

---

# Technical Requirements

For the Reporting phase, the preferred query builder is MyBatis.

All endpoints must enforce organization-level security (RBAC) via the `OrganizationSecurityService`.

---

# Expected Deliverables

Please generate:

1. Detailed Phase 8 implementation structure
2. Task breakdown grouped by phases/groups
3. API design proposal
4. DTO structure proposal
5. MyBatis query architecture proposal
6. Validation strategy
7. Security integration approach
8. Suggested package/module structure
9. Extensibility strategy for future reports
10. Performance and indexing considerations
11. Suggested testing strategy
12. MVP vs future enhancements recommendations

The implementation plan should align with:
- clean architecture principles
- maintainability
- scalability for future startup growth
- backend-first reusable reporting design