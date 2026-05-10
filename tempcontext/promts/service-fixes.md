# Reporting Module Review — Bugs vs Improvements

## Bugs (Incorrect Logic / Incorrect Behavior)

### 1. Aggregated totals and comparison totals ignore active filters

Current implementation calculates:
- total income
- total expenses
- comparison totals

without applying:
- category filters
- account filters
- tag filters

As a result:
- grouped report data reflects filters
- totals/comparison values reflect all organization transactions

This creates inconsistent and misleading report responses.

---

### 2. Potential cross-organization data leak in budget spending query

`budgetDaoMapper.selectBudgetSpending(...)` does not receive `orgId`.

If the underlying query also lacks organization filtering:
- budget spending may include transactions from other organizations

This is a critical multi-tenant security issue and must be verified/fixed.

---

### 3. Previous-period comparison range has off-by-one logic

Current implementation:

```kotlin
ChronoUnit.DAYS.between(currentStart, currentEnd)
```

returns an exclusive duration.

Example:
- Jan 1 → Jan 31
  returns:
- 30 days instead of 31

As a result:
- comparison ranges may shift incorrectly
- previous-period comparisons may not align correctly

---

### 4. Trend reports cannot support grouped/multi-series trends

Current trend query always returns:

```kotlin
groupId = null
groupLabel = null
```

This prevents:
- category comparison trends
- multi-line charts
- grouped trend analytics

The current implementation only supports a single aggregated timeline.

---

## Improvements (Current Logic Works but Can Be Better)

### 1. Define “Balance” semantics explicitly

Current implementation calculates:

```text
balance = income - expense
```

This represents:
- period net change

NOT:
- running account balance

Both approaches are valid, but the product behavior should be explicitly defined.

---

### 2. Define transfer handling semantics

Transfers are currently excluded from all reporting calculations.

This is internally consistent, but product expectations may differ depending on:
- whether reports represent cash flow
- whether transfers should affect balances
- whether transfers should appear separately

The desired behavior should be explicitly defined.

---

### 3. Improve comparison percentage handling for negative values

Current percentage comparison logic uses:

```kotlin
compNetBalance.abs()
```

This can produce mathematically correct but semantically confusing results for:
- negative-to-positive transitions
- positive-to-negative transitions

Example:
- `-100 → +50`

Financial reporting often requires special handling for sign changes.
