# Fix Trend Reporting Architecture to Support Grouped / Multi-Series Trends

## Problem

Current trend reporting implementation only supports a single aggregated timeline per query.

The SQL currently returns:

```sql
NULL AS groupId,
NULL AS groupLabel
```

and groups only by:

```sql
GROUP BY period
```

As a result:

* trend reports can only produce one line per query
* category comparison trends are impossible
* multi-line charts are impossible
* grouped trend analytics are unsupported

Examples that currently cannot be implemented correctly:

* Education vs Entertainment expense trends
* Income category comparisons
* Multiple categories on the same timeline
* Comparing several spending groups simultaneously

Current workaround would require:

* multiple DB calls from service layer
* manual merging of results
* increased DB load
* more complicated service logic
* poorer scalability

---

## Required Fix

Redesign trend reporting query and response model to support grouped trend series directly from SQL.

The query should support:

* grouping by category
* grouping by transaction type
* optional no-grouping mode
* multiple categoryIds in one request

Instead of returning a single aggregated series, SQL should return rows like:

```text
period | groupId | groupLabel | total
```

Example:

```text
2026-01-01 | 1 | Education | 500
2026-01-01 | 2 | Fuel       | 300
2026-02-01 | 1 | Education | 700
2026-02-01 | 2 | Fuel       | 250
```

The mapper response object should include:

* period
* groupId
* groupLabel
* total

Example DTO:

```kotlin
data class TrendPointRow(
    val period: LocalDate,
    val total: BigDecimal,
    val groupId: Long?,
    val groupLabel: String?
)
```

The SQL should dynamically support:

* GROUP BY period
* GROUP BY period + category
* GROUP BY period + transaction type

The service layer should then:

* group rows by groupId/groupLabel
* build separate TrendSeriesDTO objects
* generate multiple chart series from one DB query

The goal is:

* one query for multi-line trends
* scalable grouped trend reporting
* reusable reporting primitives
* support for advanced analytics and charting
* reduced DB round trips
* cleaner service logic
