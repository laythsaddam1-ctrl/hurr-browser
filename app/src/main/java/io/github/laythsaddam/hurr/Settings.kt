package io.github.laythsaddam.hurr

import android.content.Context
import android.graphics.Color

data class Theme(val name: String, val bar: Int, val field: Int, val text: Int, val dark: Boolean)

object Settings {
    val themes = listOf(
        Theme("داكن", Color.parseColor("#121212"), Color.parseColor("#262626"), Color.WHITE, true),
        Theme("فاتح", Color.parseColor("#F5F5F5"), Color.WHITE, Color.BLACK, false),
        Theme("أزرق", Color.parseColor("#0D2137"), Color.parseColor("#173A5E"), Color.WHITE, true),
        Theme("أخضر", Color.parseColor("#0F2A1D"), Color.parseColor("#1C4A33"), Color.WHITE, true),
        Theme("بنفسجي", Color.parseColor("#221436"), Color.parseColor("#3B2560"), Color.WHITE, true),
    )

    private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun theme(c: Context) = themes[prefs(c).getInt("theme", 0).coerceIn(themes.indices)]
    fun setTheme(c: Context, i: Int) = prefs(c).edit().putInt("theme", i).apply()

    fun tor(c: Context) = prefs(c).getBoolean("tor", false)
    // commit وليس apply لأن التطبيق يعيد تشغيل نفسه مباشرة
    fun setTor(c: Context, on: Boolean) = prefs(c).edit().putBoolean("tor", on).commit()

    fun doh(c: Context) = prefs(c).getBoolean("doh", true)
    fun setDoh(c: Context, on: Boolean) = prefs(c).edit().putBoolean("doh", on).apply()
}
