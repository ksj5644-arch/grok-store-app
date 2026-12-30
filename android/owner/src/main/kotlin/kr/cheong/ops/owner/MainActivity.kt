package kr.cheong.ops.owner

import android.app.AlertDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import kr.cheong.ops.core.PushSupport
import kr.cheong.ops.core.SampleData
import kr.cheong.ops.core.UiKit
import kr.cheong.ops.core.VersionGate
import kr.cheong.ops.domain.DailySales
import kr.cheong.ops.domain.DataStatus
import kr.cheong.ops.domain.DisplayValue
import kr.cheong.ops.domain.KoreaTime
import kr.cheong.ops.domain.KoreanHolidays
import kr.cheong.ops.domain.LaborConfig
import kr.cheong.ops.domain.LaborRules
import kr.cheong.ops.domain.Role
import kr.cheong.ops.domain.RoleAccess
import kr.cheong.ops.domain.SalesAnomaly
import kr.cheong.ops.domain.SalesForecast
import kr.cheong.ops.domain.Session
import kr.cheong.ops.domain.ShiftSlice
import kr.cheong.ops.domain.StockRisk
import kr.cheong.ops.domain.SyncQueue
import kr.cheong.ops.domain.SyncState
import kr.cheong.ops.domain.QueuedWrite
import java.time.Instant

class MainActivity : AppCompatActivity() {
    private var session: Session? = null
    private var unlocked = false
    private var screen = "login"
    private var storeFilter = ""
    private val queue = SyncQueue()
    private var undoLedger: String? = null
    private val labor = LaborConfig(mapOf(2025 to 10030L, 2026 to 10320L))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (VersionGate.mustUpdate(BuildConfig.VERSION_CODE, 13)) {
            showForceUpdate()
            return
        }
        handleDeepLink()
        showLogin()
    }

    override fun onResume() {
        super.onResume()
        if (session != null && !unlocked) promptLock()
    }

    private fun handleDeepLink() {
        val target = PushSupport.target(intent) ?: return
        if (intent.getBooleanExtra(PushSupport.EXTRA_HANDLED, false)) {
            Toast.makeText(this, "처리 완료", Toast.LENGTH_LONG).show()
        }
        screen = if (target.kind == "notice") "notices" else "checks"
        storeFilter = target.storeId
    }

    private fun showForceUpdate() {
        val body = root("업데이트 필요")
        UiKit.section(body, "최소 버전", "이 앱 버전은 더 이상 사용할 수 없습니다. 스토어에서 업데이트하세요.")
    }

    private fun root(subtitle: String): LinearLayout {
        val frame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(UiKit.BG)
            setPadding(UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16))
        }
        frame.addView(UiKit.text(this, "매장 운영센터 · 점주용", 22f, UiKit.INK, true))
        frame.addView(UiKit.text(this, subtitle, 14f, UiKit.MUTED))
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        frame.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(frame)
        return body
    }

    private fun showLogin() {
        session = null
        unlocked = false
        val body = root("예시 계정으로 화면을 확인합니다. 실제 Firebase 계정은 연결하지 않았습니다.")
        body.addView(UiKit.button(this, "점주로 보기") { enter(SampleData.owner) })
        body.addView(UiKit.button(this, "매니저로 보기") { enter(SampleData.manager) })
        body.addView(UiKit.text(this, "운영 빌드에서는 이메일 로그인과 custom claims 확인으로 바꿉니다.", 13f, UiKit.MUTED))
    }

    private fun enter(next: Session) {
        session = next
        unlocked = false
        promptLock()
    }

    private fun promptLock() {
        val canBio = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        if (canBio) {
            val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked = true
                    showHome()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    askPin()
                }
            })
            prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("점주 잠금 해제").setNegativeButtonText("PIN 사용").build())
        } else {
            askPin()
        }
    }

    private fun askPin() {
        val input = EditText(this).apply { hint = "예시 PIN 0000" }
        AlertDialog.Builder(this)
            .setTitle("PIN 잠금")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("확인") { _, _ ->
                if (input.text.toString() == "0000") {
                    unlocked = true
                    showHome()
                } else {
                    Toast.makeText(this, "PIN이 올바르지 않습니다.", Toast.LENGTH_SHORT).show()
                    askPin()
                }
            }
            .show()
    }

    private fun showHome() {
        val user = session ?: return showLogin()
        screen = "home"
        val body = root(user.displayName + " · " + if (user.role == Role.MANAGER) "매니저" else "점주")
        val status = DataStatus.of(true, false, Instant.now())
        body.addView(UiKit.statusBar(this, status))
        body.addView(UiKit.text(this, queue.visibleLabel(), 13f, UiKit.MUTED))
        todayCards(body, user)
        val menus = mutableListOf(
            "오늘" to "home",
            "공지" to "notices",
            "체크리스트" to "checks",
            "근무" to "shifts",
            "재고·발주" to "stock",
            "위생·설비" to "hygiene",
            "폐기" to "waste",
            "서류 만료" to "docs",
            "교육·매뉴얼" to "training",
            "비교·예측" to "compare",
            "설정" to "settings",
        )
        if (RoleAccess.canSeeProfit(user.role)) {
            menus.add(4, "손익·장부" to "ledger")
            menus.add(5, "정산" to "settle")
        } else {
            UiKit.section(body, "매니저 권한", "손익·장부·정산은 점주만 볼 수 있습니다.")
        }
        menus.filter { it.second != "home" }.forEach { (title, id) ->
            body.addView(UiKit.button(this, title) { open(id) })
        }
        body.addView(UiKit.button(this, "로그아웃") { logout() })
    }

    private fun todayCards(body: LinearLayout, user: Session) {
        val risks = SampleData.inventory.filter { StockRisk.isRisk(it.quantity, it.reorderPoint) }
        UiKit.section(body, "품절 위험", if (risks.isEmpty()) "확인된 위험 없음" else risks.joinToString("\n") { it.name + " · 수량 " + DisplayValue.count(it.quantity, it.quantity != null, it.unit) })
        UiKit.section(body, "미완료 체크리스트", SampleData.checklists.joinToString("\n") { it.title })
        UiKit.section(body, "읽지 않은 본사 공지", SampleData.notices.filter { it.audience == "hq" }.joinToString("\n") { it.title })
        UiKit.section(body, "근무 공백", "가상B점 저녁 시간대 확인 필요 · 예시")
        if (RoleAccess.canReadSettlement(user.role)) {
            UiKit.section(body, "정산 불일치", "가상B점 카드 입금 " + DisplayValue.money(null, false))
        }
        body.addView(UiKit.button(this, "품절 위험 보기") { open("stock") })
    }

    private fun open(id: String) {
        screen = id
        val user = session ?: return
        val body = root(id)
        body.addView(UiKit.statusBar(this, DataStatus.of(true, false, Instant.now())))
        body.addView(UiKit.button(this, "오늘로") { showHome() })
        when (id) {
            "notices" -> notices(body)
            "checks" -> checks(body)
            "shifts" -> shifts(body)
            "stock" -> stock(body)
            "ledger" -> ledger(body, user)
            "settle" -> settle(body, user)
            "hygiene" -> hygiene(body)
            "waste" -> waste(body)
            "docs" -> docs(body)
            "training" -> training(body)
            "compare" -> compare(body)
            "settings" -> settings(body)
        }
    }

    private fun notices(body: LinearLayout) {
        SampleData.notices.filter { storeFilter.isEmpty() || it.storeId == storeFilter || it.storeId == "all" }.forEach { notice ->
            val pin = if (notice.pinned) "고정 · " else ""
            UiKit.section(body, pin + notice.title, notice.body + "\n만료 " + (notice.expiresAt ?: "없음") + "\n읽음과 체크리스트 완료는 별도입니다.")
            body.addView(UiKit.button(this, "읽음 표시") { Toast.makeText(this, "읽음 · 누가/언제 기록", Toast.LENGTH_SHORT).show() })
            body.addView(UiKit.button(this, "공지 삭제") { confirm("공지를 삭제할까요?", "삭제 후 되돌릴 수 있습니다.") { Toast.makeText(this, "삭제됨 · 실행 취소 가능", Toast.LENGTH_LONG).show() } })
        }
    }

    private fun checks(body: LinearLayout) {
        SampleData.checklists.forEach { item ->
            UiKit.section(body, item.title, item.kind + if (item.requiresPhoto) " · 사진 증빙 선택" else "")
            body.addView(UiKit.button(this, "확인 완료") {
                confirm("확인 완료로 표시할까요?", item.title) {
                    Toast.makeText(this, "완료 · 실행 취소 가능", Toast.LENGTH_LONG).show()
                }
            })
        }
        UiKit.section(body, "시재", "예상 " + DisplayValue.money(150000, true) + " · 실사 " + DisplayValue.money(null, false) + " · 차이 미확인")
    }

    private fun shifts(body: LinearLayout) {
        val today = KoreaTime.today()
        val holiday = KoreanHolidays.name(today)
        if (holiday != null) UiKit.section(body, "공휴일", holiday)
        SampleData.shifts.forEach { shift ->
            UiKit.section(body, shift.staffName, shift.date + " " + shift.start + "-" + shift.end)
        }
        val estimate = LaborRules.estimate(
            SampleData.shifts.filter { it.storeId == "store-a" }.map { ShiftSlice(it.date, it.start, it.end, it.breakMinutes) },
            2026,
            labor,
        )
        UiKit.section(body, "인건비 추정", "주 ${"%.1f".format(estimate.weeklyHours)}시간 · 주휴 대상 ${if (estimate.weeklyHolidayEligible) "예" else "아니오"}\n" + (estimate.breakWarning ?: "휴게 경고 없음") + "\n" + estimate.label)
        UiKit.section(body, "근무 교대", "직원 요청 → 다른 직원 수락 → 점주·매니저 승인 후 근무표 반영")
        body.addView(UiKit.button(this, "교대 승인") { Toast.makeText(this, "승인 흐름은 샘플 상태입니다.", Toast.LENGTH_SHORT).show() })
        UiKit.section(body, "가능 시간", "직원이 입력한 가능/불가 시간을 근무표 편집에 표시합니다.")
    }

    private fun stock(body: LinearLayout) {
        SampleData.inventory.forEach { item ->
            val qty = DisplayValue.count(item.quantity, item.quantity != null, item.unit)
            UiKit.section(body, item.name, "수량 " + qty + if (StockRisk.isRisk(item.quantity, item.reorderPoint)) " · 품절 위험" else "")
            if (StockRisk.isRisk(item.quantity, item.reorderPoint)) {
                body.addView(UiKit.button(this, "발주에 추가") { Toast.makeText(this, item.name + " 발주 초안에 추가", Toast.LENGTH_SHORT).show() })
            }
        }
        UiKit.section(body, "입고", "입고 확인 시 재고 수량을 올립니다. 예시 자료입니다.")
    }

    private fun ledger(body: LinearLayout, user: Session) {
        if (!RoleAccess.canReadLedger(user.role)) {
            UiKit.section(body, "권한 없음", "장부는 점주만 볼 수 있습니다.")
            return
        }
        SampleData.ledger.forEach { entry ->
            val amount = if (entry.kind == "cost") DisplayValue.money(entry.amount, entry.amount != null) else DisplayValue.money(entry.received, entry.received != null)
            UiKit.section(body, entry.storeId + " · " + entry.category, amount)
            body.addView(UiKit.button(this, "장부 수정") {
                confirm("장부를 수정할까요?", "저장 후 감사 기록(누가/언제/이전/이후)이 남습니다.") {
                    undoLedger = entry.id
                    queue.enqueue(QueuedWrite("ledger-" + entry.id, "ledger", entry.id, entry.version, "{}", SyncState.PENDING))
                    Toast.makeText(this, "저장 대기 · 실행 취소 가능", Toast.LENGTH_LONG).show()
                }
            })
        }
        if (undoLedger != null) {
            body.addView(UiKit.button(this, "실행 취소") {
                undoLedger = null
                Toast.makeText(this, "수정을 취소했습니다.", Toast.LENGTH_SHORT).show()
            })
        }
    }

    private fun settle(body: LinearLayout, user: Session) {
        if (!RoleAccess.canReadSettlement(user.role)) {
            UiKit.section(body, "권한 없음", "정산은 점주만 볼 수 있습니다.")
            return
        }
        UiKit.section(body, "가상A점", "예정 " + DisplayValue.money(500000, true) + " · 실제 " + DisplayValue.money(500000, true))
        UiKit.section(body, "가상B점", "예정 " + DisplayValue.money(null, false) + " · 실제 " + DisplayValue.money(null, false))
    }

    private fun hygiene(body: LinearLayout) {
        UiKit.section(body, "냉장 온도", "08:00 · 3.2℃ · 정상\n14:00 · 미확인")
        UiKit.section(body, "냉동 온도", "범위 이탈 시 알림 · 예시 -12℃")
        UiKit.section(body, "설비 일정", "제빙기 세척 · 커피머신 필터 · 업체 방문 메모")
    }

    private fun waste(body: LinearLayout) {
        UiKit.section(body, "폐기 기록", "서울우유 1개 · 유통기한 · 재고와 비용 보고에 반영")
    }

    private fun docs(body: LinearLayout) {
        UiKit.section(body, "보건증", "예시직원 · 만료 2027-01-20 · 30일 전 알림")
        UiKit.section(body, "근로계약서", "예시직원B · 만료 2027-03-01")
    }

    private fun training(body: LinearLayout) {
        UiKit.section(body, "교육 진도", "예시직원 · 위생 2/4단계")
        UiKit.section(body, "매뉴얼 검색", "검색어로 오픈·마감·레시피 문서를 찾습니다.")
    }

    private fun compare(body: LinearLayout) {
        UiKit.section(body, "두 매장 비교", "가상A 순매출 " + DisplayValue.money(SampleData.salesA, true) + "\n가상B 순매출 " + DisplayValue.money(SampleData.salesB, false))
        val drop = SalesAnomaly.salesDrop(DailySales("store-a", KoreaTime.today(), SampleData.salesA, 280000), DailySales("store-a", "지난주", SampleData.lastWeekA, 260000))
        UiKit.section(body, "이상 알림", drop?.message ?: "매출 급감 없음")
        val forecast = SalesForecast.byWeekdaySlot(listOf(Triple(3, "점심", 500000L), Triple(3, "저녁", 420000L)))
        forecast.forEach { UiKit.section(body, "예측 " + it.slot, DisplayValue.money(it.expectedSales, it.expectedSales != null) + " · 권장 " + it.suggestedStaff + "명 · " + it.label) }
    }

    private fun settings(body: LinearLayout) {
        UiKit.section(body, "알림 방해 금지", "22:00-08:00 한국시간 · 긴급 위생 알림은 별도")
        UiKit.section(body, "공유 기기", "로그아웃 시 세션·대기열·읽음 임시값을 지웁니다.")
        UiKit.section(body, "글자 크기", "시스템 글자 확대를 따르며 한 줄 버튼을 여러 줄로 바꿉니다.")
        if (BuildConfig.TEST_CAPTURE) {
            UiKit.section(body, "테스트 전용", "디버그 빌드에서만 보이는 캡처 예외입니다. 릴리스에는 포함되지 않습니다.")
        }
        body.addView(UiKit.button(this, "알림 해제") {
            Toast.makeText(this, PushSupport.unregisterOrKeepFailure(false), Toast.LENGTH_LONG).show()
        })
    }

    private fun confirm(title: String, message: String, onYes: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ -> onYes() }
            .show()
    }

    private fun logout() {
        session = null
        unlocked = false
        storeFilter = ""
        showLogin()
    }

    override fun onBackPressed() {
        if (screen != "home" && session != null) showHome() else super.onBackPressed()
    }
}
