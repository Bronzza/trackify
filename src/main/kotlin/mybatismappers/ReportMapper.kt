package mybatismappers

import com.bananaleaf.childcare.trackify.model.mybatis.AggregatedDataRow
import com.bananaleaf.childcare.trackify.model.mybatis.AggregatedReportFilter
import com.bananaleaf.childcare.trackify.model.mybatis.TrendPointRow
import com.bananaleaf.childcare.trackify.model.mybatis.TrendReportFilter
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ReportMapper {

    fun selectAggregatedData(@Param("f") filter: AggregatedReportFilter): List<AggregatedDataRow>

    fun selectTrendSeries(@Param("f") filter: TrendReportFilter): List<TrendPointRow>
}
