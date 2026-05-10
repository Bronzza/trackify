package mybatismappers

import java.math.BigDecimal

data class AggregatedDataRow(
    val label: String,
    val groupId: Long?,
    val total: BigDecimal,
    val count: Long
)
