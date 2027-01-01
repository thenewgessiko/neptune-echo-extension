package dev.brahmkshatriya.echo.extension

import android.annotation.SuppressLint
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/** Android platform hooks; the JVM extension keeps its original class and text-field fallback. */
@Suppress("unused")
class ADNeptuneExtension : NeptuneExtension() {
    override val nativeDiagnosticActions: Boolean = true

    @SuppressLint("PrivateApi")
    private fun application(): Application? = runCatching {
        Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as? Application
    }.getOrNull()

    override fun diagnosticLocale(): Locale {
        hostDiagnosticLocale()?.let { return it }
        val app = application() ?: return Locale.getDefault()
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                val locales = app.getSystemService(android.app.LocaleManager::class.java)?.applicationLocales
                if (locales != null && !locales.isEmpty) locales[0]?.let { return it }
            }
            app.resources.configuration.locales[0] ?: Locale.getDefault()
        }.getOrDefault(Locale.getDefault())
    }

    override suspend fun copyDiagnosticReport(report: String): Boolean {
        val app = application() ?: return false
        return suspendCoroutine { continuation ->
            val task = Runnable {
                continuation.resume(runCatching {
                    val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        ?: return@runCatching false
                    clipboard.setPrimaryClip(ClipData.newPlainText("Neptune Diagnostic Report", report))
                    true
                }.getOrDefault(false))
            }
            if (Looper.myLooper() == Looper.getMainLooper()) task.run()
            else if (!Handler(Looper.getMainLooper()).post(task)) continuation.resume(false)
        }
    }

    override suspend fun exportDiagnosticReport(report: String): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        val app = application() ?: return null
        return suspendCoroutine { continuation ->
            try {
                Thread({
                    continuation.resume(runCatching { save(app, report) }.getOrNull())
                }, "neptune-diagnostic-export").start()
            } catch (_: Exception) {
                continuation.resume(null)
            }
        }
    }

    @android.annotation.TargetApi(29)
    private fun save(context: Context, report: String): String? {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val filename = "Neptune-Diagnostic-$stamp-${UUID.randomUUID().toString().take(8)}.txt"
        val folder = "${Environment.DIRECTORY_DOWNLOADS}/Neptune-Diagnostics"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        try {
            val output = resolver.openOutputStream(uri, "w") ?: error("Output unavailable")
            output.use { it.write(report.toByteArray(Charsets.UTF_8)) }
            val published = resolver.update(uri, ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }, null, null)
            check(published == 1)
            return "$folder/$filename"
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }
    }
}
