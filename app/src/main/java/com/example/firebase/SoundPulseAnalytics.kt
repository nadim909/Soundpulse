package com.example.firebase

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.google.firebase.Firebase

object SoundPulseAnalytics {
    fun logAppOpen() {
        runCatching {
            Firebase.analytics.logEvent(FirebaseAnalytics.Event.APP_OPEN, null)
        }
    }

    fun logGoogleSignIn(method: String = "google") {
        runCatching {
            Firebase.analytics.logEvent(
                FirebaseAnalytics.Event.LOGIN,
                Bundle().apply { putString(FirebaseAnalytics.Param.METHOD, method) }
            )
        }
    }

    fun setSignedInUser(uid: String?) {
        runCatching {
            Firebase.analytics.setUserId(uid)
        }
    }
}
