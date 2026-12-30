package kr.cheong.ops.domain

object RoleAccess {
    fun canReadLedger(role: Role): Boolean = role == Role.OWNER
    fun canWriteLedger(role: Role): Boolean = role == Role.OWNER
    fun canReadSettlement(role: Role): Boolean = role == Role.OWNER
    fun canManageNotices(role: Role): Boolean = role == Role.OWNER || role == Role.MANAGER
    fun canManageChecklists(role: Role): Boolean = role == Role.OWNER || role == Role.MANAGER
    fun canManageShifts(role: Role): Boolean = role == Role.OWNER || role == Role.MANAGER
    fun canManageInventory(role: Role): Boolean = role == Role.OWNER || role == Role.MANAGER
    fun canApproveSwap(role: Role): Boolean = role == Role.OWNER || role == Role.MANAGER
    fun canSeeProfit(role: Role): Boolean = role == Role.OWNER

    fun ownerHomeCards(): List<String> = listOf(
        "품절 위험",
        "미완료 체크리스트",
        "읽지 않은 본사 공지",
        "근무 공백",
        "정산 불일치",
    )
}
