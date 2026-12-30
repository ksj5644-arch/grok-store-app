package kr.cheong.ops.staff

import android.app.AlertDialog
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kr.cheong.ops.core.PushSupport
import kr.cheong.ops.core.SampleData
import kr.cheong.ops.core.UiKit
import kr.cheong.ops.domain.DataStatus
import kr.cheong.ops.domain.KoreaTime
import kr.cheong.ops.domain.KoreanHolidays
import java.time.Instant

class MainActivity : AppCompatActivity() {
    private var signedIn = false
    private var screen = "login"
    private var revoked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = PushSupport.target(intent)
        if (target != null) {
            screen = if (target.kind == "notice") "notices" else "tasks"
            if (intent.getBooleanExtra(PushSupport.EXTRA_HANDLED, false)) {
                Toast.makeText(this, "처리 완료", Toast.LENGTH_LONG).show()
            }
        }
        showLogin()
    }

    private fun root(subtitle: String): LinearLayout {
        val frame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(UiKit.BG)
            setPadding(UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16))
        }
        frame.addView(UiKit.text(this, "매장 운영센터 · 직원용", 22f, UiKit.INK, true))
        frame.addView(UiKit.text(this, subtitle, 14f, UiKit.MUTED))
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        frame.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(frame)
        return body
    }

    private fun showLogin() {
        signedIn = false
        val body = root("가상A점 · 예시 직원 화면")
        body.addView(UiKit.button(this, "직원으로 보기") {
            signedIn = true
            revoked = false
            if (screen == "notices" || screen == "tasks") open(screen) else showHome()
        })
        body.addView(UiKit.button(this, "권한 회수 상태 보기") {
            signedIn = true
            revoked = true
            showHome()
        })
    }

    private fun showHome() {
        if (!signedIn) return showLogin()
        screen = "home"
        val body = root(SampleData.staff.displayName + " · 가상A점")
        body.addView(UiKit.statusBar(this, DataStatus.of(!revoked, false, if (revoked) null else Instant.now())))
        if (revoked) {
            UiKit.section(body, "권한 회수", "계정이 정지되었거나 매장에서 제외되었습니다. 자료는 표시하지 않습니다.")
            body.addView(UiKit.button(this, "로그아웃") { showLogin() })
            return
        }
        val today = KoreaTime.today()
        val mine = SampleData.shifts.filter { it.staffUid == SampleData.staff.uid && it.date == today }
        UiKit.section(body, "오늘 근무", if (mine.isEmpty()) "오늘 확정 근무 없음" else mine.joinToString("\n") { it.start + "-" + it.end })
        UiKit.section(body, "오늘 할 일", SampleData.checklists.filter { it.storeId == "store-a" }.joinToString("\n") { it.title })
        UiKit.section(body, "새 공지", SampleData.notices.joinToString("\n") { it.title })
        listOf("공지" to "notices", "할 일" to "tasks", "근무·교대" to "shifts", "가능 시간" to "avail", "오픈·마감" to "checks", "위생 기록" to "hygiene", "설정" to "settings").forEach { (title, id) ->
            body.addView(UiKit.button(this, title) { open(id) })
        }
        body.addView(UiKit.button(this, "로그아웃") { showLogin() })
    }

    private fun open(id: String) {
        if (revoked) return showHome()
        screen = id
        val body = root(id)
        body.addView(UiKit.statusBar(this, DataStatus.of(true, false, Instant.now())))
        body.addView(UiKit.button(this, "홈") { showHome() })
        when (id) {
            "notices" -> SampleData.notices.forEach {
                UiKit.section(body, it.title, it.body + "\n읽음은 체크리스트 완료와 별개입니다.")
                body.addView(UiKit.button(this, "읽음") { Toast.makeText(this, "읽음 기록", Toast.LENGTH_SHORT).show() })
            }
            "tasks" -> SampleData.checklists.filter { it.storeId == "store-a" }.forEach {
                UiKit.section(body, it.title, "미완료")
                body.addView(UiKit.button(this, "완료") {
                    AlertDialog.Builder(this).setTitle("완료로 표시할까요?").setMessage(it.title)
                        .setNegativeButton("취소", null)
                        .setPositiveButton("완료") { _, _ -> Toast.makeText(this, "완료 · 실행 취소 가능", Toast.LENGTH_SHORT).show() }
                        .show()
                })
            }
            "shifts" -> {
                KoreanHolidays.name(KoreaTime.today())?.let { UiKit.section(body, "공휴일", it) }
                SampleData.shifts.filter { it.storeId == "store-a" }.forEach { UiKit.section(body, it.staffName, it.start + "-" + it.end) }
                body.addView(UiKit.button(this, "교대 요청") { Toast.makeText(this, "요청이 등록되었습니다.", Toast.LENGTH_SHORT).show() })
                body.addView(UiKit.button(this, "교대 수락") { Toast.makeText(this, "수락했습니다. 점주 승인을 기다립니다.", Toast.LENGTH_SHORT).show() })
            }
            "avail" -> UiKit.section(body, "근무 가능 시간", "요일별 가능/불가를 입력하면 근무표 편집에 표시됩니다.")
            "checks" -> {
                UiKit.section(body, "오픈", "냉장 온도 · 사진 선택")
                UiKit.section(body, "마감 시재", "예상과 실사 차이를 기록합니다. 미입력은 미확인입니다.")
            }
            "hygiene" -> UiKit.section(body, "온도 기록", "정해진 시각의 냉장·냉동 온도를 남깁니다.")
            "settings" -> {
                UiKit.section(body, "공유 기기", "로그아웃하면 이 기기의 직원 자료를 지웁니다.")
                body.addView(UiKit.button(this, "알림 해제") {
                    Toast.makeText(this, PushSupport.unregisterOrKeepFailure(false), Toast.LENGTH_LONG).show()
                })
            }
        }
    }

    override fun onBackPressed() {
        if (signedIn && screen != "home") showHome() else super.onBackPressed()
    }
}
