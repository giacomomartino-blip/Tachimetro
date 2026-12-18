package it.giacomo.tachi.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import kotlin.math.sqrt

/**
 * Ascolta «Ehi Tachi» sul telefono, senza internet, con il modello italiano incluso nell'app.
 * Il microfono è aperto solo mentre [start] è attivo; [stop] lo libera subito.
 */
class WakeWord(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    /** Ogni avvio ha il suo numero: un ascolto vecchio che non si è ancora fermato non disturba quello nuovo. */
    @Volatile private var gen = 0
    private var thread: Thread? = null

    /** Chiamato sul thread principale quando sente la parola di attivazione. */
    var onWake: (() -> Unit)? = null

    /** Volume del microfono da 0 a 1, circa dieci volte al secondo. */
    var onLevel: ((Float) -> Unit)? = null

    /** Le parole che sente in questo momento, per la pagina di prova. */
    var onText: ((String) -> Unit)? = null

    /** Il microfono non si apre: di solito manca il permesso o un'altra app lo sta usando. */
    var onMicError: (() -> Unit)? = null

    val isRunning: Boolean get() = running

    fun start(sensitivity: String) {
        val m = model ?: return
        if (running) return
        running = true
        val my = ++gen
        thread = Thread({ loop(m, sensitivity, my) }, "tachi-ascolto").also { it.start() }
    }

    /** Ferma l'ascolto e aspetta che il microfono sia libero. */
    fun stop() {
        running = false
        val t = thread ?: return
        thread = null
        try { t.join(700) } catch (e: InterruptedException) { }
    }

    @SuppressLint("MissingPermission")
    private fun loop(m: Model, sensitivity: String, my: Int) {
        val rate = 16000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        var rec: AudioRecord? = null
        var r: Recognizer? = null
        var aec: AcousticEchoCanceler? = null
        var ns: NoiseSuppressor? = null
        try {
            // sorgente «conversazione»: il telefono toglie dal microfono la musica che lui stesso suona,
            // così «Ehi Tachi» si sente anche con la musica accesa
            rec = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 8192))
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 8192))
            }
            if (rec.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("microfono")
            val session = rec.audioSessionId
            if (AcousticEchoCanceler.isAvailable()) {
                aec = try { AcousticEchoCanceler.create(session)?.apply { enabled = true } } catch (e: Exception) { null }
            }
            if (NoiseSuppressor.isAvailable()) {
                ns = try { NoiseSuppressor.create(session)?.apply { enabled = true } } catch (e: Exception) { null }
            }
            r = Recognizer(m, rate.toFloat(), WakeRules.grammar(sensitivity))
            val buf = ShortArray(1600)
            rec.startRecording()
            var quietUntil = 0L
            var lastText = ""
            while (running && my == gen) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                var sum = 0.0
                for (i in 0 until n) sum += buf[i].toDouble() * buf[i]
                val level = (sqrt(sum / n) / 3000.0).coerceIn(0.0, 1.0).toFloat()
                onLevel?.let { cb -> main.post { cb(level) } }

                val finished = r.acceptWaveForm(buf, n)
                val text = field(if (finished) r.result else r.partialResult, if (finished) "text" else "partial")
                if (text.isNotBlank() && text != lastText) {
                    lastText = text
                    onText?.let { cb -> main.post { cb(text) } }
                }
                val now = System.currentTimeMillis()
                if (now > quietUntil && WakeRules.isWake(text, !finished, sensitivity)) {
                    r.reset()
                    quietUntil = now + 1500
                    main.post { if (running && my == gen) onWake?.invoke() }
                }
            }
        } catch (e: Throwable) {
            if (my == gen) {
                if (running) main.post { onMicError?.invoke() }
                running = false
            }
        } finally {
            try { aec?.release() } catch (e: Exception) { }
            try { ns?.release() } catch (e: Exception) { }
            try { rec?.stop() } catch (e: Exception) { }
            try { rec?.release() } catch (e: Exception) { }
            try { r?.close() } catch (e: Exception) { }
        }
    }

    private fun field(json: String?, key: String): String =
        try { JSONObject(json ?: "{}").optString(key, "") } catch (e: Exception) { "" }

    companion object {
        @Volatile private var model: Model? = null

        /** null = in preparazione, true = pronto, false = non disponibile. */
        @Volatile var modelReady: Boolean? = null
            private set

        /** Prepara il modello italiano (la prima volta lo copia, qualche secondo). [done] sul thread principale. */
        fun prepare(context: Context, done: (Boolean) -> Unit) {
            if (model != null) { done(true); return }
            modelReady = null
            try {
                StorageService.unpack(
                    context.applicationContext, "model-it", "model",
                    { m -> model = m; modelReady = true; done(true) },
                    { _ -> modelReady = false; done(false) },
                )
            } catch (e: Throwable) {
                modelReady = false
                done(false)
            }
        }
    }
}
