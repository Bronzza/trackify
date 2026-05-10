package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.dto.report.AggregatedGroupDTO
import com.bananaleaf.childcare.trackify.model.dto.report.AggregatedReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.AggregatedReportResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.report.BudgetProgressDTO
import com.bananaleaf.childcare.trackify.model.dto.report.BudgetReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.BudgetReportResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.report.ComparisonValuesDTO
import com.bananaleaf.childcare.trackify.model.dto.report.DateRangeDTO
import com.bananaleaf.childcare.trackify.model.dto.report.ReportDataPointDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendPointDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendReportResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendSeriesDTO
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.ComparisonPeriod
import com.bananaleaf.childcare.trackify.model.enums.GroupByType
import com.bananaleaf.childcare.trackify.model.enums.ReportTransactionType
import com.bananaleaf.childcare.trackify.model.enums.TrendInterval
import com.bananaleaf.childcare.trackify.model.enums.TrendMetric
import com.bananaleaf.childcare.trackify.model.mybatis.AggregatedReportFilter
import com.bananaleaf.childcare.trackify.model.mybatis.TrendReportFilter
import com.bananaleaf.childcare.trackify.repository.BudgetCategoryMappingRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import mybatismappers.BudgetDaoMapper
import mybatismappers.ReportMapper
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

@Service
class ReportService(
    private val reportMapper: ReportMapper,
    private val budgetRepository: BudgetRepository,
    private val budgetCategoryMappingRepository: BudgetCategoryMappingRepository,
    private val budgetDaoMapper: BudgetDaoMapper,
    private val orgUserMappingRepository: OrganizationUserMappingRepository
) {

    fun getAggregatedReport(
        orgId: Long,
        request: AggregatedReportRequestDTO,
        currentUser: User
    ): AggregatedReportResponseDTO {
        requireMembership(orgId, currentUser)
        if (request.startDate > request.endDate) {
            throw ValidationException("startDate must not be after endDate")
        }

        val activeAccountIds = request.accountIds.ifEmpty { null }
        val activeCategoryIds = request.categoryIds.ifEmpty { null }
        val activeTagIds = request.tagIds.ifEmpty { null }

        val (totalIncome, totalExpenses) = fetchCanonicalTotals(orgId, request.startDate, request.endDate, activeAccountIds, activeCategoryIds, activeTagIds)
        val netBalance = totalIncome - totalExpenses

        val resolvedType = if (request.transactionType == ReportTransactionType.ALL) null else request.transactionType
        val mainFilter = AggregatedReportFilter(
            orgId = orgId,
            startDate = request.startDate,
            endDate = request.endDate,
            groupBy = request.groupBy,
            transactionType = resolvedType,
            accountIds = activeAccountIds,
            categoryIds = activeCategoryIds,
            tagIds = activeTagIds
        )
        val rows = reportMapper.selectAggregatedData(mainFilter)

        val rowsTotal = rows.fold(BigDecimal.ZERO) { acc, r -> acc + r.total }
        val groups = bucketRows(rows, request.topN, rowsTotal)

        val totalsComparison = request.compareWith?.let { compareWith ->
            val (compStart, compEnd) = resolveComparisonRange(
                request.startDate, request.endDate, compareWith,
                request.comparePeriodStart, request.comparePeriodEnd
            )
            val (compIncome, compExpenses) = fetchCanonicalTotals(orgId, compStart, compEnd, activeAccountIds, activeCategoryIds, activeTagIds)
            val compNetBalance = compIncome - compExpenses
            val delta = netBalance - compNetBalance
            // Return null for zero base (division undefined) and sign changes (percentage is misleading
            // when a balance crosses zero — deltaAmount alone conveys the direction in those cases)
            val changePct = when {
                compNetBalance.compareTo(BigDecimal.ZERO) == 0 -> null
                netBalance.signum() != compNetBalance.signum() -> null
                else -> delta.divide(compNetBalance.abs(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal("100")).toDouble()
            }
            ComparisonValuesDTO(netBalance, compNetBalance, delta, changePct)
        }

        return AggregatedReportResponseDTO(
            organizationId = orgId,
            dateRange = DateRangeDTO(request.startDate, request.endDate),
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            netBalance = netBalance,
            groups = groups,
            totalsComparison = totalsComparison
        )
    }

    fun getTrendReport(
        orgId: Long,
        request: TrendReportRequestDTO,
        currentUser: User
    ): TrendReportResponseDTO {
        requireMembership(orgId, currentUser)
        if (request.metrics.size !in 1..3) {
            throw ValidationException("metrics must contain between 1 and 3 items")
        }
        if (request.startDate > request.endDate) {
            throw ValidationException("startDate must not be after endDate")
        }

        val categoryIds = request.categoryId?.let { listOf(it) }
        val buckets = generateBuckets(request.startDate, request.endDate, request.interval)
        val series = buildSeries(orgId, request.startDate, request.endDate, request.interval, request.trendGroupBy, request.metrics, categoryIds, buckets)

        val comparisonSeries = request.compareWith?.let { compareWith ->
            val (compStart, compEnd) = resolveComparisonRange(
                request.startDate, request.endDate, compareWith,
                request.comparePeriodStart, request.comparePeriodEnd
            )
            val compBuckets = generateBuckets(compStart, compEnd, request.interval)
            buildSeries(orgId, compStart, compEnd, request.interval, request.trendGroupBy, request.metrics, categoryIds, compBuckets)
        }

        return TrendReportResponseDTO(
            organizationId = orgId,
            dateRange = DateRangeDTO(request.startDate, request.endDate),
            interval = request.interval,
            series = series,
            comparisonSeries = comparisonSeries
        )
    }

    fun getBudgetReport(
        orgId: Long,
        request: BudgetReportRequestDTO,
        currentUser: User
    ): BudgetReportResponseDTO {
        requireMembership(orgId, currentUser)

        val budgets = if (!request.budgetIds.isNullOrEmpty()) {
            budgetRepository.findByOrganizationIdAndIdIn(orgId, request.budgetIds)
        } else {
            budgetRepository.findByOrganizationId(orgId)
        }

        val filteredBudgets = if (!request.categoryIds.isNullOrEmpty()) {
            val budgetIds = budgets.map { it.id!! }
            val mappings = budgetCategoryMappingRepository.findByBudgetIdIn(budgetIds)
            val matchingBudgetIds = mappings
                .filter { it.category.id in request.categoryIds }
                .map { it.budget.id!! }
                .toSet()
            budgets.filter { it.id in matchingBudgetIds }
        } else {
            budgets
        }

        val progress = filteredBudgets.map { budget ->
            val spent = budgetDaoMapper.selectBudgetSpending(
                budget.id!!, orgId, budget.startDate, budget.endDate ?: LocalDate.now()
            ) ?: BigDecimal.ZERO
            val remaining = budget.budgetAmount - spent
            // progressPercentage is intentionally uncapped — values above 100 signal overruns
            // that the client should highlight. `isOverBudget` is the explicit boolean flag.
            val percentage = if (budget.budgetAmount.compareTo(BigDecimal.ZERO) != 0) {
                spent.divide(budget.budgetAmount, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal("100")).toDouble()
            } else 0.0
            BudgetProgressDTO(
                budgetId = budget.id!!,
                budgetName = budget.name,
                budgetAmount = budget.budgetAmount,
                spentAmount = spent,
                remainingAmount = remaining,
                progressPercentage = percentage,
                isOverBudget = spent > budget.budgetAmount,
                startDate = budget.startDate,
                endDate = budget.endDate,
                periodType = budget.periodType
            )
        }

        return BudgetReportResponseDTO(organizationId = orgId, budgets = progress)
    }

    private fun fetchCanonicalTotals(
        orgId: Long, startDate: LocalDate, endDate: LocalDate,
        accountIds: List<Long>?, categoryIds: List<Long>?, tagIds: List<Long>?
    ): Pair<BigDecimal, BigDecimal> {
        val incomeFilter = AggregatedReportFilter(orgId, startDate, endDate, GroupByType.NONE, ReportTransactionType.INCOME, accountIds, categoryIds, tagIds)
        val expenseFilter = AggregatedReportFilter(orgId, startDate, endDate, GroupByType.NONE, ReportTransactionType.EXPENSE, accountIds, categoryIds, tagIds)
        val income = reportMapper.selectAggregatedData(incomeFilter).firstOrNull()?.total ?: BigDecimal.ZERO
        val expenses = reportMapper.selectAggregatedData(expenseFilter).firstOrNull()?.total ?: BigDecimal.ZERO
        return income to expenses
    }

    private fun bucketRows(
        rows: List<com.bananaleaf.childcare.trackify.model.mybatis.AggregatedDataRow>,
        topN: Int?,
        rowsTotal: BigDecimal
    ): List<AggregatedGroupDTO> {
        fun toDTO(label: String, groupId: Long?, total: BigDecimal, count: Int, isOther: Boolean): AggregatedGroupDTO {
            val pct = if (rowsTotal.compareTo(BigDecimal.ZERO) != 0) {
                total.divide(rowsTotal, 4, RoundingMode.HALF_UP).multiply(BigDecimal("100")).toDouble()
            } else 0.0
            return AggregatedGroupDTO(label, groupId, total, pct, count, isOther, ReportDataPointDTO(label, total, null, null))
        }

        return if (topN != null && rows.size > topN) {
            val named = rows.take(topN).map { toDTO(it.label, it.groupId, it.total, it.count.toInt(), false) }
            val other = rows.drop(topN)
            val otherTotal = other.fold(BigDecimal.ZERO) { acc, r -> acc + r.total }
            val otherCount = other.sumOf { it.count }.toInt()
            named + toDTO("Other", null, otherTotal, otherCount, true)
        } else {
            rows.map { toDTO(it.label, it.groupId, it.total, it.count.toInt(), false) }
        }
    }

    private fun buildSeries(
        orgId: Long, startDate: LocalDate, endDate: LocalDate,
        interval: TrendInterval, trendGroupBy: GroupByType,
        metrics: List<TrendMetric>, categoryIds: List<Long>?,
        buckets: List<LocalDate>
    ): List<TrendSeriesDTO> {
        val result = mutableListOf<TrendSeriesDTO>()
        for (metric in metrics) {
            when (metric) {
                TrendMetric.INCOME, TrendMetric.EXPENSE -> {
                    val grouped = fetchGroupedByPeriod(orgId, startDate, endDate, interval, trendGroupBy, listOf(metric), categoryIds)
                    grouped.forEach { (key, periodMap) ->
                        result.add(TrendSeriesDTO(metric, key.first, key.second, zeroFill(periodMap, buckets)))
                    }
                }
                TrendMetric.BALANCE -> {
                    val incomeMaps = fetchGroupedByPeriod(orgId, startDate, endDate, interval, trendGroupBy, listOf(TrendMetric.INCOME), categoryIds)
                    val expenseMaps = fetchGroupedByPeriod(orgId, startDate, endDate, interval, trendGroupBy, listOf(TrendMetric.EXPENSE), categoryIds)
                    // Sort by groupLabel then groupId for deterministic series ordering across income/expense union
                    val allGroupKeys = (incomeMaps.keys + expenseMaps.keys).toSet()
                        .sortedWith { a, b ->
                            val labelCmp = (a.second ?: "").compareTo(b.second ?: "")
                            if (labelCmp != 0) labelCmp else (a.first ?: Long.MAX_VALUE).compareTo(b.first ?: Long.MAX_VALUE)
                        }
                    allGroupKeys.forEach { key ->
                        val incomeMap = incomeMaps[key] ?: emptyMap()
                        val expenseMap = expenseMaps[key] ?: emptyMap()
                        val points = buckets.map { bucket ->
                            val balance = (incomeMap[bucket] ?: BigDecimal.ZERO) - (expenseMap[bucket] ?: BigDecimal.ZERO)
                            TrendPointDTO(bucket, balance, ReportDataPointDTO(bucket.toString(), balance, null, null))
                        }
                        result.add(TrendSeriesDTO(TrendMetric.BALANCE, key.first, key.second, points))
                    }
                }
            }
        }
        return result
    }

    private fun fetchGroupedByPeriod(
        orgId: Long, startDate: LocalDate, endDate: LocalDate,
        interval: TrendInterval, trendGroupBy: GroupByType,
        transactionTypes: List<TrendMetric>, categoryIds: List<Long>?
    ): Map<Pair<Long?, String?>, Map<LocalDate, BigDecimal>> {
        val filter = TrendReportFilter(orgId, startDate, endDate, interval, transactionTypes, categoryIds, trendGroupBy)
        return reportMapper.selectTrendSeries(filter)
            .groupBy { Pair(it.groupId, it.groupLabel) }
            .mapValues { (_, rows) -> rows.associateBy({ it.period }, { it.total }) }
    }

    private fun zeroFill(periodMap: Map<LocalDate, BigDecimal>, buckets: List<LocalDate>): List<TrendPointDTO> {
        return buckets.map { bucket ->
            val total = periodMap[bucket] ?: BigDecimal.ZERO
            TrendPointDTO(bucket, total, ReportDataPointDTO(bucket.toString(), total, null, null))
        }
    }

    private fun generateBuckets(startDate: LocalDate, endDate: LocalDate, interval: TrendInterval): List<LocalDate> {
        val buckets = mutableListOf<LocalDate>()
        var current = when (interval) {
            TrendInterval.DAY -> startDate
            TrendInterval.WEEK -> startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            TrendInterval.MONTH -> startDate.withDayOfMonth(1)
            TrendInterval.QUARTER -> startDate.withMonth(((startDate.monthValue - 1) / 3) * 3 + 1).withDayOfMonth(1)
        }
        while (!current.isAfter(endDate)) {
            buckets.add(current)
            current = when (interval) {
                TrendInterval.DAY -> current.plusDays(1)
                TrendInterval.WEEK -> current.plusWeeks(1)
                TrendInterval.MONTH -> current.plusMonths(1)
                TrendInterval.QUARTER -> current.plusMonths(3)
            }
        }
        return buckets
    }

    private fun resolveComparisonRange(
        currentStart: LocalDate, currentEnd: LocalDate,
        compareWith: ComparisonPeriod,
        comparePeriodStart: LocalDate?, comparePeriodEnd: LocalDate?
    ): Pair<LocalDate, LocalDate> {
        return when (compareWith) {
            ComparisonPeriod.PREVIOUS_PERIOD -> {
                // Use inclusive period length: Jan 1–31 = 31 days, so shift back 31 days
                val periodLengthDays = ChronoUnit.DAYS.between(currentStart, currentEnd) + 1
                val compEnd = currentStart.minusDays(1)
                compEnd.minusDays(periodLengthDays - 1) to compEnd
            }
            ComparisonPeriod.PREVIOUS_YEAR -> {
                currentStart.minusYears(1) to currentEnd.minusYears(1)
            }
            ComparisonPeriod.CUSTOM -> {
                if (comparePeriodStart == null || comparePeriodEnd == null) {
                    throw ValidationException("comparePeriodStart and comparePeriodEnd are required for CUSTOM comparison")
                }
                comparePeriodStart to comparePeriodEnd
            }
        }
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!orgUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
