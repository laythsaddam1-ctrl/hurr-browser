package io.github.laythsaddam.hurr

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebResponse

class MainActivity : Activity() {
    private val home = "https://duckduckgo.com/"
    private val session = GeckoSession()
    private lateinit var root: LinearLayout
    private lateinit var bar: LinearLayout
    private lateinit var address: EditText
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private val buttons = mutableListOf<TextView>()
    private var currentUrl = ""
    private var canGoBack = false
    private var fullScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        applyTheme()
        setupSession()
        session.loadUri(intent?.dataString ?: home)
        if (Build.VERSION.SDK_INT < 29 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { session.loadUri(it) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun button(label: String, action: (View) -> Unit) = TextView(this).apply {
        text = label
        textSize = 20f
        gravity = Gravity.CENTER
        setOnClickListener(action)
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(48))
        buttons.add(this)
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
        }
        bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        address = EditText(this).apply {
            hint = "ابحث أو اكتب رابط"
            setSingleLine()
            textSize = 15f
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSelectAllOnFocus(true)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f)
            setOnEditorActionListener { _, _, _ -> go(text.toString()); true }
        }
        bar.addView(button("⌂") { session.loadUri(home) })
        bar.addView(address)
        bar.addView(button("⬇") { downloadDialog() })
        bar.addView(button("⋮") { menu(it) })

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
        }
        status = TextView(this).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            textSize = 13f
            visibility = View.GONE
            setOnClickListener { visibility = View.GONE }
        }
        val web = GeckoView(this)
        root.addView(bar)
        root.addView(progress, LinearLayout.LayoutParams(-1, dp(4)))
        root.addView(status)
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        session.open(Engine.get(this))
        web.setSession(session)
    }

    private fun applyTheme() {
        val t = Settings.theme(this)
        root.setBackgroundColor(t.bar)
        window.statusBarColor = t.bar
        window.navigationBarColor = t.bar
        window.decorView.systemUiVisibility =
            if (t.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        address.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(t.field)
            cornerRadius = dp(22).toFloat()
        }
        address.setTextColor(t.text)
        address.setHintTextColor((t.text and 0x00FFFFFF) or 0x80000000.toInt())
        status.setTextColor(t.text)
        buttons.forEach { it.setTextColor(t.text) }
        Engine.applySettings(this)
    }

    private fun setupSession() {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession, url: String?,
                perms: MutableList<ContentPermission>, hasUserGesture: Boolean
            ) {
                currentUrl = url ?: ""
                if (!address.hasFocus()) address.setText(currentUrl)
            }

            override fun onCanGoBack(session: GeckoSession, value: Boolean) { canGoBack = value }

            // النوافذ الجديدة: نفس الموقع يفتح مباشرة، وغيره نسأل (أغلبها إعلانات)
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                if (!uri.startsWith("http")) return null
                if (Uri.parse(uri).host == Uri.parse(currentUrl).host) {
                    session.loadUri(uri)
                } else {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("الصفحة تريد تفتح نافذة")
                        .setMessage(uri.take(150))
                        .setPositiveButton("افتح") { _, _ -> session.loadUri(uri) }
                        .setNegativeButton("امنع", null)
                        .show()
                }
                return null
            }
        }
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, value: Int) {
                progress.progress = value
                progress.visibility = if (value in 1..99 && !fullScreen) View.VISIBLE else View.GONE
            }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("تنزيل الملف؟")
                    .setMessage(response.uri.take(200))
                    .setPositiveButton("تنزيل") { _, _ ->
                        Downloader.file(applicationContext, response, ::show)
                    }
                    .setNegativeButton("إلغاء") { _, _ -> response.body?.close() }
                    .setCancelable(false)
                    .show()
            }

            override fun onFullScreen(session: GeckoSession, value: Boolean) {
                fullScreen = value
                bar.visibility = if (value) View.GONE else View.VISIBLE
                window.decorView.systemUiVisibility =
                    if (value) View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    else 0
                if (!value) applyTheme()
            }
        }
    }

    private fun go(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") || t.startsWith("about:") -> t
            t.contains('.') && !t.contains(' ') -> "https://$t"
            else -> "https://duckduckgo.com/?q=" + Uri.encode(t)
        }
        address.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(address.windowToken, 0)
        session.loadUri(url)
    }

    private fun show(message: String) = runOnUiThread {
        status.text = message
        status.visibility = View.VISIBLE
    }

    private fun downloadDialog() {
        val url = currentUrl
        if (!url.startsWith("http")) return
        AlertDialog.Builder(this)
            .setTitle("تنزيل من هاي الصفحة")
            .setItems(arrayOf("فيديو", "صوت فقط (MP3)")) { _, i ->
                Downloader.video(applicationContext, url, i == 1, ::show)
            }
            .show()
    }

    private fun menu(anchor: View) {
        val m = PopupMenu(this, anchor)
        m.menu.add(0, 1, 0, "تحديث")
        m.menu.add(0, 2, 0, "للأمام")
        m.menu.add(0, 3, 0, "تغيير الثيم")
        m.menu.add(0, 4, 0, "VPN عبر Tor").setCheckable(true).isChecked = Settings.tor(this)
        m.menu.add(0, 5, 0, "DNS مشفر (فتح المحجوب)").setCheckable(true).isChecked = Settings.doh(this)
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> session.reload()
                2 -> session.goForward()
                3 -> themeDialog()
                4 -> torDialog()
                5 -> {
                    Settings.setDoh(this, !Settings.doh(this))
                    Engine.applySettings(this)
                    session.reload()
                }
            }
            true
        }
        m.show()
    }

    private fun themeDialog() {
        AlertDialog.Builder(this)
            .setTitle("اختر الثيم")
            .setItems(Settings.themes.map { it.name }.toTypedArray()) { _, i ->
                Settings.setTheme(this, i)
                applyTheme()
            }
            .show()
    }

    private fun torDialog() {
        val on = !Settings.tor(this)
        AlertDialog.Builder(this)
            .setTitle(if (on) "تشغيل VPN عبر Tor" else "إطفاء VPN")
            .setMessage(
                if (on) "لازم تنصب تطبيق Orbot وتشغله أول. المتصفح راح يعيد تشغيل نفسه."
                else "المتصفح راح يعيد تشغيل نفسه."
            )
            .setPositiveButton("موافق") { _, _ ->
                Settings.setTor(this, on)
                val restart = packageManager.getLaunchIntentForPackage(packageName)!!
                startActivity(Intent.makeRestartActivityTask(restart.component))
                Runtime.getRuntime().exit(0)
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        @Suppress("DEPRECATION")
        when {
            fullScreen -> session.exitFullScreen()
            canGoBack -> session.goBack()
            else -> super.onBackPressed()
        }
    }
}
