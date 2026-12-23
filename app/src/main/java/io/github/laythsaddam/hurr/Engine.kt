package io.github.laythsaddam.hurr

import android.content.Context
import android.util.Log
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import java.io.File

/** محرك Gecko (محرك فايرفوكس) - نسخة واحدة لكل التطبيق */
object Engine {
    private var runtime: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime = runtime ?: create(context.applicationContext)

    private fun create(context: Context): GeckoRuntime {
        // البروكسي: 1 = يدوي (Tor عن طريق Orbot)، 5 = إعدادات النظام
        val config = File(context.filesDir, "gecko.yaml")
        config.writeText(
            if (Settings.tor(context)) """
            prefs:
              network.proxy.type: 1
              network.proxy.socks: "127.0.0.1"
              network.proxy.socks_port: 9050
              network.proxy.socks_version: 5
              network.proxy.socks_remote_dns: true
              media.peerconnection.enabled: false
            """.trimIndent()
            else """
            prefs:
              network.proxy.type: 5
              media.peerconnection.enabled: true
            """.trimIndent()
        )
        // حماية Google Safe Browsing مطفأة حتى ما يتصل المتصفح بجوجل
        val blocking = ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.STRICT)
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE)
            .build()
        val settings = GeckoRuntimeSettings.Builder()
            .configFilePath(config.absolutePath)
            .contentBlocking(blocking)
            .build()
        val r = GeckoRuntime.create(context, settings)
        r.webExtensionController
            .ensureBuiltIn("resource://android/assets/extensions/ublock/", "uBlock0@raymondhill.net")
            .accept({ Log.i("Hurr", "uBlock ready") }, { e -> Log.e("Hurr", "uBlock failed", e) })
        runtime = r
        applySettings(context)
        return r
    }

    fun applySettings(context: Context) {
        val s = runtime?.settings ?: return
        s.setPreferredColorScheme(
            if (Settings.theme(context).dark) GeckoRuntimeSettings.COLOR_SCHEME_DARK
            else GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
        )
        // DNS مشفر: يفتح المواقع المحجوبة عن طريق DNS
        s.setTrustedRecursiveResolverUri("https://cloudflare-dns.com/dns-query")
        s.setTrustedRecursiveResolverMode(
            if (Settings.doh(context) && !Settings.tor(context)) GeckoRuntimeSettings.TRR_MODE_FIRST
            else GeckoRuntimeSettings.TRR_MODE_OFF
        )
    }
}
