package dev.ambati.apptracker.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    /** How many times we've shown Android's notification prompt (it stops showing after 2 denials). */
    var notificationAsks: Int
        get() = sp.getInt("notif_asks", 0)
        set(v) = sp.edit().putInt("notif_asks", v).apply()
}
