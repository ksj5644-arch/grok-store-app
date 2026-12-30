package kr.cheong.ops.core

/**
 * 공개 저장소용 가짜 설정입니다. 실제 키·프로젝트·계정은 넣지 않습니다.
 * 다음 작업에서 local.properties 또는 비공개 파일로만 교체하세요.
 */
object FirebasePlaceholders {
    const val DEV_PROJECT = "demo-cheong-dev"
    const val PROD_PROJECT = "demo-cheong-prod"
    const val API_KEY = "NO_KEY"
    const val APP_ID = "1:000000000000:android:demo000000000000"
    const val SENDER_ID = "000000000000"

    fun projectId(prod: Boolean): String = if (prod) PROD_PROJECT else DEV_PROJECT
}
