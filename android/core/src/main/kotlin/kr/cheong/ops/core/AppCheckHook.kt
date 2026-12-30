package kr.cheong.ops.core

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

object AppCheckHook {
    fun install(context: Context, prod: Boolean, debugBuild: Boolean) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setProjectId(FirebasePlaceholders.projectId(prod))
                .setApplicationId(FirebasePlaceholders.APP_ID)
                .setApiKey(FirebasePlaceholders.API_KEY)
                .setGcmSenderId(FirebasePlaceholders.SENDER_ID)
                .build()
            FirebaseApp.initializeApp(context, options)
        }
        val appCheck = FirebaseAppCheck.getInstance()
        if (debugBuild) {
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        } else {
            appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        }
    }
}
