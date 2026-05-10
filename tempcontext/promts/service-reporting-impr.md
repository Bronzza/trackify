# Reporting Module Review — Improvements

## Improvements (Current Logic Works but Can Be Better)

### 1. Improve comparison percentage handling for negative values

Current percentage comparison logic uses:

```kotlin
compNetBalance.abs()
```

This can produce mathematically correct but semantically confusing results for:

* negative-to-positive transitions
* positive-to-negative transitions

Example:

* `-100 → +50`

Financial reporting often requires special handling for sign changes.

---

### 2. Handle uncategorized trend grouping explicitly

Current grouped trend implementation uses:

```sql
LEFT JOIN Category c
```

Transactions without category assignment may therefore produce:

```text
groupId = null
groupLabel = null
```

This can create:

* unnamed chart series
* ambiguous grouping behavior
* inconsistent frontend rendering

Possible improvements:

* explicit “Uncategorized” label
* configurable uncategorized handling
* filtering strategy for null categories

---

### 3. Clarify/report handling for very large budget overruns

Current implementation allows progress percentages above 100%.

Example:

* budget = 100
* spent = 10000
* progress = 10000%

This is mathematically correct but may require:

* UI handling
* capping
* special formatting

depending on product expectations.

---

### 4. Consider deterministic ordering for grouped trend series

Current SQL ordering:

```sql
ORDER BY period
```

with optional secondary grouping may not guarantee fully deterministic ordering of:

* grouped series
* chart legends
* frontend rendering

This is not logically incorrect but may create:

* inconsistent chart ordering
* unstable UI presentation
* difficult snapshot testing

Possible improvement:

* explicit secondary ordering by `groupLabel` or `groupId`

---
