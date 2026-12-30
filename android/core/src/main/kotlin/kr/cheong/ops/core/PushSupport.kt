package kr.cheong.ops.core

import android.content.Context
import android.content.Intent
import kr.cheong.ops.domain.DeepLink

object PushSupport {
    const val EXTRA_LINK = "ops_deeplink"
    const val EXTRA_HANDLED = "ops_handled"

    fun intent(context: Context, activity: Class<*>, link: String, alreadyHandled: Boolean): Intent {
        return Intent(context, activity)
            .putExtra(EXTRA_LINK, link)
            .putExtra(EXTRA_HANDLED, alreadyHandled)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun target(intent: Intent?) = DeepLink.parse(intent?.getStringExtra(EXTRA_LINK))

    fun unregisterOrKeepFailure(serverDeleted: Boolean): String =
        if (serverDeleted) "알림 해제 완료" else "기기 알림은 해제했습니다. 서버 알림 해제는 미확인입니다."
}
