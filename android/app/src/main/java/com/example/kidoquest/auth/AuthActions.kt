package com.example.kidoquest.auth

import android.app.Activity
import android.content.Intent
import com.example.kidoquest.home.MainActivity

object AuthActions {
    const val EXTRA_DISPLAY_NAME = "com.example.kidoquest.DISPLAY_NAME"
    const val EXTRA_EMAIL = "com.example.kidoquest.EMAIL"
    const val EXTRA_SESSION_EXPIRED = "com.example.kidoquest.SESSION_EXPIRED"

    fun openHome(activity: Activity, session: AuthSession) {
        activity.startActivity(
            Intent(activity, MainActivity::class.java).apply {
                putExtra(EXTRA_DISPLAY_NAME, session.displayName)
                putExtra(EXTRA_EMAIL, session.email)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            },
        )
    }

    fun openLogin(activity: Activity, sessionExpired: Boolean = false, expectedUserId: String? = null) {
        val store = AuthSessionStore(activity)
        val current = store.read()
        if (current != null && current.userId != expectedUserId) {
            openHome(activity, current)
            return
        }
        store.clear()
        activity.startActivity(
            Intent(activity, LoginActivity::class.java).apply {
                putExtra(EXTRA_SESSION_EXPIRED, sessionExpired)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            },
        )
    }
}
