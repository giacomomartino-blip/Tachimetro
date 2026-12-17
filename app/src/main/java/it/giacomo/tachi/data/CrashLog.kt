package it.giacomo.tachi.data

import android.content.Context
import android.os.Build
import it.giacomo.tachi.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime

/**
 * Se l'app si chiude per un errore, ne salva la descrizione sul telefono.
 * Alla riapertura Tachimetro la mostra, così si può copiare e capire cosa è successo.
 */
object CrashLog {
    private const val FILE = "ultimo_errore.txt"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(app.filesDir, FILE).writeText(
                    "Tachimetro ${BuildConfig.VERSION_NAME}, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n" +
                        "${LocalDateTime.now()}\n\n$sw",
                )
            } catch (e: Exception) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = try {
        File(context.filesDir, FILE).takeIf { it.exists() }?.readText()
    } catch (e: Exception) {
        null
    }

    fun clear(context: Context) {
        try { File(context.filesDir, FILE).delete() } catch (e: Exception) { }
    }
}
