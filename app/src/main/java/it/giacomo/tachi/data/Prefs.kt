package it.giacomo.tachi.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Un'auto scelta da te: indirizzo Bluetooth e nome come lo vede il telefono. */
data class Car(val address: String, val name: String)

/** Impostazioni salvate solo sul telefono. */
object Prefs {
    private const val FILE = "tachimetro"
    private const val KEY_SETUP = "setupDone"
    private const val KEY_CARS = "cars"
    private const val KEY_ASKED_BT = "askedBt"
    private const val KEY_ASKED_NOTIF = "askedNotif"
    private const val KEY_ASKED_LOC = "askedLoc"
    private const val KEY_THEME = "theme"
    private const val KEY_BAR = "barApps"
    private const val KEY_BAR_INIT = "barInit"
    private const val KEY_VOICE = "voiceId"
    private const val KEY_RATE = "voiceRate"
    private const val KEY_SENS = "sensitivity"
    private const val KEY_ASKED_MIC = "askedMic"
    private const val KEY_VOICE_SETUP = "voiceSetupDone"

    /** Massimo di app nella barra. */
    const val BAR_MAX = 6

    /** App proposte la prima volta, se installate. */
    private val BAR_DEFAULTS = listOf(
        "com.spotify.music", "com.whatsapp", "com.waze", "com.google.android.apps.youtube.music",
        "com.samsung.android.dialer", "com.google.android.dialer", "com.google.android.apps.maps", "com.amazon.mp3",
    )

    private val _cars = MutableStateFlow<List<Car>>(emptyList())
    val cars: StateFlow<List<Car>> = _cars.asStateFlow()

    private val _setupDone = MutableStateFlow(false)
    val setupDone: StateFlow<Boolean> = _setupDone.asStateFlow()

    /** Tema: "auto", "day" o "night". */
    private val _theme = MutableStateFlow("auto")
    val theme: StateFlow<String> = _theme.asStateFlow()

    /** App della barra, nell'ordine scelto. */
    private val _bar = MutableStateFlow<List<String>>(emptyList())
    val bar: StateFlow<List<String>> = _bar.asStateFlow()

    /** Voce di Tachi scelta (null = quella predefinita del telefono). */
    private val _voiceId = MutableStateFlow<String?>(null)
    val voiceId: StateFlow<String?> = _voiceId.asStateFlow()

    /** Velocità della voce: 0.85 lenta, 1 normale, 1.2 veloce. */
    private val _voiceRate = MutableStateFlow(1f)
    val voiceRate: StateFlow<Float> = _voiceRate.asStateFlow()

    /** Sensibilità di «Ehi Tachi»: "low", "mid" o "high". */
    private val _sensitivity = MutableStateFlow("mid")
    val sensitivity: StateFlow<String> = _sensitivity.asStateFlow()

    /** Vero dopo la pagina dei permessi per la voce, mostrata una volta sola. */
    private val _voiceSetupDone = MutableStateFlow(false)
    val voiceSetupDone: StateFlow<Boolean> = _voiceSetupDone.asStateFlow()

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        val p = prefs(context)
        _setupDone.value = p.getBoolean(KEY_SETUP, false)
        _cars.value = decode(p.getStringSet(KEY_CARS, emptySet()) ?: emptySet())
        _theme.value = p.getString(KEY_THEME, "auto") ?: "auto"
        _voiceId.value = p.getString(KEY_VOICE, null)
        _voiceRate.value = p.getFloat(KEY_RATE, 1f)
        _sensitivity.value = p.getString(KEY_SENS, "mid") ?: "mid"
        _voiceSetupDone.value = p.getBoolean(KEY_VOICE_SETUP, false)
        if (!p.getBoolean(KEY_BAR_INIT, false)) {
            val installed = BAR_DEFAULTS.filter { context.packageManager.getLaunchIntentForPackage(it) != null }.take(BAR_MAX)
            p.edit().putString(KEY_BAR, installed.joinToString(",")).putBoolean(KEY_BAR_INIT, true).apply()
        }
        _bar.value = p.getString(KEY_BAR, "").orEmpty().split(",").filter { it.isNotBlank() }
        loaded = true
    }

    fun setSetupDone(context: Context) {
        prefs(context).edit().putBoolean(KEY_SETUP, true).apply()
        _setupDone.value = true
    }

    fun addCar(context: Context, car: Car) {
        val list = _cars.value.filterNot { it.address == car.address } + car
        save(context, list)
    }

    fun removeCar(context: Context, address: String) {
        save(context, _cars.value.filterNot { it.address == address })
    }

    /** Se già chiesto una volta, un nuovo rifiuto di Android vuol dire «non chiedere più»: si apre la pagina dell'app. */
    fun askedBluetooth(context: Context) = prefs(context).getBoolean(KEY_ASKED_BT, false)
    fun setAskedBluetooth(context: Context) = prefs(context).edit().putBoolean(KEY_ASKED_BT, true).apply()
    fun askedNotifications(context: Context) = prefs(context).getBoolean(KEY_ASKED_NOTIF, false)
    fun setAskedNotifications(context: Context) = prefs(context).edit().putBoolean(KEY_ASKED_NOTIF, true).apply()

    fun askedLocation(context: Context) = prefs(context).getBoolean(KEY_ASKED_LOC, false)
    fun setAskedLocation(context: Context) = prefs(context).edit().putBoolean(KEY_ASKED_LOC, true).apply()

    fun askedMic(context: Context) = prefs(context).getBoolean(KEY_ASKED_MIC, false)
    fun setAskedMic(context: Context) = prefs(context).edit().putBoolean(KEY_ASKED_MIC, true).apply()

    fun setVoice(context: Context, id: String?) {
        prefs(context).edit().putString(KEY_VOICE, id).apply()
        _voiceId.value = id
    }

    fun setVoiceRate(context: Context, rate: Float) {
        prefs(context).edit().putFloat(KEY_RATE, rate).apply()
        _voiceRate.value = rate
    }

    fun setSensitivity(context: Context, s: String) {
        prefs(context).edit().putString(KEY_SENS, s).apply()
        _sensitivity.value = s
    }

    fun setVoiceSetupDone(context: Context) {
        prefs(context).edit().putBoolean(KEY_VOICE_SETUP, true).apply()
        _voiceSetupDone.value = true
    }

    fun setTheme(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_THEME, mode).apply()
        _theme.value = mode
    }

    fun setBar(context: Context, list: List<String>) {
        val clean = list.distinct().take(BAR_MAX)
        prefs(context).edit().putString(KEY_BAR, clean.joinToString(",")).apply()
        _bar.value = clean
    }

    private fun save(context: Context, list: List<Car>) {
        prefs(context).edit().putStringSet(KEY_CARS, list.map { it.address + "|" + it.name }.toSet()).apply()
        _cars.value = list
    }

    private fun decode(set: Set<String>): List<Car> = set.mapNotNull {
        val i = it.indexOf('|')
        if (i <= 0) null else Car(it.substring(0, i), it.substring(i + 1))
    }.sortedBy { it.name.lowercase() }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
