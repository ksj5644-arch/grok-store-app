package kr.cheong.ops.owner

import android.app.Application
import kr.cheong.ops.core.AppCheckHook

class OwnerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCheckHook.install(this, BuildConfig.PROD, BuildConfig.DEBUG)
    }
}
