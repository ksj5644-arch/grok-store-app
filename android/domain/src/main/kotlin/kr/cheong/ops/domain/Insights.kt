package kr.cheong.ops.domain

data class DailySales(val storeId: String, val date: String, val netSales: Long?, val laborCost: Long?)

data class Anomaly(
    val storeId: String,
    val kind: String,
    val message: String,
)

object SalesAnomaly {
    fun salesDrop(
        today: DailySales,
        sameWeekdayLastWeek: DailySales?,
        dropRatio: Double = 0.20,
    ): Anomaly? {
        val now = today.netSales ?: return null
        val prev = sameWeekdayLastWeek?.netSales ?: return null
        if (prev <= 0L) return null
        val drop = (prev - now).toDouble() / prev.toDouble()
        return if (drop >= dropRatio) {
            Anomaly(today.storeId, "sales_drop", "전주 같은 요일보다 매출이 ${"%.0f".format(drop * 100)}% 낮습니다")
        } else null
    }

    fun laborRatio(day: DailySales, threshold: Double = 0.30): Anomaly? {
        val sales = day.netSales ?: return null
        val labor = day.laborCost ?: return null
        if (sales <= 0L) return null
        val ratio = labor.toDouble() / sales.toDouble()
        return if (ratio > threshold) {
            Anomaly(day.storeId, "labor_ratio", "인건비율 ${"%.0f".format(ratio * 100)}% · 기준 ${"%.0f".format(threshold * 100)}% 초과")
        } else null
    }
}

data class ForecastPoint(
    val weekday: Int,
    val slot: String,
    val expectedSales: Long?,
    val suggestedStaff: Int?,
    val label: String = "추정치 · 참고용",
)

object SalesForecast {
    fun byWeekdaySlot(
        history: List<Triple<Int, String, Long>>,
        weatherAdjust: Double = 1.0,
    ): List<ForecastPoint> {
        val grouped = history.groupBy { it.first to it.second }
        return grouped.map { (key, rows) ->
            val avg = rows.map { it.third }.average()
            val adjusted = (avg * weatherAdjust).toLong()
            val staff = when {
                adjusted >= 800_000 -> 4
                adjusted >= 400_000 -> 3
                else -> 2
            }
            ForecastPoint(key.first, key.second, adjusted, staff)
        }.sortedWith(compareBy({ it.weekday }, { it.slot }))
    }
}

object StockRisk {
    fun isRisk(quantity: Long?, reorderPoint: Long?): Boolean {
        if (quantity == null || reorderPoint == null) return false
        return quantity <= reorderPoint
    }
}

object DeepLink {
    fun notice(storeId: String, noticeId: String) = "cheong://notice/$storeId/$noticeId"
    fun task(storeId: String, taskId: String) = "cheong://task/$storeId/$taskId"

    data class Target(val kind: String, val storeId: String, val id: String)

    fun parse(uri: String?): Target? {
        if (uri.isNullOrBlank()) return null
        val parts = uri.removePrefix("cheong://").split("/")
        if (parts.size != 3) return null
        if (parts[0] != "notice" && parts[0] != "task") return null
        return Target(parts[0], parts[1], parts[2])
    }
}
