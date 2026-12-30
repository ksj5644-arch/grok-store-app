package kr.cheong.ops.domain

/**
 * 근무표 표시용 공휴일 목록입니다. 음력 명절은 해마다 바뀌므로 설정으로 교체해야 합니다.
 * 아래 날짜는 예시 달력이며 관공서 공고와 대조하기 전에는 확정값으로 쓰지 마세요.
 */
object KoreanHolidays {
    val SAMPLE_2026: Map<String, String> = mapOf(
        "2026-01-01" to "신정",
        "2026-02-16" to "설날 연휴",
        "2026-02-17" to "설날",
        "2026-02-18" to "설날 연휴",
        "2026-03-01" to "삼일절",
        "2026-03-02" to "삼일절 대체공휴일",
        "2026-05-05" to "어린이날",
        "2026-05-24" to "부처님오신날",
        "2026-05-25" to "부처님오신날 대체공휴일",
        "2026-06-06" to "현충일",
        "2026-08-15" to "광복절",
        "2026-08-17" to "광복절 대체공휴일",
        "2026-09-24" to "추석 연휴",
        "2026-09-25" to "추석",
        "2026-09-26" to "추석 연휴",
        "2026-10-03" to "개천절",
        "2026-10-05" to "개천절 대체공휴일",
        "2026-10-09" to "한글날",
        "2026-12-25" to "성탄절",
    )

    fun name(date: String, calendar: Map<String, String> = SAMPLE_2026): String? = calendar[date]

    fun isHoliday(date: String, calendar: Map<String, String> = SAMPLE_2026): Boolean =
        calendar.containsKey(date)
}
