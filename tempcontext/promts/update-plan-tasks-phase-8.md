/speckit.plan Please update the implementation plan for Phase 8 (Reporting).

Architectural Decision:

DAO Layer: Consolidate aggregation queries. Use ONE MyBatis query (selectAggregatedData) that uses dynamic SQL (/) to handle different GROUP BY levels (Category, Type, or None).

Service Layer: This is the "Brain" of the reports. It must handle UI-specific logic that SQL is poor at.

Tasks for Phase 8:

MyBatis Mapper:

Create selectAggregatedData: Dynamic grouping and filtering for all "Snapshot" reports.

Create selectTrendSeries: Time-bucketed aggregation for line charts.

ReportService Implementation:

"Gap-filling" logic: For Trend reports, ensure the returned list contains an entry for every interval (day/week/month) in the range, even if the DB returns no data for that period.

"Other" Bucketing: For Aggregated reports, implement a topN filter that collapses small categories into an "Other" category for UI clarity.

"Comparison Engine": Calculate absolute and percentage deltas between the primary period and the comparison period in-memory.

Controller:

GET /api/reports/aggregated

GET /api/reports/trend

GET /api/reports/budgets (Reusing existing Budget spending logic).

Standardized DTO: Ensure both endpoints return a standard ReportDataPointDTO (label, value, comparisonValue, delta) so the frontend can reuse chart components.

Verification:

Ensure X-Organization-Id is passed to all MyBatis queries.

Verify that "Transfers" are excluded from Income/Expense totals by default.