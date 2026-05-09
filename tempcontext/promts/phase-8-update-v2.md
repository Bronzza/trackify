# Phase 8 Reporting Improvements

Please update Phase 8 (Financial Reports) with the following improvements:

- Replace `transactionType: String` in reporting DTOs and mapper parameters with a strongly typed enum.
- Add tag filtering support to reporting requests and MyBatis queries (`tagIds` support).
- Explicitly enforce `organization_id` filtering in every reporting MyBatis query for organization-level security hardening.
- Move `topN + Other bucket` aggregation behavior into the service-layer implementation tasks, not only DTO definitions.
- Explicitly define zero-filling responsibility for missing periods in trend reports inside the service layer (required for chart rendering consistency).
- Extend budget report filtering support with optional:
    - `budgetIds`
    - `categoryIds`

Please update:
- DTOs
- MyBatis mapper interfaces
- MyBatis XML queries
- service-layer responsibilities
- validation logic
- implementation tasks where applicable.