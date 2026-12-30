package kr.cheong.ops.domain

data class QueuedWrite(
    val operationId: String,
    val collection: String,
    val documentId: String,
    val expectedVersion: Long?,
    val payload: String,
    val state: SyncState,
    val lastError: String? = null,
)

class SyncQueue {
    private val items = linkedMapOf<String, QueuedWrite>()

    fun enqueue(write: QueuedWrite) {
        items[write.operationId] = write.copy(state = SyncState.PENDING, lastError = null)
    }

    fun markFailed(operationId: String, error: String) {
        items[operationId]?.let { items[operationId] = it.copy(state = SyncState.FAILED, lastError = error) }
    }

    fun markConflict(operationId: String, error: String) {
        items[operationId]?.let { items[operationId] = it.copy(state = SyncState.CONFLICT, lastError = error) }
    }

    fun markSaved(operationId: String) {
        items.remove(operationId)
    }

    fun pending(): List<QueuedWrite> = items.values.filter { it.state == SyncState.PENDING || it.state == SyncState.FAILED }

    fun conflicts(): List<QueuedWrite> = items.values.filter { it.state == SyncState.CONFLICT }

    fun snapshot(): List<QueuedWrite> = items.values.toList()

    fun visibleLabel(): String {
        val pending = pending().size
        val conflict = conflicts().size
        return when {
            conflict > 0 -> "충돌 ${conflict}건 · 확인 필요"
            pending > 0 -> "전송 대기 ${pending}건"
            else -> "동기화 완료"
        }
    }
}
