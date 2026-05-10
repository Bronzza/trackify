package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.dto.report.AggregatedReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.BudgetReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendReportRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.Budget
import com.bananaleaf.childcare.trackify.model.entity.BudgetCategoryMapping
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.model.enums.ComparisonPeriod
import com.bananaleaf.childcare.trackify.model.enums.GroupByType
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.model.enums.ReportTransactionType
import com.bananaleaf.childcare.trackify.model.enums.TrendInterval
import com.bananaleaf.childcare.trackify.model.enums.TrendMetric
import com.bananaleaf.childcare.trackify.model.mybatis.AggregatedDataRow
import com.bananaleaf.childcare.trackify.model.mybatis.AggregatedReportFilter
import com.bananaleaf.childcare.trackify.model.mybatis.TrendPointRow
import com.bananaleaf.childcare.trackify.model.mybatis.TrendReportFilter
import com.bananaleaf.childcare.trackify.repository.BudgetCategoryMappingRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import mybatismappers.BudgetDaoMapper
import mybatismappers.ReportMapper
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.time.LocalDate

@ExtendWith(MockitoExtension::class)
class ReportServiceTest {

    @Mock lateinit var reportMapper: ReportMapper
    @Mock lateinit var budgetRepository: BudgetRepository
    @Mock lateinit var budgetCategoryMappingRepository: BudgetCategoryMappingRepository
    @Mock lateinit var budgetDaoMapper: BudgetDaoMapper

    @InjectMocks lateinit var reportService: ReportService

    private val user = User(id = 1L, email = "user@test.com", passwordHash = "hash",
        displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val org = Organization(id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = user, updatedBy = user)
    private val ORG_ID = org.id!!
    private val START = LocalDate.of(2026, 1, 1)
    private val END = LocalDate.of(2026, 3, 31)

    // Helper: income + expense rows returned by the TYPE-groupBy canonical totals query
    private fun typeRows(income: String = "1000", expense: String = "800") = listOf(
        AggregatedDataRow("INCOME", null, BigDecimal(income), 5),
        AggregatedDataRow("EXPENSE", null, BigDecimal(expense), 5)
    )

    private fun budget(id: Long, amount: BigDecimal = BigDecimal("500")) = Budget(
        id = id, organization = org, name = "Budget $id",
        budgetAmount = amount, startDate = START, endDate = END
    )

    private fun category(id: Long) = Category(
        id = id, organization = org, name = "Cat $id", type = CategoryType.EXPENSE
    )

    // ── getAggregatedReport ───────────────────────────────────────────────────

    @Test
    fun `getAggregatedReport_withTopN2And4Rows_returns2NamedGroupsAnd1OtherGroup`() {
        val categoryRows = listOf(
            AggregatedDataRow("Food", 1L, BigDecimal("400"), 4),
            AggregatedDataRow("Transport", 2L, BigDecimal("300"), 3),
            AggregatedDataRow("Entertainment", 3L, BigDecimal("200"), 2),
            AggregatedDataRow("Misc", 4L, BigDecimal("100"), 1),
        )
        whenever(reportMapper.selectAggregatedData(any())).thenAnswer { inv ->
            val f = inv.getArgument<AggregatedReportFilter>(0)
            if (f.groupBy == GroupByType.TYPE) typeRows() else categoryRows
        }

        val result = reportService.getAggregatedReport(ORG_ID,
            AggregatedReportRequestDTO(startDate = START, endDate = END, topN = 2), user)

        assertThat(result.groups).hasSize(3)
        assertThat(result.groups.count { !it.isOther }).isEqualTo(2)
        val other = result.groups.single { it.isOther }
        assertThat(other.groupKey).isEqualTo("Other")
        assertThat(other.amount).isEqualByComparingTo(BigDecimal("300")) // 200 + 100
    }

    @Test
    fun `getAggregatedReport_percentagesOfAllGroups_sumTo100`() {
        val categoryRows = listOf(
            AggregatedDataRow("A", 1L, BigDecimal("400"), 4),
            AggregatedDataRow("B", 2L, BigDecimal("300"), 3),
            AggregatedDataRow("C", 3L, BigDecimal("200"), 2),
            AggregatedDataRow("D", 4L, BigDecimal("100"), 1),
        )
        whenever(reportMapper.selectAggregatedData(any())).thenAnswer { inv ->
            val f = inv.getArgument<AggregatedReportFilter>(0)
            if (f.groupBy == GroupByType.TYPE) typeRows() else categoryRows
        }

        val result = reportService.getAggregatedReport(ORG_ID,
            AggregatedReportRequestDTO(startDate = START, endDate = END, topN = 2), user)

        assertThat(result.groups.sumOf { it.percentage }).isCloseTo(100.0, within(0.01))
    }

    @Test
    fun `getAggregatedReport_withTransactionTypeAll_passesNullTransactionTypeToMapper`() {
        val captor = argumentCaptor<AggregatedReportFilter>()
        whenever(reportMapper.selectAggregatedData(captor.capture())).thenReturn(emptyList())

        reportService.getAggregatedReport(ORG_ID,
            AggregatedReportRequestDTO(startDate = START, endDate = END, transactionType = ReportTransactionType.ALL),
            user)

        val mainFilter = captor.allValues.first { it.groupBy == GroupByType.CATEGORY }
        assertThat(mainFilter.transactionType).isNull()
    }

    @Test
    fun `getAggregatedReport_withComparePreviousPeriod_deltaEqualsCurrentMinusComparedNetBalance`() {
        // current: income=1200, expense=800 → net=400; comparison: income=1000, expense=900 → net=100; delta=300
        whenever(reportMapper.selectAggregatedData(any()))
            .thenReturn(typeRows("1200", "800"))
            .thenReturn(emptyList())
            .thenReturn(typeRows("1000", "900"))

        val result = reportService.getAggregatedReport(ORG_ID,
            AggregatedReportRequestDTO(startDate = START, endDate = END, compareWith = ComparisonPeriod.PREVIOUS_PERIOD),
            user)

        assertThat(result.totalsComparison).isNotNull
        assertThat(result.totalsComparison!!.deltaAmount).isEqualByComparingTo(BigDecimal("300"))
        assertThat(result.totalsComparison!!.currentAmount).isEqualByComparingTo(BigDecimal("400"))
        assertThat(result.totalsComparison!!.comparedAmount).isEqualByComparingTo(BigDecimal("100"))
    }

    @Test
    fun `getAggregatedReport_withSignChangeComparison_changePercentageIsNull`() {
        // current net = +400 (positive), comparison net = -100 (negative) → sign changed → null %
        whenever(reportMapper.selectAggregatedData(any()))
            .thenReturn(typeRows("1200", "800"))
            .thenReturn(emptyList())
            .thenReturn(typeRows("500", "600"))

        val result = reportService.getAggregatedReport(ORG_ID,
            AggregatedReportRequestDTO(startDate = START, endDate = END, compareWith = ComparisonPeriod.PREVIOUS_PERIOD),
            user)

        assertThat(result.totalsComparison!!.changePercentage).isNull()
    }

    @Test
    fun `getAggregatedReport_whenStartDateAfterEndDate_throwsValidationException`() {
        assertThrows<ValidationException> {
            reportService.getAggregatedReport(ORG_ID,
                AggregatedReportRequestDTO(startDate = END, endDate = START), user)
        }
    }

    @Test
    fun `getAggregatedReport_withZeroComparisonBalance_changePercentageIsNull`() {
        whenever(reportMapper.selectAggregatedData(any()))
            .thenReturn(typeRows("1200", "800"))
            .thenReturn(emptyList())
            .thenReturn(typeRows("500", "500")) // comparison net = 0

        val result = reportService.getAggregatedReport(ORG_ID,
            AggregatedReportRequestDTO(startDate = START, endDate = END, compareWith = ComparisonPeriod.PREVIOUS_PERIOD),
            user)

        assertThat(result.totalsComparison!!.changePercentage).isNull()
    }

    @Test
    fun `getAggregatedReport_withFilters_passesFiltersToCanonicalTotalsAndMainQuery`() {
        val captor = argumentCaptor<AggregatedReportFilter>()
        whenever(reportMapper.selectAggregatedData(captor.capture())).thenReturn(emptyList())

        reportService.getAggregatedReport(ORG_ID, AggregatedReportRequestDTO(
            startDate = START, endDate = END,
            categoryIds = listOf(3L), accountIds = listOf(2L), tagIds = listOf(1L)
        ), user)

        captor.allValues.forEach { f ->
            assertThat(f.categoryIds).containsExactly(3L)
            assertThat(f.accountIds).containsExactly(2L)
            assertThat(f.tagIds).containsExactly(1L)
        }
    }

    // ── getTrendReport ────────────────────────────────────────────────────────

    @Test
    fun `getTrendReport_withBalanceMetric_producesIncomeMinusExpensePerBucket`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenAnswer { inv ->
            val f = inv.getArgument<TrendReportFilter>(0)
            when {
                f.transactionTypes.contains(TrendMetric.INCOME) ->
                    listOf(TrendPointRow(jan1, BigDecimal("500"), null, null))
                else ->
                    listOf(TrendPointRow(jan1, BigDecimal("300"), null, null))
            }
        }

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.BALANCE)
        ), user)

        assertThat(result.series).hasSize(1)
        assertThat(result.series.first().metric).isEqualTo(TrendMetric.BALANCE)
        assertThat(result.series.first().points.first().amount).isEqualByComparingTo(BigDecimal("200")) // 500-300
    }

    @Test
    fun `getTrendReport_whenBucketMissingFromDbResult_producesZeroFilledPoint`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        val feb1 = LocalDate.of(2026, 2, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(
            listOf(TrendPointRow(jan1, BigDecimal("500"), null, null))
        )

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = feb1,
            interval = TrendInterval.MONTH,
            metrics = listOf(TrendMetric.INCOME)
        ), user)

        val series = result.series.first()
        assertThat(series.points).hasSize(2)
        assertThat(series.points.first { it.date == feb1 }.amount).isEqualByComparingTo(BigDecimal.ZERO)
    }

    @Test
    fun `getTrendReport_withMetricsSizeOf4_throwsValidationException`() {
        assertThrows<ValidationException> {
            reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
                startDate = START, endDate = END,
                interval = TrendInterval.MONTH,
                metrics = listOf(TrendMetric.INCOME, TrendMetric.EXPENSE, TrendMetric.BALANCE, TrendMetric.INCOME)
            ), user)
        }
    }

    @Test
    fun `getTrendReport_withIncomeAndExpenseMetrics_returnsTwoSeparateSeries`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenAnswer { inv ->
            val f = inv.getArgument<TrendReportFilter>(0)
            if (f.transactionTypes.contains(TrendMetric.INCOME))
                listOf(TrendPointRow(jan1, BigDecimal("1000"), null, null))
            else
                listOf(TrendPointRow(jan1, BigDecimal("800"), null, null))
        }

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.INCOME, TrendMetric.EXPENSE)
        ), user)

        assertThat(result.series).hasSize(2)
        assertThat(result.series.map { it.metric }).containsExactly(TrendMetric.INCOME, TrendMetric.EXPENSE)
    }

    @Test
    fun `getTrendReport_withBalanceAndIncome_fetchesEachMetricOnce`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(
            listOf(TrendPointRow(jan1, BigDecimal("500"), null, null))
        )

        reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.INCOME, TrendMetric.BALANCE)
        ), user)

        // INCOME cached; EXPENSE fetched once for BALANCE → 2 total mapper calls
        verify(reportMapper, times(2)).selectTrendSeries(any())
    }

    @Test
    fun `getTrendReport_whenStartDateAfterEndDate_throwsValidationException`() {
        assertThrows<ValidationException> {
            reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
                startDate = END, endDate = START,
                interval = TrendInterval.MONTH,
                metrics = listOf(TrendMetric.INCOME)
            ), user)
        }
    }

    @Test
    fun `getTrendReport_withTrendGroupByCategory_returnsSeparateSeriesPerCategory`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(listOf(
            TrendPointRow(jan1, BigDecimal("500"), 1L, "Education"),
            TrendPointRow(jan1, BigDecimal("300"), 2L, "Fuel")
        ))

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.EXPENSE),
            trendGroupBy = GroupByType.CATEGORY
        ), user)

        assertThat(result.series).hasSize(2)
        assertThat(result.series.map { it.groupLabel }).containsExactlyInAnyOrder("Education", "Fuel")
    }

    @Test
    fun `getTrendReport_withBalanceMetricAndGroupedSeries_returnsBalancePerGroup`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenAnswer { inv ->
            val f = inv.getArgument<TrendReportFilter>(0)
            if (f.transactionTypes.contains(TrendMetric.INCOME)) listOf(
                TrendPointRow(jan1, BigDecimal("500"), 1L, "Education"),
                TrendPointRow(jan1, BigDecimal("200"), 2L, "Fuel")
            ) else listOf(
                TrendPointRow(jan1, BigDecimal("300"), 1L, "Education"),
                TrendPointRow(jan1, BigDecimal("100"), 2L, "Fuel")
            )
        }

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.BALANCE),
            trendGroupBy = GroupByType.CATEGORY
        ), user)

        assertThat(result.series).hasSize(2)
        assertThat(result.series.first { it.groupLabel == "Education" }.points.first().amount)
            .isEqualByComparingTo(BigDecimal("200")) // 500-300
        assertThat(result.series.first { it.groupLabel == "Fuel" }.points.first().amount)
            .isEqualByComparingTo(BigDecimal("100")) // 200-100
    }

    @Test
    fun `getTrendReport_withBalanceMetric_reusesCachedIncomeAndExpenseQueries`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(
            listOf(TrendPointRow(jan1, BigDecimal("500"), null, null))
        )

        reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.INCOME, TrendMetric.EXPENSE, TrendMetric.BALANCE)
        ), user)

        // INCOME and EXPENSE each fetched once and cached; BALANCE reuses both → 2 total calls
        verify(reportMapper, times(2)).selectTrendSeries(any())
    }

    @Test
    fun `getTrendReport_withComparisonPreviousPeriod_usesInclusiveDateRangeShift`() {
        // Jan 1–31 (31 days inclusive) → previous period must be Dec 1–31 2025
        val jan1 = LocalDate.of(2026, 1, 1)
        val jan31 = LocalDate.of(2026, 1, 31)
        val dec1 = LocalDate.of(2025, 12, 1)
        val dec31 = LocalDate.of(2025, 12, 31)

        val captor = argumentCaptor<TrendReportFilter>()
        whenever(reportMapper.selectTrendSeries(captor.capture())).thenReturn(emptyList())

        reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan31,
            interval = TrendInterval.MONTH,
            metrics = listOf(TrendMetric.INCOME),
            compareWith = ComparisonPeriod.PREVIOUS_PERIOD
        ), user)

        val compFilter = captor.allValues.first { it.startDate == dec1 }
        assertThat(compFilter.endDate).isEqualTo(dec31)
    }

    @Test
    fun `getTrendReport_withEmptyDbResult_returnsZeroFilledSeries`() {
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(emptyList())

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = LocalDate.of(2026, 1, 1), endDate = LocalDate.of(2026, 3, 1),
            interval = TrendInterval.MONTH,
            metrics = listOf(TrendMetric.INCOME)
        ), user)

        val points = result.series.first().points
        assertThat(points).hasSize(3)
        points.forEach { assertThat(it.amount).isEqualByComparingTo(BigDecimal.ZERO) }
    }

    @Test
    fun `getTrendReport_withWeekInterval_alignsBucketsToMonday`() {
        // 2026-01-07 is a Wednesday; bucket must start at 2026-01-05 (Monday of that week)
        val wednesday = LocalDate.of(2026, 1, 7)
        val monday = LocalDate.of(2026, 1, 5)

        whenever(reportMapper.selectTrendSeries(any())).thenReturn(emptyList())

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = wednesday, endDate = wednesday,
            interval = TrendInterval.WEEK,
            metrics = listOf(TrendMetric.INCOME)
        ), user)

        assertThat(result.series.first().points).hasSize(1)
        assertThat(result.series.first().points.first().date).isEqualTo(monday)
    }

    @Test
    fun `getTrendReport_withTrendGroupByTypeAndIncomeMetric_returnsSingleIncomeSeries`() {
        // With metrics=[INCOME] and trendGroupBy=TYPE, SQL filters to INCOME only
        // — EXPENSE rows cannot be returned because the query has AND t.transaction_type IN ('INCOME')
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(listOf(
            TrendPointRow(jan1, BigDecimal("500"), null, "INCOME")
        ))

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.INCOME),
            trendGroupBy = GroupByType.TYPE
        ), user)

        assertThat(result.series).hasSize(1)
        assertThat(result.series.first().groupLabel).isEqualTo("INCOME")
        assertThat(result.series.first().points.first().amount).isEqualByComparingTo(BigDecimal("500"))
    }

    @Test
    fun `getTrendReport_withTrendGroupByTypeAndBothMetrics_returnsTwoTypeSeries`() {
        // With metrics=[INCOME, EXPENSE] and trendGroupBy=TYPE, each metric call returns one type row
        val jan1 = LocalDate.of(2026, 1, 1)
        whenever(reportMapper.selectTrendSeries(any())).thenAnswer { inv ->
            val f = inv.getArgument<TrendReportFilter>(0)
            if (f.transactionTypes.contains(TrendMetric.INCOME))
                listOf(TrendPointRow(jan1, BigDecimal("500"), null, "INCOME"))
            else
                listOf(TrendPointRow(jan1, BigDecimal("300"), null, "EXPENSE"))
        }

        val result = reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.INCOME, TrendMetric.EXPENSE),
            trendGroupBy = GroupByType.TYPE
        ), user)

        assertThat(result.series).hasSize(2)
        assertThat(result.series.map { it.groupLabel }).containsExactlyInAnyOrder("INCOME", "EXPENSE")
    }

    @Test
    fun `getTrendReport_withCategoryFilter_passesCategoryIdsToMapper`() {
        val jan1 = LocalDate.of(2026, 1, 1)
        val captor = argumentCaptor<TrendReportFilter>()
        whenever(reportMapper.selectTrendSeries(captor.capture())).thenReturn(emptyList())

        reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
            startDate = jan1, endDate = jan1,
            interval = TrendInterval.DAY,
            metrics = listOf(TrendMetric.INCOME),
            categoryId = 7L
        ), user)

        captor.allValues.forEach { f ->
            assertThat(f.categoryIds).containsExactly(7L)
        }
    }

    @Test
    fun `getTrendReport_withCustomComparisonAndMissingDates_throwsValidationException`() {
        whenever(reportMapper.selectTrendSeries(any())).thenReturn(emptyList())

        assertThrows<ValidationException> {
            reportService.getTrendReport(ORG_ID, TrendReportRequestDTO(
                startDate = START, endDate = END,
                interval = TrendInterval.MONTH,
                metrics = listOf(TrendMetric.INCOME),
                compareWith = ComparisonPeriod.CUSTOM,
                comparePeriodStart = null, // missing — must throw
                comparePeriodEnd = null
            ), user)
        }
    }

    @Test
    fun `getAggregatedReport_withCustomComparisonAndMissingDates_throwsValidationException`() {
        whenever(reportMapper.selectAggregatedData(any())).thenReturn(emptyList())

        assertThrows<ValidationException> {
            reportService.getAggregatedReport(ORG_ID, AggregatedReportRequestDTO(
                startDate = START, endDate = END,
                compareWith = ComparisonPeriod.CUSTOM,
                comparePeriodStart = null, // missing — must throw
                comparePeriodEnd = null
            ), user)
        }
    }

    // ── getBudgetReport ───────────────────────────────────────────────────────

    @Test
    fun `getBudgetReport_whenSpentExceedsBudget_setsIsOverBudgetTrueAndCorrectProgressPercentage`() {
        val b = budget(1L, BigDecimal("100"))
        whenever(budgetRepository.findByOrganizationId(ORG_ID)).thenReturn(listOf(b))
        whenever(budgetDaoMapper.selectBudgetSpending(1L, ORG_ID, START, END)).thenReturn(BigDecimal("150"))

        val progress = reportService.getBudgetReport(ORG_ID, BudgetReportRequestDTO(), user).budgets.first()

        assertThat(progress.isOverBudget).isTrue
        assertThat(progress.progressPercentage).isCloseTo(150.0, within(0.01))
        assertThat(progress.spentAmount).isEqualByComparingTo(BigDecimal("150"))
        assertThat(progress.remainingAmount).isEqualByComparingTo(BigDecimal("-50"))
    }

    @Test
    fun `getBudgetReport_whenSpentBelowBudget_setsIsOverBudgetFalseAndCorrectProgressPercentage`() {
        val b = budget(1L, BigDecimal("500"))
        whenever(budgetRepository.findByOrganizationId(ORG_ID)).thenReturn(listOf(b))
        whenever(budgetDaoMapper.selectBudgetSpending(1L, ORG_ID, START, END)).thenReturn(BigDecimal("125"))

        val progress = reportService.getBudgetReport(ORG_ID, BudgetReportRequestDTO(), user).budgets.first()

        assertThat(progress.isOverBudget).isFalse
        assertThat(progress.progressPercentage).isCloseTo(25.0, within(0.01))
    }

    @Test
    fun `getBudgetReport_withNoBudgetIds_loadsAllOrgBudgets`() {
        whenever(budgetRepository.findByOrganizationId(ORG_ID)).thenReturn(listOf(budget(1L)))
        whenever(budgetDaoMapper.selectBudgetSpending(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO)

        reportService.getBudgetReport(ORG_ID, BudgetReportRequestDTO(budgetIds = null), user)

        verify(budgetRepository).findByOrganizationId(ORG_ID)
        verify(budgetRepository, never()).findByOrganizationIdAndIdIn(any(), any())
    }

    @Test
    fun `getBudgetReport_withCategoryIdFilter_excludesBudgetsWithoutMatchingCategory`() {
        val b1 = budget(1L)
        val b2 = budget(2L)
        val cat3 = category(3L)
        val cat5 = category(5L)
        whenever(budgetRepository.findByOrganizationId(ORG_ID)).thenReturn(listOf(b1, b2))
        whenever(budgetCategoryMappingRepository.findByBudgetIdIn(any())).thenReturn(listOf(
            BudgetCategoryMapping(budget = b1, category = cat3),
            BudgetCategoryMapping(budget = b2, category = cat5)
        ))
        whenever(budgetDaoMapper.selectBudgetSpending(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO)

        val result = reportService.getBudgetReport(ORG_ID, BudgetReportRequestDTO(categoryIds = listOf(3L)), user)

        assertThat(result.budgets).hasSize(1)
        assertThat(result.budgets.first().budgetId).isEqualTo(1L)
    }

    @Test
    fun `getBudgetReport_withNullSpentValue_defaultsSpentToZero`() {
        whenever(budgetRepository.findByOrganizationId(ORG_ID)).thenReturn(listOf(budget(1L, BigDecimal("500"))))
        whenever(budgetDaoMapper.selectBudgetSpending(any(), any(), any(), any())).thenReturn(null)

        val progress = reportService.getBudgetReport(ORG_ID, BudgetReportRequestDTO(), user).budgets.first()

        assertThat(progress.spentAmount).isEqualByComparingTo(BigDecimal.ZERO)
        assertThat(progress.remainingAmount).isEqualByComparingTo(BigDecimal("500"))
        assertThat(progress.isOverBudget).isFalse
    }
}
