package kr.cheong.ops.core

object VersionGate {
    fun mustUpdate(currentCode: Int, minimumCode: Int?): Boolean {
        if (minimumCode == null) return false
        return currentCode < minimumCode
    }
}
