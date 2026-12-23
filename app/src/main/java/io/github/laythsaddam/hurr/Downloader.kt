package io.github.laythsaddam.hurr

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.mozilla.geckoview.WebResponse
import java.io.File
import kotlin.concurrent.thread

object Downloader {
    private var ready = false

    private fun folder(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Hurr")
            .apply { mkdirs() }

    @Synchronized
    private fun init(context: Context) {
        if (ready) return
        YoutubeDL.getInstance().init(context)
        FFmpeg.getInstance().init(context)
        // yt-dlp يتغير دائماً، فنحدّثه؛ إذا فشل التحديث نكمل بالنسخة المدمجة
        runCatching { YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel._STABLE) }
        ready = true
    }

    /** ينزل الفيديو الموجود بالصفحة الحالية */
    fun video(context: Context, url: String, audioOnly: Boolean, status: (String) -> Unit) = thread {
        try {
            status("جاري التحضير...")
            init(context)
            val request = YoutubeDLRequest(url)
            request.addOption("-o", folder().absolutePath + "/%(title).60B-%(id)s.%(ext)s")
            request.addOption("--no-playlist")
            request.addOption("--no-mtime")
            if (audioOnly) {
                request.addOption("-x")
                request.addOption("--audio-format", "mp3")
            } else {
                request.addOption("-f", "bv*+ba/b")
                request.addOption("-S", "res:1080,ext:mp4:m4a")
            }
            if (Settings.tor(context)) request.addOption("--proxy", "socks5://127.0.0.1:9050")
            val started = System.currentTimeMillis()
            YoutubeDL.getInstance().execute(request, "d$started") { progress, _, _ ->
                if (progress >= 0) status("تنزيل ${progress.toInt()}%")
            }
            folder().listFiles()?.filter { it.lastModified() >= started - 1000 }?.forEach {
                MediaScannerConnection.scanFile(context, arrayOf(it.absolutePath), null, null)
            }
            status("اكتمل التنزيل: Download/Hurr")
        } catch (e: Exception) {
            status(
                if (e.message?.contains("Unsupported URL") == true)
                    "ما لكيت فيديو بهاي الصفحة. افتح صفحة الفيديو نفسه، شغّله، وبعدين اضغط ⬇"
                else "فشل التنزيل: " + (e.message?.takeLast(200) ?: "خطأ غير معروف")
            )
        }
    }

    /** ملفات عادية (ضغط، PDF، apk ...) */
    fun file(context: Context, response: WebResponse, status: (String) -> Unit) = thread {
        try {
            val body = response.body ?: return@thread
            val header = response.headers.entries
                .firstOrNull { it.key.equals("content-disposition", true) }?.value
            var name = android.webkit.URLUtil.guessFileName(response.uri, header, null)
            name = File(name).name
            var target = File(folder(), name)
            if (target.exists()) target = File(folder(), "${System.currentTimeMillis()}-$name")
            status("جاري تنزيل $name")
            body.use { input -> target.outputStream().use { input.copyTo(it) } }
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), null, null)
            status("اكتمل: ${target.name}")
        } catch (e: Exception) {
            status("فشل التنزيل: ${e.message}")
        }
    }
}
