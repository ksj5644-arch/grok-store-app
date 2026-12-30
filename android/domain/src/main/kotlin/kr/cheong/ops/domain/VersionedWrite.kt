package kr.cheong.ops.domain

data class WriteAttempt(
    val documentId: String,
    val expectedVersion: Long?,
    val payloadHash: String,
    val operationId: String,
)

sealed class WriteResult {
    data class Saved(val version: Long) : WriteResult()
    data class Conflict(val serverVersion: Long, val message: String = "버전 충돌 · 서버 내용을 확인한 뒤 다시 저장하세요") : WriteResult()
    data class Retryable(val message: String) : WriteResult()
    data class Denied(val message: String = "권한이 없습니다") : WriteResult()
}

object VersionedWrite {
    fun decide(expected: Long?, serverVersion: Long?, exists: Boolean): WriteResult? {
        if (!exists) {
            return if (expected == null || expected == 0L) null
            else WriteResult.Conflict(serverVersion ?: 0L)
        }
        val current = serverVersion ?: 0L
        return if (expected == current) null else WriteResult.Conflict(current)
    }

    fun nextVersion(serverVersion: Long?): Long = (serverVersion ?: 0L) + 1L

    fun shouldRetry(result: WriteResult, attempt: Int, maxAttempts: Int = 3): Boolean =
        result is WriteResult.Retryable && attempt < maxAttempts
}
