package kr.cheong.ops.staff

import android.app.Application
import kr.cheong.ops.core.AppCheckHook

class StaffApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCheckHook.install(this, BuildConfig.PROD, BuildConfig.DEBUG)
    }
}
