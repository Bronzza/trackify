# Reporting Query Review & Refactoring Recommendations

Please analyze and improve the current MyBatis reporting queries and related DTO architecture.

The current implementation already provides a good MVP foundation, but several improvements are needed to make the reporting module scalable, extensible, and production-ready for future analytical features.

The recommendations below are ordered by implementation priority.

---

## 1. Fix DATETIME range filtering bug

Current implementation uses:

```sql
t.transaction_date BETWEEN #{startDate} AND #{endDate}
```

If `transaction_date` is stored as DATETIME/TIMESTAMP, transactions later in the day may be excluded unintentionally.

Example:
- endDate = `2025-01-31`
- transaction = `2025-01-31 15:00:00`

This may be excluded depending on parameter mapping.

Preferred approach:

```sql
t.transaction_date >= #{startDate}
AND t.transaction_date < DATE_ADD(#{endDate}, INTERVAL 1 DAY)
```

This change should be applied consistently across all reporting queries.

---

## 2. Add deterministic sorting

Aggregated queries currently lack explicit sorting.

Add:
- `ORDER BY SUM(t.amount) DESC`
- configurable sorting if needed later

This is especially important for:
- Top N reports
- category breakdown charts

---

## 3. Replace raw String parameters with enums

Avoid raw strings for:
- groupBy
- interval
- transaction types

Use enums consistently across:
- controllers
- services
- MyBatis mappers

Goal:
- type safety
- validation
- compile-time protection

---

## 4. Introduce filter DTOs for mapper methods

Current mapper signatures are becoming large and difficult to maintain.

Recommended:
- `AggregatedReportFilter`
- `TrendReportFilter`

These should encapsulate:
- date range
- grouping
- filters
- intervals
- sorting
- limits

Goal:
- cleaner signatures
- future extensibility
- easier validation
