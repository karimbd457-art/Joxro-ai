package com.example.core.config

import com.google.firebase.auth.FirebaseUser

object AppConfig {
    const val ADMIN_EMAIL = "karimbd457@gmail.com"
    const val CREATOR_NAME = "Abdul Karim"
    const val CREATOR_PRIMARY_PHONE = "01881045947"
    const val CREATOR_SECONDARY_PHONE = "01897150457"
    const val CREATOR_CONTACT_EMAIL = "karimbd457@gmail.com"
    const val IDEA_CONTRIBUTOR = "Md. Zahidul Islam"
    const val IDEA_CONTRIBUTOR_PHONE = "01623229533"

    /**
     * Admin access is granted only after real Google Sign-In with a verified email token
     * matching [ADMIN_EMAIL] — no hardcoded password or login bypass.
     */
    fun isVerifiedAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        return user.isEmailVerified && user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }
}
