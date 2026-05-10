package mybatismappers

import java.math.BigDecimal
import java.time.LocalDate

data class TrendPointRow(
    val period: LocalDate,
    val total: BigDecimal,
    val groupId: Long?,
    val groupLabel: String?
)
