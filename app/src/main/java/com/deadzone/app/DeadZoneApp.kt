package com.deadzone.app

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

private const val TAG = "DeadZoneApp"

class DeadZoneApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Hard Rule 6: App Check enforced with DebugAppCheckProviderFactory for dev/judging
        if (BuildConfig.DEBUG) {
            try {
                Firebase.appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.i(TAG, "Firebase App Check initialized with DebugAppCheckProviderFactory.")
            } catch (e: Exception) {
                Log.w(TAG, "App Check initialization notice: ${e.message}")
            }
        }
    }
}
