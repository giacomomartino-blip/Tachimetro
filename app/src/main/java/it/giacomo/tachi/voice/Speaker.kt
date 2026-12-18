package it.giacomo.tachi.voice

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Una voce italiana installata sul telefono. */
data class VoiceOption(val id: String, val label: String, val needsInternet: Boolean)

/** La voce di Tachi: sintesi vocale di Google sul telefono. */
class Speaker(context: Context, private val onReady: (List<VoiceOption>) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val done = HashMap<String, () -> Unit>()
    private var counter = 0
    private var tts: TextToSpeech? = null

    var ready = false
        private set

    /** Voce scelta (id) e velocità, letti a ogni frase. */
    var voiceId: String? = null
    var rate: Float = 1f

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            main.post {
                val t = tts ?: return@post
                if (status == TextToSpeech.SUCCESS) {
                    t.language = Locale.ITALIAN
                    t.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) = finish(id)
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) = finish(id)
                        override fun onError(id: String?, errorCode: Int) = finish(id)
                        override fun onStop(id: String?, interrupted: Boolean) = finish(id)
                    })
                    ready = true
                    onReady(voices())
                } else {
                    onReady(emptyList())
                }
            }
        }
    }

    /** Voci italiane, prima quelle che funzionano senza internet. */
    fun voices(): List<VoiceOption> {
        val t = tts ?: return emptyList()
        val list = try { t.voices?.toList().orEmpty() } catch (e: Exception) { emptyList() }
        return list
            .filter { it.locale.language == "it" && (it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true) }
            .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
            .mapIndexed { i, v -> VoiceOption(v.name, "Voce ${i + 1}", v.isNetworkConnectionRequired) }
    }

    /** Dice [text]; [after] arriva sul thread principale quando ha finito (o se non può parlare). */
    fun say(text: String, after: () -> Unit = {}) {
        val t = tts
        if (t == null || !ready) {
            main.post(after)
            return
        }
        val wanted = voiceId
        if (wanted != null) {
            try { t.voices?.firstOrNull { it.name == wanted }?.let { t.voice = it } } catch (e: Exception) { }
        }
        t.setSpeechRate(rate)
        val id = "tachi-${counter++}"
        done[id] = after
        val r = t.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
        if (r != TextToSpeech.SUCCESS) finish(id)
    }

    fun stop() {
        try { tts?.stop() } catch (e: Exception) { }
    }

    fun shutdown() {
        ready = false
        done.clear()
        try { tts?.stop(); tts?.shutdown() } catch (e: Exception) { }
        tts = null
    }

    private fun finish(id: String?) {
        main.post {
            val f = id?.let { done.remove(it) } ?: return@post
            f()
        }
    }
}
