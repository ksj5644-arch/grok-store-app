package kr.cheong.ops.domain

/**
 * 근로 관련 계산은 모두 추정치입니다. 실제 급여·법적 판단에 쓰지 마세요.
 * 최저임금은 [LaborConfig]로 연도별 설정합니다.
 */
data class LaborConfig(
    val minimumWageByYear: Map<Int, Long>,
    val weeklyHolidayHours: Double = 15.0,
    val weeklyHourLimit: Double = 52.0,
    val nightStartHour: Int = 22,
    val nightEndHour: Int = 6,
)

data class ShiftSlice(
    val date: String,
    val start: String,
    val end: String,
    val breakMinutes: Int,
)

data class LaborEstimate(
    val workedMinutes: Int,
    val paidMinutes: Int,
    val requiredBreakMinutes: Int,
    val breakWarning: String?,
    val night: Boolean,
    val overtime: Boolean,
    val weeklyHolidayEligible: Boolean,
    val weeklyHours: Double,
    val weeklyLimitWarning: String?,
    val estimatedPayWon: Long?,
    val label: String = "추정치 · 실제 급여와 다를 수 있습니다",
)

object LaborRules {
    fun minimumWage(year: Int, config: LaborConfig): Long? = config.minimumWageByYear[year]

    fun parseMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        require(parts.size == 2)
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    fun spanMinutes(start: String, end: String): Int {
        val s = parseMinutes(start)
        var e = parseMinutes(end)
        if (e <= s) e += 24 * 60
        return e - s
    }

    fun requiredBreakMinutes(workedMinutes: Int): Int = when {
        workedMinutes >= 8 * 60 -> 60
        workedMinutes >= 4 * 60 -> 30
        else -> 0
    }

    fun breakWarning(workedMinutes: Int, givenBreak: Int): String? {
        val need = requiredBreakMinutes(workedMinutes)
        return if (givenBreak < need) "휴게 ${need}분 필요 · 입력 ${givenBreak}분" else null
    }

    fun isNight(start: String, end: String, config: LaborConfig): Boolean {
        val s = parseMinutes(start)
        var e = parseMinutes(end)
        if (e <= s) e += 24 * 60
        val nightStart = config.nightStartHour * 60
        val nightEnd = config.nightEndHour * 60
        var t = s
        while (t < e) {
            val minuteOfDay = t % (24 * 60)
            if (minuteOfDay >= nightStart || minuteOfDay < nightEnd) return true
            t += 15
        }
        return false
    }

    fun weeklyHours(shifts: List<ShiftSlice>): Double =
        shifts.sumOf { (spanMinutes(it.start, it.end) - it.breakMinutes).coerceAtLeast(0) } / 60.0

    fun weeklyHolidayEligible(weeklyHours: Double, config: LaborConfig): Boolean =
        weeklyHours + 1e-9 >= config.weeklyHolidayHours

    fun isOvertime(dailyPaidMinutes: Int, weeklyHours: Double): Boolean =
        dailyPaidMinutes > 8 * 60 || weeklyHours > 40.0

    fun estimate(
        shifts: List<ShiftSlice>,
        year: Int,
        config: LaborConfig,
    ): LaborEstimate {
        val worked = shifts.sumOf { spanMinutes(it.start, it.end) }
        val breaks = shifts.sumOf { it.breakMinutes }
        val paid = (worked - breaks).coerceAtLeast(0)
        val required = shifts.sumOf { requiredBreakMinutes(spanMinutes(it.start, it.end)) }
        val warning = shifts.mapNotNull {
            breakWarning(spanMinutes(it.start, it.end), it.breakMinutes)
        }.firstOrNull()
        val hours = weeklyHours(shifts)
        val wage = minimumWage(year, config)
        val pay = wage?.let { (hours * it).toLong() }
        val limit = if (hours > config.weeklyHourLimit) {
            "주 ${"%.1f".format(hours)}시간 · 한도 ${config.weeklyHourLimit.toInt()}시간 초과 경고"
        } else null
        return LaborEstimate(
            workedMinutes = worked,
            paidMinutes = paid,
            requiredBreakMinutes = required,
            breakWarning = warning,
            night = shifts.any { isNight(it.start, it.end, config) },
            overtime = shifts.any { isOvertime(spanMinutes(it.start, it.end) - it.breakMinutes, hours) },
            weeklyHolidayEligible = weeklyHolidayEligible(hours, config),
            weeklyHours = hours,
            weeklyLimitWarning = limit,
            estimatedPayWon = pay,
        )
    }
}
