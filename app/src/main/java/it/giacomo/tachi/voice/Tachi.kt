package it.giacomo.tachi.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import it.giacomo.tachi.data.Apps
import it.giacomo.tachi.data.Prefs
import it.giacomo.tachi.session.Phase
import it.giacomo.tachi.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

enum class VoiceStage { OFF, WAITING, SPEAKING, LISTENING }

/** Cosa mostrare a schermo: [said] è l'ultima frase di Tachi, [heard] quello che sta capendo. */
data class VoiceUi(val stage: VoiceStage = VoiceStage.OFF, val said: String? = null, val heard: String? = null)

/**
 * L'assistente: aspetta «Ehi Tachi» (o la pressione lunga sul logo), dice «Dimmi»,
 * ascolta la frase con il riconoscimento vocale di Google e esegue il comando.
 * Vive dentro il servizio dell'app: parte con lui e si ferma con lui. Tutto sul thread principale.
 */
object Tachi {
    val ui = MutableStateFlow(VoiceUi())
    val voices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val ttsReady = MutableStateFlow<Boolean?>(null)
    val modelReady = MutableStateFlow<Boolean?>(null)
    val micProblem = MutableStateFlow(false)

    /** Pagina «Prova la sensibilità»: si conta invece di attivarsi. */
    val testMode = MutableStateFlow(false)
    val testHits = MutableStateFlow<List<Long>>(emptyList())
    val level = MutableStateFlow(0f)

    /** Vero mentre il microfono aspetta «Ehi Tachi». */
    val wakeOn = MutableStateFlow(false)

    /** Ultime parole sentite dal riconoscimento di «Ehi Tachi». */
    val lastHeard = MutableStateFlow("")

    /** Chiude Tachimetro del tutto (lo imposta il servizio). */
    var closeApp: (() -> Unit)? = null

    private const val PAUSE_MS = 5_000L
    private const val SILENCE_MS = 10_000L

    private val main = Handler(Looper.getMainLooper())
    private var ctx: Context? = null
    private var speaker: Speaker? = null
    private var wake: WakeWord? = null
    private var recognizer: SpeechRecognizer? = null
    private var focus: AudioFocusRequest? = null

    private var enabled = false
    private var busy = false
    private var retried = false
    private var confirmClose = false
    private var listenStart = 0L
    private var heardSomething = false

    fun start(context: Context) {
        if (ctx != null) return
        val c = context.applicationContext
        ctx = c
        ui.value = VoiceUi(VoiceStage.WAITING)
        speaker = Speaker(c) { list ->
            voices.value = list
            ttsReady.value = speaker?.ready == true
        }
        wake = WakeWord(c).apply {
            onWake = { heard() }
            onLevel = { level.value = it }
            onText = { lastHeard.value = it }
            onMicError = {
                micProblem.value = true
                wakeOn.value = false
                // un'altra app ha il microfono (una chiamata, un altro assistente): riprovo tra poco
                main.postDelayed({ refreshWake() }, 5_000)
            }
        }
        modelReady.value = null
        WakeWord.prepare(c) { ok ->
            modelReady.value = ok
            refreshWake()
        }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        wake?.stop()
        wake = null
        endRecognizer()
        speaker?.shutdown()
        speaker = null
        abandonFocus()
        ctx = null
        busy = false
        enabled = false
        wakeOn.value = false
        ui.value = VoiceUi(VoiceStage.OFF)
    }

    /** Ascolto attivo solo con l'auto collegata o in prova (oppure nella pagina di prova). */
    fun setEnabled(on: Boolean) {
        if (enabled == on) return
        enabled = on
        if (!on && busy) finish()
        refreshWake()
    }

    fun setTestMode(on: Boolean) {
        testMode.value = on
        if (on) testHits.value = emptyList()
        refreshWake()
    }

    fun resetTest() {
        testHits.value = emptyList()
    }

    /** Sensibilità o permesso cambiati: riparte l'ascolto con le nuove regole. */
    fun restartWake() {
        wake?.stop()
        wakeOn.value = false
        refreshWake()
    }

    /** Fa sentire la voce scelta, dalle Impostazioni. */
    fun preview(text: String) {
        val s = speaker ?: return
        applyVoicePrefs()
        s.say(text)
    }

    /** Pressione lunga sul logo: come dire «Ehi Tachi». */
    fun activate() {
        if (ctx == null || busy) return
        if (!hasMic()) return
        if (inCall()) return
        busy = true
        retried = false
        confirmClose = false
        wake?.stop()
        wakeOn.value = false
        requestFocus()
        say("Dimmi") { listen() }
    }

    // ---------------- ascolto della parola di attivazione ----------------

    private fun heard() {
        if (testMode.value) {
            testHits.value = (listOf(System.currentTimeMillis()) + testHits.value).take(20)
            return
        }
        activate()
    }

    private fun refreshWake() {
        val w = wake ?: return
        val shouldRun = (enabled || testMode.value) && !busy && hasMic() && modelReady.value == true
        if (shouldRun && !w.isRunning) {
            micProblem.value = false
            w.start(Prefs.sensitivity.value)
        } else if (!shouldRun && w.isRunning) {
            w.stop()
        }
        wakeOn.value = w.isRunning
        if (!busy) ui.value = VoiceUi(if (shouldRun) VoiceStage.WAITING else VoiceStage.OFF)
    }

    // ---------------- dialogo ----------------

    private fun say(text: String, after: () -> Unit) {
        ui.value = VoiceUi(VoiceStage.SPEAKING, said = text)
        applyVoicePrefs()
        val s = speaker
        if (s == null) { after(); return }
        s.say(text, after)
    }

    private fun listen() {
        val c = ctx ?: return finish()
        if (!SpeechRecognizer.isRecognitionAvailable(c)) {
            say("Il riconoscimento vocale di Google non è disponibile") { finish() }
            return
        }
        listenStart = System.currentTimeMillis()
        heardSomething = false
        startRecognizer()
    }

    private fun startRecognizer() {
        val c = ctx ?: return finish()
        endRecognizer()
        ui.value = VoiceUi(VoiceStage.LISTENING, said = ui.value.said)
        val sr = try { SpeechRecognizer.createSpeechRecognizer(c) } catch (e: Exception) { null }
        if (sr == null) { finish(); return }
        recognizer = sr
        sr.setRecognitionListener(listener)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, PAUSE_MS)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, PAUSE_MS)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, c.packageName)
        try { sr.startListening(intent) } catch (e: Exception) { finish() }
        main.removeCallbacks(silenceCheck)
        main.postDelayed(silenceCheck, SILENCE_MS)
    }

    /** Dopo 10 secondi senza parole smette di ascoltare. */
    private val silenceCheck = Runnable {
        if (busy && ui.value.stage == VoiceStage.LISTENING && !heardSomething) finish()
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { heardSomething = true; main.removeCallbacks(silenceCheck) }
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partial: Bundle?) {
            val t = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!t.isNullOrBlank()) {
                heardSomething = true
                ui.value = ui.value.copy(heard = t)
            }
        }

        override fun onResults(results: Bundle?) {
            main.removeCallbacks(silenceCheck)
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            endRecognizer()
            if (list.isEmpty()) notUnderstood() else handle(list)
        }

        override fun onError(error: Int) {
            main.removeCallbacks(silenceCheck)
            endRecognizer()
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    val elapsed = System.currentTimeMillis() - listenStart
                    when {
                        heardSomething -> notUnderstood()
                        elapsed < SILENCE_MS -> main.postDelayed({ if (busy) startRecognizer() }, 150)
                        else -> finish()
                    }
                }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    say("Non riesco a capire senza internet") { finish() }
                else -> finish()
            }
        }
    }

    private fun notUnderstood() {
        if (!retried) {
            retried = true
            say("Non ho capito, ripeti") { listen() }
        } else {
            finish()
        }
    }

    private fun handle(candidates: List<String>) {
        val c = ctx ?: return finish()
        ui.value = ui.value.copy(heard = candidates.first())
        if (confirmClose) {
            confirmClose = false
            if (candidates.any { CommandParser.isYes(it) }) {
                say("Va bene") { finish(); closeApp?.invoke() }
            } else {
                say("Va bene, resto aperto") { finish() }
            }
            return
        }
        // tra le possibili trascrizioni scelgo la prima che è un comando
        val cmd = candidates.map { CommandParser.parse(it) }.firstOrNull { it != Command.Unknown } ?: Command.Unknown
        when (cmd) {
            is Command.Open -> {
                val pkg = AppMatcher.match(cmd.name, Apps.labels(c))
                if (pkg == null) {
                    say("Non trovo ${cmd.name}") { finish() }
                } else {
                    val label = Apps.label(c, pkg) ?: cmd.name
                    say("Apro $label") {
                        finish()
                        Apps.launch(c, pkg)
                    }
                }
            }
            Command.Dashboard -> say("Va bene") { finish(); Apps.showDashboard(c) }
            is Command.Close -> {
                val pkg = cmd.name?.let { AppMatcher.match(it, Apps.labels(c)) } ?: Session.frontApp.value
                if (cmd.name != null && pkg == null) {
                    say("Non trovo ${cmd.name}") { finish() }
                    return
                }
                // la pausa subito, mentre la musica è già ferma per Tachi; poi un controllo dopo che ho finito
                MediaControl.pause(c, pkg)
                say("Va bene") {
                    finish()
                    Apps.closed(c, pkg)
                    main.postDelayed({ ctx?.let { MediaControl.pauseIfPlaying(it, pkg) } }, 900)
                }
            }
            Command.CloseTachimetro -> {
                confirmClose = true
                retried = true
                say("Chiudo Tachimetro?") { listen() }
            }
            is Command.Theme -> {
                Prefs.setTheme(c, cmd.mode)
                say("Va bene") { finish() }
            }
            Command.Status -> say("Va bene") { finish(); Apps.showDashboard(c, "status") }
            Command.Settings -> say("Va bene") { finish(); Apps.showDashboard(c, "settings") }
            Command.Time -> {
                val now = LocalTime.now()
                say(SpokenTime.say(now.hour, now.minute)) { finish() }
            }
            Command.Unknown -> notUnderstood()
        }
    }

    /** Fine del dialogo: la musica riprende e torna l'ascolto di «Ehi Tachi». */
    private fun finish() {
        main.removeCallbacks(silenceCheck)
        endRecognizer()
        speaker?.stop()
        abandonFocus()
        busy = false
        confirmClose = false
        ui.value = VoiceUi(VoiceStage.WAITING)
        // il microfono resta a Google ancora un istante
        main.postDelayed({ refreshWake() }, 400)
    }

    private fun endRecognizer() {
        recognizer?.let {
            try { it.cancel() } catch (e: Exception) { }
            try { it.destroy() } catch (e: Exception) { }
        }
        recognizer = null
    }

    // ---------------- audio ----------------

    /** Mentre Tachi ascolta e parla, la musica va in pausa; una chiamata ha la precedenza e interrompe Tachi. */
    private fun requestFocus() {
        val am = ctx?.getSystemService(AudioManager::class.java) ?: return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    main.post { if (busy && inCall()) finish() }
                }
            }
            .build()
        focus = req
        am.requestAudioFocus(req)
    }

    private fun abandonFocus() {
        val am = ctx?.getSystemService(AudioManager::class.java)
        focus?.let { am?.abandonAudioFocusRequest(it) }
        focus = null
    }

    private fun inCall(): Boolean {
        val am = ctx?.getSystemService(AudioManager::class.java) ?: return false
        return am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION || am.mode == AudioManager.MODE_RINGTONE
    }

    private fun hasMic(): Boolean {
        val c = ctx ?: return false
        return ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    private fun applyVoicePrefs() {
        speaker?.voiceId = Prefs.voiceId.value
        speaker?.rate = Prefs.voiceRate.value
    }

    /** Vero se la fase consente l'ascolto. */
    fun phaseAllows(p: Phase) = p == Phase.ACTIVE || p == Phase.TEST
}
