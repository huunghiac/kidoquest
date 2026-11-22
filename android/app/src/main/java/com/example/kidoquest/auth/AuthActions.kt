package com.example.kidoquest.auth

import android.app.Activity
import android.content.Intent
import com.example.kidoquest.home.MainActivity

object AuthActions {
    const val EXTRA_DISPLAY_NAME = "com.example.kidoquest.DISPLAY_NAME"
    const val EXTRA_EMAIL = "com.example.kidoquest.EMAIL"

    fun login(activity: Activity, email: String) {
        openHome(activity, displayName = "", email = email)
    }

    fun register(activity: Activity, displayName: String, email: String) {
        openHome(activity, displayName = displayName, email = email)
    }

    fun logout(activity: Activity) {
        activity.startActivity(
            Intent(activity, WelcomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
    }

    private fun openHome(activity: Activity, displayName: String, email: String) {
        activity.startActivity(
            Intent(activity, MainActivity::class.java).apply {
                putExtra(EXTRA_DISPLAY_NAME, displayName)
                putExtra(EXTRA_EMAIL, email)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
    }
}
