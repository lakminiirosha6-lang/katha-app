package com.example.core

import android.content.Context

/**
 * Tracks distinct Google accounts signed into this app installation.
 * Enforces a hard limit of 3 accounts per app installation.
 */
object AccountLimitManager {
    private const val PREFS_NAME = "katha_account_slots"
    private const val KEY_UIDS = "registered_uids"
    const val MAX_ACCOUNTS = 3

    fun getRegisteredUids(context: Context): Set<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_UIDS, emptySet()).orEmpty().toSet()
    }

    fun getAccountCount(context: Context): Int = getRegisteredUids(context).size

    /**
     * Returns true if the account is already registered or fits within the 3-account cap.
     * Registers the UID if a slot is available.
     */
    fun tryRegisterAccount(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_UIDS, emptySet()).orEmpty().toMutableSet()
        if (current.contains(uid)) return true
        if (current.size >= MAX_ACCOUNTS) return false
        current.add(uid)
        prefs.edit().putStringSet(KEY_UIDS, current).apply()
        return true
    }

    fun isAccountAllowed(context: Context, uid: String): Boolean {
        val current = getRegisteredUids(context)
        return current.contains(uid) || current.size < MAX_ACCOUNTS
    }
}
