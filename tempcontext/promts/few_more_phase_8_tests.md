# Additional ReportService Test Improvements

## 1. Fix inconsistent TYPE-grouped trend test

### Test

`getTrendReport_withTrendGroupByType_returnsSeparateSeriesPerTransactionType`

### What to fix

Current test setup is inconsistent with actual query behavior.

The request uses:

```kotlin
metrics = listOf(TrendMetric.INCOME)
trendGroupBy = GroupByType.TYPE
```

but mocked mapper response returns both:

* INCOME
* EXPENSE

In real SQL execution, this cannot happen because the query filters transaction types using:

```sql
AND t.transaction_type IN ('INCOME')
```

As a result:

* EXPENSE rows would never be returned from the database.

Fix options:

* Preferred: mock only INCOME rows and expect a single series
* Alternative: request both INCOME and EXPENSE metrics if multi-type grouping is intended

### Why

The current test validates impossible runtime behavior.

This creates:

* misleading test coverage
* false confidence in query behavior
* risk of hiding real filtering regressions

Tests should always reflect realistic database responses.

---

## 2. Add trend category-filter propagation test

### Test to add

`getTrendReport_withCategoryFilter_passesCategoryIdsToMapper`

### What to test

Verify that:

* category filters from request DTO
* are correctly propagated into `TrendReportFilter`
* and passed to the mapper layer

Suggested assertions:

* mapper called with expected categoryIds
* filter values preserved correctly

### Why

Filter propagation bugs are very common during:

* DTO refactors
* mapper refactors
* query rewrites
* report feature expansion

This test protects:

* report correctness
* filtering consistency
* regression safety

It is especially important because aggregated reports already have similar coverage and trend reports should maintain the same guarantees.

---

## 3. Add CUSTOM comparison validation test

### Test to add

`getTrendReport_withCustomComparisonAndMissingDates_throwsValidationException`

(aggregated-report equivalent can also be added)

### What to test

Verify that:

* when `compareWith = CUSTOM`
* but either:

    * comparePeriodStart
    * comparePeriodEnd
* is missing

the service throws `ValidationException`.

### Why

CUSTOM comparison depends on explicit date boundaries.

Without validation:

* runtime behavior becomes ambiguous
* invalid queries may execute
* future refactors could silently remove validation logic

This is a high-value validation regression test because it protects API contract correctness and prevents invalid reporting states.
