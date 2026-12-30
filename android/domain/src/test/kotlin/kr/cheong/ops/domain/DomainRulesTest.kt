package kr.cheong.ops.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DomainRulesTest {
    @Test fun unverifiedNeverShowsZero() {
        assertEquals("미확인", DisplayValue.money(null, verified = false))
        assertEquals("미확인", DisplayValue.money(0, verified = false))
        assertEquals("0원", DisplayValue.money(0, verified = true))
        assertEquals("미확인", DisplayValue.count(null, verified = true))
    }

    @Test fun dataStatusBadges() {
        val now = Instant.parse("2026-12-30T03:00:00Z")
        assertEquals("갱신 중", DataStatus.of(true, true, now, now).badge)
        assertEquals("미확인", DataStatus.of(false, false, null, now).badge)
        assertEquals("확인 완료", DataStatus.of(true, false, now, now).badge)
        assertEquals("오래된 자료", DataStatus.of(true, false, now.minusSeconds(7200), now).badge)
        assertTrue(DataStatus.of(true, false, now, now).updatedLabel.contains("한국시간"))
    }

    @Test fun versionConflictAndRetry() {
        assertNull(VersionedWrite.decide(3, 3, true))
        val conflict = VersionedWrite.decide(2, 3, true)
        assertTrue(conflict is WriteResult.Conflict)
        assertTrue(VersionedWrite.shouldRetry(WriteResult.Retryable("timeout"), 1))
        assertFalse(VersionedWrite.shouldRetry(WriteResult.Conflict(3), 1))
    }

    @Test fun syncQueueVisibleState() {
        val q = SyncQueue()
        q.enqueue(QueuedWrite("op1", "ledger", "a", 1, "{}", SyncState.PENDING))
        assertEquals("전송 대기 1건", q.visibleLabel())
        q.markConflict("op1", "버전 충돌")
        assertEquals("충돌 1건 · 확인 필요", q.visibleLabel())
        q.markSaved("op1")
        assertEquals("동기화 완료", q.visibleLabel())
    }

    @Test fun managerCannotSeeLedger() {
        assertFalse(RoleAccess.canReadLedger(Role.MANAGER))
        assertFalse(RoleAccess.canSeeProfit(Role.STAFF))
        assertTrue(RoleAccess.canManageShifts(Role.MANAGER))
        assertTrue(RoleAccess.canReadLedger(Role.OWNER))
    }

    @Test fun salesDropAndLaborRatio() {
        val today = DailySales("store-a", "2026-12-30", 700_000, 250_000)
        val last = DailySales("store-a", "2026-12-23", 1_000_000, 200_000)
        assertEquals("sales_drop", SalesAnomaly.salesDrop(today, last)?.kind)
        assertEquals("labor_ratio", SalesAnomaly.laborRatio(today)?.kind)
        assertNull(SalesAnomaly.salesDrop(today.copy(netSales = null), last))
    }

    @Test fun forecastIsEstimate() {
        val points = SalesForecast.byWeekdaySlot(listOf(Triple(3, "점심", 500_000L), Triple(3, "점심", 700_000L)))
        assertEquals(1, points.size)
        assertEquals("추정치 · 참고용", points[0].label)
        assertEquals(3, points[0].suggestedStaff)
    }

    @Test fun deepLinkAndHoliday() {
        val target = DeepLink.parse("cheong://notice/store-a/n1")
        assertEquals("notice", target?.kind)
        assertEquals("n1", target?.id)
        assertEquals("성탄절", KoreanHolidays.name("2026-12-25"))
        assertTrue(StockRisk.isRisk(2, 5))
        assertFalse(StockRisk.isRisk(null, 5))
    }
}
