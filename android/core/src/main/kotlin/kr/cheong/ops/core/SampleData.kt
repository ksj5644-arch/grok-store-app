package kr.cheong.ops.core

import kr.cheong.ops.domain.ChecklistItem
import kr.cheong.ops.domain.InventoryItem
import kr.cheong.ops.domain.LedgerEntry
import kr.cheong.ops.domain.Notice
import kr.cheong.ops.domain.Role
import kr.cheong.ops.domain.Session
import kr.cheong.ops.domain.AccountStatus
import kr.cheong.ops.domain.Shift

object SampleData {
    val owner = Session("demo-owner", Role.OWNER, listOf("store-a", "store-b"), AccountStatus.ACTIVE, "예시점주")
    val manager = Session("demo-manager", Role.MANAGER, listOf("store-a"), AccountStatus.ACTIVE, "예시매니저")
    val staff = Session("demo-staff", Role.STAFF, listOf("store-a"), AccountStatus.ACTIVE, "예시직원")

    val notices = listOf(
        Notice("n-hq-1", "all", "hq", "본사 위생 점검 안내", "이번 주 냉장고 온도 기록을 확인하세요.", true, "2027-01-15", false, 1),
        Notice("n-staff-1", "store-a", "staff", "오픈 체크 변경", "우유 입고 확인 항목이 추가되었습니다.", false, "2027-01-10", false, 1),
    )

    val checklists = listOf(
        ChecklistItem("open-1", "store-a", "open", "냉장 온도 확인", true),
        ChecklistItem("close-1", "store-a", "close", "시재 마감", false),
        ChecklistItem("close-2", "store-b", "close", "홀 마감 청소", true),
    )

    val shifts = listOf(
        Shift("sh1", "store-a", "demo-staff", "예시직원", "2026-12-30", "09:00", "15:00", 30, 1),
        Shift("sh2", "store-a", "demo-staff-2", "예시직원B", "2026-12-30", "15:00", "22:00", 30, 1),
        Shift("sh3", "store-b", "demo-staff-3", "예시직원C", "2026-12-30", "10:00", "18:00", 60, 1),
    )

    val inventory = listOf(
        InventoryItem("milk", "store-a", "서울우유", "개", 2, 8, 1),
        InventoryItem("beans", "store-a", "원두", "팩", null, 4, 1),
        InventoryItem("cups", "store-b", "아이스컵", "팩", 20, 6, 1),
    )

    val ledger = listOf(
        LedgerEntry("l1", "store-a", "2026-12", "cost", "labor", 1200000, null, null, false, 1),
        LedgerEntry("l2", "store-b", "2026-12", "payment", "card", null, null, null, false, 1),
    )

    val salesA = 820_000L
    val salesB: Long? = null
    val lastWeekA = 1_050_000L
}
