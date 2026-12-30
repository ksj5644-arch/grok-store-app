package kr.cheong.ops.domain

enum class Role { OWNER, MANAGER, STAFF }

enum class AccountStatus { ACTIVE, SUSPENDED, REMOVED, PENDING }

enum class DataFreshness { CONFIRMED, REFRESHING, UNVERIFIED, STALE }

enum class SyncState { IDLE, PENDING, FAILED, CONFLICT }

data class StoreRef(val id: String, val name: String)

object Stores {
    val A = StoreRef("store-a", "가상A점")
    val B = StoreRef("store-b", "가상B점")
    val ALL = listOf(A, B)
    fun byId(id: String): StoreRef? = ALL.find { it.id == id }
    fun nameOf(id: String): String = byId(id)?.name ?: id
}

data class Session(
    val uid: String,
    val role: Role,
    val storeIds: List<String>,
    val status: AccountStatus,
    val displayName: String,
) {
    val active: Boolean get() = status == AccountStatus.ACTIVE
    fun canAccessStore(storeId: String): Boolean =
        active && (role == Role.OWNER || storeIds.contains(storeId))
}

data class Notice(
    val id: String,
    val storeId: String,
    val audience: String,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val expiresAt: String?,
    val deleted: Boolean,
    val version: Long,
)

data class NoticeRead(
    val noticeId: String,
    val uid: String,
    val readAt: String,
)

data class ChecklistItem(
    val id: String,
    val storeId: String,
    val kind: String,
    val title: String,
    val requiresPhoto: Boolean,
)

data class ChecklistDone(
    val itemId: String,
    val storeId: String,
    val businessDate: String,
    val doneBy: String,
    val doneAt: String,
    val photoAttached: Boolean,
    val version: Long,
)

data class Shift(
    val id: String,
    val storeId: String,
    val staffUid: String,
    val staffName: String,
    val date: String,
    val start: String,
    val end: String,
    val breakMinutes: Int,
    val version: Long,
)

data class InventoryItem(
    val id: String,
    val storeId: String,
    val name: String,
    val unit: String,
    val quantity: Long?,
    val reorderPoint: Long?,
    val version: Long,
)

data class LedgerEntry(
    val id: String,
    val storeId: String,
    val month: String,
    val kind: String,
    val category: String,
    val amount: Long?,
    val expected: Long?,
    val received: Long?,
    val deleted: Boolean,
    val version: Long,
)

data class MoneyView(val amount: Long?, val verified: Boolean) {
    fun label(): String = when {
        !verified || amount == null -> "미확인"
        else -> "%,d원".format(amount)
    }
}
