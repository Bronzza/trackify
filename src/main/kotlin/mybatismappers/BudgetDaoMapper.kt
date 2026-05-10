package mybatismappers

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import java.math.BigDecimal
import java.time.LocalDate

@Mapper
interface BudgetDaoMapper {

    fun selectBudgetSpending(
        @Param("budgetId") budgetId: Long,
        @Param("orgId") orgId: Long,
        @Param("startDate") startDate: LocalDate,
        @Param("endDate") endDate: LocalDate
    ): BigDecimal?
}
