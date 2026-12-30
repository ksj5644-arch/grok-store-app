package kr.cheong.ops.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object KoreaTime {
    val ZONE: ZoneId = ZoneId.of("Asia/Seoul")
    private val STAMP = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.KOREA)

    fun format(instant: Instant?): String =
        if (instant == null) "시각 미확인" else STAMP.format(instant.atZone(ZONE))

    fun today(): String = java.time.LocalDate.now(ZONE).toString()
}

data class DataStatus(
    val freshness: DataFreshness,
    val updatedAt: Instant?,
    val badge: String,
    val updatedLabel: String,
) {
    companion object {
        const val STALE_AFTER_MS = 60 * 60 * 1000L

        fun of(
            verified: Boolean,
            refreshing: Boolean,
            updatedAt: Instant?,
            now: Instant = Instant.now(),
        ): DataStatus {
            val freshness = when {
                refreshing -> DataFreshness.REFRESHING
                !verified || updatedAt == null -> DataFreshness.UNVERIFIED
                Duration.between(updatedAt, now).toMillis() > STALE_AFTER_MS -> DataFreshness.STALE
                else -> DataFreshness.CONFIRMED
            }
            val badge = when (freshness) {
                DataFreshness.CONFIRMED -> "확인 완료"
                DataFreshness.REFRESHING -> "갱신 중"
                DataFreshness.UNVERIFIED -> "미확인"
                DataFreshness.STALE -> "오래된 자료"
            }
            return DataStatus(freshness, updatedAt, badge, "마지막 갱신 " + KoreaTime.format(updatedAt) + " (한국시간)")
        }
    }
}

object DisplayValue {
    fun count(value: Long?, verified: Boolean, unit: String = "건"): String =
        if (!verified || value == null) "미확인" else "%,d%s".format(value, unit)

    fun money(value: Long?, verified: Boolean): String = MoneyView(value, verified).label()

    fun neverZeroForMissing(value: Long?, verified: Boolean): Long? =
        if (!verified) null else value
}
