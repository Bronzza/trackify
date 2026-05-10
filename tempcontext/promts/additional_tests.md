# Additional Recommended Test Cases

## 1. getTrendReport_withTrendGroupByCategory_returnsSeparateSeriesPerCategory

### Why
Validates that grouped/multi-series trend support actually works after the refactor.

Ensures:
- separate series are produced per category
- grouping keys are mapped correctly
- category grouping is not collapsed into a single aggregated series

---

## 2. getTrendReport_withBalanceMetricAndGroupedSeries_returnsBalancePerGroup

### Why
Validates grouped BALANCE calculation logic.

Ensures:
- balance is calculated independently per group
- income/expense maps are matched using the same group key
- balance series are not mixed across categories/types

This protects one of the most complex parts of the trend aggregation logic.

---

## 3. getTrendReport_withBalanceMetric_reusesCachedIncomeAndExpenseQueries

### Why
Validates cache optimization inside `buildSeries()`.

Ensures:
- repeated metric requests do not trigger duplicate mapper calls
- BALANCE reuses already fetched INCOME/EXPENSE datasets
- performance regression does not occur in future refactors

---

## 4. getTrendReport_withComparisonPreviousPeriod_usesInclusiveDateRangeShift

### Why
Protects against regression of the previous off-by-one comparison bug.

Ensures:
- previous period length is inclusive
- Jan 1 → Jan 31 correctly maps to a 31-day comparison period
- comparison ranges stay aligned

---

## 5. getAggregatedReport_withZeroComparisonBalance_changePercentageIsNull

### Why
Validates safe percentage calculation behavior.

Ensures:
- division by zero is avoided
- comparison percentage returns `null`
- API does not produce invalid percentages or runtime exceptions

---

## 6. getTrendReport_withEmptyDbResult_returnsZeroFilledSeries

### Why
Validates zero-fill behavior when no DB rows exist.

Ensures:
- buckets are still generated
- chart timelines remain continuous
- frontend charts do not break on empty periods

---

## 7. getBudgetReport_withNullSpentValue_defaultsSpentToZero

### Why
Protects nullable DAO handling.

Ensures:
- null spending values do not break report generation
- service safely defaults to `BigDecimal.ZERO`
- remaining/progress calculations stay valid

---

## 8. getTrendReport_withWeekInterval_alignsBucketsToMonday

### Why
Validates consistency between:
- Kotlin bucket generation
- SQL WEEKDAY grouping logic

Ensures:
- weekly trend buckets align correctly
- transactions are grouped into expected weeks
- frontend charts do not shift unexpectedly

---

## 9. getAggregatedReport_withFilters_passesFiltersToCanonicalTotalsAndMainQuery

### Why
Protects the previously fixed filter inconsistency bug.

Ensures:
- totals query receives category/account/tag filters
- grouped rows and totals are calculated from identical datasets
- comparison totals remain consistent with visible report data

This is a high-value regression protection test.

---

## 10. getTrendReport_withTrendGroupByType_returnsSeparateSeriesPerTransactionType

### Why
Validates TYPE grouping support in trend reports.

Ensures:
- transaction types produce separate trend series
- SQL grouping and Kotlin mapping stay aligned
- grouped analytics work beyond category grouping