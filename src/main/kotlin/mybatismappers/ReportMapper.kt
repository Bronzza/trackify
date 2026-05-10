package mybatismappers

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import java.time.LocalDate

@Mapper
interface ReportMapper {

    fun selectAggregatedData(
        @Param("orgId") orgId: Long,
        @Param("startDate") startDate: LocalDate,
        @Param("endDate") endDate: LocalDate,
        @Param("groupBy") groupBy: String,
        @Param("transactionType") transactionType: String?,
        @Param("accountIds") accountIds: List<Long>?,
        @Param("categoryIds") categoryIds: List<Long>?,
        @Param("tagIds") tagIds: List<Long>?
    ): List<AggregatedDataRow>

    fun selectTrendSeries(
        @Param("orgId") orgId: Long,
        @Param("startDate") startDate: LocalDate,
        @Param("endDate") endDate: LocalDate,
        @Param("interval") interval: String,
        @Param("transactionTypes") transactionTypes: List<String>,
        @Param("categoryIds") categoryIds: List<Long>?
    ): List<TrendPointRow>
}
