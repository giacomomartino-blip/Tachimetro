package it.giacomo.tachi.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.lifecycleScope
import it.giacomo.tachi.BuildConfig
import it.giacomo.tachi.car.CarLink
import it.giacomo.tachi.data.Apps
import it.giacomo.tachi.data.Car
import it.giacomo.tachi.data.CrashLog
import it.giacomo.tachi.data.Prefs
import it.giacomo.tachi.map.MapController
import it.giacomo.tachi.service.DriveService
import it.giacomo.tachi.session.Phase
import it.giacomo.tachi.session.Session
import it.giacomo.tachi.theme.AutoTheme
import it.giacomo.tachi.theme.Sun
import it.giacomo.tachi.voice.MediaControl
import it.giacomo.tachi.voice.MediaListener
import it.giacomo.tachi.voice.Tachi
import androidx.compose.runtime.mutableStateListOf
import android.content.ComponentName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime

/** Le schermate raggiungibili oltre a quella principale. */
private enum class Route { HOME, STATUS, SETTINGS, ADD_CAR, BAR_APPS, VOICE, VOICE_TEST }

class MainActivity : ComponentActivity() {
    private val multiWindow = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        enableEdgeToEdge()
        hideSystemBars()
        Prefs.load(this)
        // ogni apertura riparte pulita; se il servizio è già attivo (app riaperta) non lo tocco
        if (savedInstanceState == null && !Session.serviceRunning.value) Session.opened()
        multiWindow.value = isInMultiWindowMode
        addOnMultiWindowModeChangedListener { info -> multiWindow.value = info.isInMultiWindowMode }

        // quando l'app va chiusa del tutto, anche se la schermata non è in primo piano
        lifecycleScope.launch {
            Session.closed.collect { if (it) finishAndRemoveTask() }
        }
        setContent { App() }
    }

    override fun onStart() {
        super.onStart()
        Session.uiVisible.value = true
        hideSystemBars()
        startServiceIfReady()
        DriveService.refresh(this)
    }

    override fun onStop() {
        Session.uiVisible.value = false
        // con un'altra app davanti la mappa si spegne: Google proverebbe a tenerla viva con un servizio suo,
        // che Android blocca chiudendo l'app. Si riaccende al ritorno sul cruscotto.
        if (!isChangingConfigurations) MapController.release()
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing) MapController.release()
        super.onDestroy()
    }

    fun startServiceIfReady() {
        if (Prefs.setupDone.value && CarLink.hasPermission(this) && !Session.serviceRunning.value && !Session.closed.value) {
            DriveService.start(this)
        }
    }

    /** Chiusura completa da pulsante: nulla resta in esecuzione. */
    fun closeApp() {
        MapController.release()
        Session.requestClose()
        DriveService.stop(this)
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun hasNotifications(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(this).areNotificationsEnabled()

    fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    fun hasMic(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasOverlay(): Boolean = Settings.canDrawOverlays(this)

    /** Accesso alle notifiche: serve solo per mettere in pausa la musica di un'app precisa. */
    fun openMediaAccess() {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(this, MediaListener::class.java).flattenToString())
        try { startActivity(detail) } catch (e: Exception) {
            try { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (e2: Exception) { openAppSettings() }
        }
    }

    fun openOverlaySettings() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (e: Exception) { openAppSettings() }
    }

    fun openTtsSettings() {
        try { startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
    }

    fun openBluetoothSettings() {
        try { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } catch (e: Exception) { }
    }

    @Composable
    private fun App() {
        val setupDone by Prefs.setupDone.collectAsState()
        val cars by Prefs.cars.collectAsState()
        val themeMode by Prefs.theme.collectAsState()
        val barPkgs by Prefs.bar.collectAsState()
        val session by Session.state.collectAsState()
        val serviceRunning by Session.serviceRunning.collectAsState()
        val opened by Session.openedApps.collectAsState()
        val mapProblem by Session.mapProblem.collectAsState()
        val voiceUi by Tachi.ui.collectAsState()
        val voiceSetupDone by Prefs.voiceSetupDone.collectAsState()
        val voices by Tachi.voices.collectAsState()
        val ttsReady by Tachi.ttsReady.collectAsState()
        val modelReady by Tachi.modelReady.collectAsState()
        val micProblem by Tachi.micProblem.collectAsState()
        val voiceId by Prefs.voiceId.collectAsState()
        val voiceRate by Prefs.voiceRate.collectAsState()
        val sensitivity by Prefs.sensitivity.collectAsState()
        val testHits by Tachi.testHits.collectAsState()
        val navRequest by Session.navRequest.collectAsState()
        val wakeOn by Tachi.wakeOn.collectAsState()
        val lastHeard by Tachi.lastHeard.collectAsState()
        val inMultiWindow by multiWindow

        // al ritorno dalle impostazioni del telefono ricontrollo permessi e Bluetooth
        var refresh by remember { mutableIntStateOf(0) }
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        val lifeState by owner.lifecycle.currentStateAsState()
        val visible = lifeState.isAtLeast(Lifecycle.State.STARTED)

        val hasBt = remember(refresh) { CarLink.hasPermission(this) }
        val hasNotif = remember(refresh) { hasNotifications() }
        val hasLoc = remember(refresh) { hasLocationPermission(this) }
        val hasMic = remember(refresh) { hasMic() }
        val hasMedia = remember(refresh) { MediaControl.hasAccess(this) }
        val hasOverlay = remember(refresh) { hasOverlay() }
        val btOn = remember(refresh, session) { CarLink.isEnabled(this) }
        var locPromptDone by remember { mutableStateOf(Prefs.askedLocation(this)) }

        val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++; startServiceIfReady() }
        val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
        val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
        val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh++ }
        val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            refresh++
            DriveService.refresh(this)
        }

        fun askMic() {
            if (Prefs.askedMic(this) && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) && !hasMic()) {
                openAppSettings()
            } else {
                Prefs.setAskedMic(this)
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        fun askBt() {
            if (Prefs.askedBluetooth(this) && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)) {
                openAppSettings()
            } else {
                Prefs.setAskedBluetooth(this)
                btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }

        fun askNotif() {
            val denied = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (!denied || (Prefs.askedNotifications(this) && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                // permesso già dato ma notifiche spente, oppure rifiutato per sempre: pagina dell'app
                openAppSettings()
            } else {
                Prefs.setAskedNotifications(this)
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        fun askLoc() {
            if (Prefs.askedLocation(this) && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) && !hasLocationPermission(this)) {
                openAppSettings()
            } else {
                Prefs.setAskedLocation(this)
                locLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }

        var route by rememberSaveable { mutableStateOf(Route.HOME) }

        // pagina chiesta a voce o dal pulsante fisso
        LaunchedEffect(navRequest) {
            when (navRequest) {
                "home" -> route = Route.HOME
                "status" -> route = Route.STATUS
                "settings" -> route = Route.SETTINGS
            }
            if (navRequest != null) Session.navRequest.value = null
        }
        val dashboard = setupDone && hasBt && route == Route.HOME && (session.phase == Phase.ACTIVE || session.phase == Phase.TEST)

        // ---- tema giorno e notte ----
        val liveState = rememberLiveLocation(enabled = dashboard && visible && hasLoc, permissionKey = hasLoc)
        val luxState = rememberLux(enabled = themeMode == "auto" && visible)
        val auto = remember { AutoTheme() }
        var dark by remember { mutableStateOf(true) }
        LaunchedEffect(themeMode, hasLoc) {
            while (true) {
                val now = System.currentTimeMillis()
                val here = liveState.value ?: lastKnown(this@MainActivity)?.let { LiveLoc(it.latitude, it.longitude, null) }
                val sunNight = if (here != null) Sun.isNight(now, here.lat, here.lng) else LocalTime.now().hour !in 7..18
                dark = when (themeMode) {
                    "day" -> false
                    "night" -> true
                    else -> auto.isDark(now, sunNight, luxState.value)
                }
                delay(2000)
            }
        }

        // ---- schermo acceso solo con l'auto collegata o in prova ----
        val keepOn = session.phase == Phase.ACTIVE || session.phase == Phase.TEST
        DisposableEffect(keepOn) {
            if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose { }
        }
        // in attesa la mappa non serve: smette di leggere la posizione
        LaunchedEffect(session.phase) {
            if (session.phase == Phase.WAITING) MapController.release()
        }

        CompositionLocalProvider(LocalPal provides if (dark) NightPal else DayPal) {
            // se l'ultima volta l'app si è chiusa per un errore, prima di tutto mostro il motivo
            var crash by remember { mutableStateOf(CrashLog.read(this@MainActivity)) }
            val report = crash
            if (report != null) {
                CrashScreen(
                    report,
                    onCopy = {
                        val cm = getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Errore Tachimetro", report))
                    },
                    onContinue = {
                        CrashLog.clear(this@MainActivity)
                        crash = null
                    },
                )
                return@CompositionLocalProvider
            }
            // ---- configurazione guidata, o permesso Bluetooth tolto dopo, o permesso posizione mai chiesto ----
            var setupStep by rememberSaveable { mutableIntStateOf(1) }
            if (!setupDone || !hasBt || (!hasLoc && !locPromptDone)) {
                if (setupStep == 1 || !hasBt || setupDone) {
                    PermissionsScreen(hasBt, hasNotif, hasLoc, ::askBt, ::askNotif, ::askLoc) {
                        Prefs.setAskedLocation(this)
                        locPromptDone = true
                        if (setupDone) startServiceIfReady() else setupStep = 2
                    }
                    return@CompositionLocalProvider
                }
                CarPicker(onboarding = true, cars = cars, onDone = {
                    Prefs.setSetupDone(this)
                    startServiceIfReady()
                }, onBack = { setupStep = 1 })
                BackHandler { setupStep = 1 }
                return@CompositionLocalProvider
            }

            // ---- permessi per la voce, chiesti una volta sola ----
            if (!voiceSetupDone) {
                VoicePermissionsScreen(
                    hasMic, hasMedia, hasOverlay,
                    onMic = ::askMic, onMedia = ::openMediaAccess, onOverlay = ::openOverlaySettings,
                    onNext = {
                        Prefs.setVoiceSetupDone(this)
                        DriveService.refresh(this)
                    },
                )
                return@CompositionLocalProvider
            }

            BackHandler {
                route = when (route) {
                    Route.HOME -> { moveTaskToBack(true); Route.HOME }
                    Route.ADD_CAR, Route.BAR_APPS, Route.VOICE -> Route.SETTINGS
                    Route.VOICE_TEST -> Route.VOICE
                    else -> Route.HOME
                }
            }

            when (route) {
                Route.STATUS -> {
                    val rows = statusRows(btOn, hasBt, hasNotif, hasLoc, cars, session.phase, session.carName, serviceRunning, mapProblem,
                        fixBt = { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                        fixBtPerm = ::askBt, fixNotif = ::askNotif, fixLoc = ::askLoc, fixCar = { route = Route.ADD_CAR }) +
                        voiceRows(hasMic, hasMedia, hasOverlay, modelReady, ttsReady, voices.isNotEmpty(), micProblem, ::askMic)
                    val problems = rows.filterNot { it.ok }
                    val summary = when {
                        problems.isEmpty() -> "Tutto in ordine."
                        problems.size == 1 && problems[0].title == "Auto collegata" ->
                            "Tutto in ordine tranne il collegamento: Tachimetro si attiva appena l'auto è accesa."
                        else -> "Da sistemare: " + problems.joinToString(", ") { it.title.lowercase() } + ". Tocca «Sistema» per andare dritto alla soluzione."
                    }
                    StatusScreen(rows, summary) { route = Route.HOME }
                }
                Route.SETTINGS -> SettingsScreen(
                    cars = cars,
                    version = BuildConfig.VERSION_NAME,
                    theme = themeMode,
                    onTheme = { Prefs.setTheme(this, it) },
                    onBarApps = { route = Route.BAR_APPS },
                    onVoice = { route = Route.VOICE },
                    onRemove = { Prefs.removeCar(this, it.address) },
                    onAdd = { route = Route.ADD_CAR },
                    onOpenSystem = ::openAppSettings,
                    onBack = { route = Route.HOME },
                )
                Route.VOICE -> VoiceSettingsScreen(
                    voices = voices,
                    ttsReady = ttsReady,
                    voiceId = voiceId,
                    rate = voiceRate,
                    sensitivity = sensitivity,
                    onVoice = { Prefs.setVoice(this, it); Tachi.preview("Apro Spotify") },
                    onRate = { Prefs.setVoiceRate(this, it); Tachi.preview("Apro Spotify") },
                    onSensitivity = { Prefs.setSensitivity(this, it) },
                    onListen = { Tachi.preview("Apro Spotify") },
                    onTest = { route = Route.VOICE_TEST },
                    onTtsSettings = ::openTtsSettings,
                    onBack = { route = Route.SETTINGS },
                )
                Route.VOICE_TEST -> {
                    val levels = remember { mutableStateListOf<Float>().apply { repeat(24) { add(0f) } } }
                    DisposableEffect(Unit) {
                        Tachi.setTestMode(true)
                        onDispose { Tachi.setTestMode(false) }
                    }
                    LaunchedEffect(Unit) {
                        Tachi.level.collect { l ->
                            levels.removeAt(0)
                            levels.add(l)
                        }
                    }
                    VoiceTestScreen(
                        hasMic = hasMic,
                        modelReady = modelReady,
                        levels = levels.toList(),
                        hits = testHits,
                        heard = lastHeard,
                        sensitivity = sensitivity,
                        onSensitivity = { Prefs.setSensitivity(this, it) },
                        onReset = { Tachi.resetTest() },
                        onAskMic = ::askMic,
                        onBack = { route = Route.VOICE },
                    )
                }
                Route.ADD_CAR -> CarPicker(onboarding = false, cars = cars, onDone = { route = Route.SETTINGS }, onBack = { route = Route.SETTINGS })
                Route.BAR_APPS -> {
                    val installed by produceState<List<it.giacomo.tachi.data.AppInfo>?>(null) {
                        value = withContext(Dispatchers.IO) { Apps.installed(this@MainActivity) }
                    }
                    val bar = remember(barPkgs) { barPkgs.mapNotNull { Apps.info(this, it) } }
                    BarAppsScreen(bar, installed, onChange = { Prefs.setBar(this, it) }, onBack = { route = Route.SETTINGS })
                }
                Route.HOME -> when (session.phase) {
                    Phase.ACTIVE, Phase.TEST -> {
                        val bar = remember(barPkgs) { barPkgs.mapNotNull { Apps.info(this, it) } }
                        val live = liveState.value
                        DashboardScreen(
                            DashboardData(
                                test = session.phase == Phase.TEST,
                                carName = session.carName,
                                speedKmh = live?.speedKmh,
                                hasLocation = hasLoc,
                                mapProblem = mapProblem,
                                bar = bar,
                                opened = opened,
                                inMultiWindow = inMultiWindow,
                                voice = voiceUi,
                                wakeOn = wakeOn,
                            ),
                            DashboardActions(
                                onAskLocation = ::askLoc,
                                onApp = { Apps.launch(this, it) },
                                onHome = { },
                                onSettings = { route = Route.SETTINGS },
                                onClose = ::closeApp,
                                onTalk = { Tachi.activate() },
                            ),
                        )
                    }
                    Phase.LEAVING, Phase.CLOSING -> LeavingScreen(session.secondsLeft, onStay = { Session.stayHere() }, onCloseNow = ::closeApp)
                    Phase.WAITING -> WaitingScreen(
                        btOn = btOn,
                        carNames = cars.map { it.name },
                        onEnableBt = { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                        onAddCar = { route = Route.ADD_CAR },
                        onTest = { Session.startTest() },
                        onSettings = { route = Route.SETTINGS },
                        onStatus = { route = Route.STATUS },
                        onClose = ::closeApp,
                    )
                }
            }
        }
    }

    /** Righe della pagina Stato, con l'azione del pulsante «Sistema» dove c'è un problema. */
    private fun statusRows(
        btOn: Boolean, hasBt: Boolean, hasNotif: Boolean, hasLoc: Boolean, cars: List<Car>,
        phase: Phase, carName: String?, serviceRunning: Boolean, mapProblem: String?,
        fixBt: () -> Unit, fixBtPerm: () -> Unit, fixNotif: () -> Unit, fixLoc: () -> Unit, fixCar: () -> Unit,
    ): List<StatusRow> {
        val mapOk = BuildConfig.HAS_MAPS_KEY && hasLoc && mapProblem == null
        return listOf(
            StatusRow("Bluetooth", if (btOn) "Acceso" else "Spento", btOn, fixBt),
            StatusRow("Permesso dispositivi vicini", if (hasBt) "Concesso" else "Mancante", hasBt, fixBtPerm),
            StatusRow("Permesso notifiche", if (hasNotif) "Concesso" else "Mancante", hasNotif, fixNotif),
            StatusRow("Permesso posizione", if (hasLoc) "Concesso" else "Mancante", hasLoc, fixLoc),
            StatusRow("Auto scelta", if (cars.isEmpty()) "Nessuna" else cars.joinToString(", ") { it.name }, cars.isNotEmpty(), fixCar),
            StatusRow(
                "Auto collegata",
                when (phase) {
                    Phase.ACTIVE -> "Sì, ${carName.orEmpty()}"
                    Phase.LEAVING -> "Scollegata da poco"
                    Phase.TEST -> "No, sei in prova senza auto"
                    else -> "Non ancora: accendi l'auto"
                },
                phase == Phase.ACTIVE,
                if (btOn && cars.isNotEmpty()) ::openBluetoothSettings else null,
            ),
            StatusRow(
                "Mappa Google",
                when {
                    !BuildConfig.HAS_MAPS_KEY -> "Manca la chiave di Google Maps"
                    !hasLoc -> "Serve il permesso di posizione"
                    mapProblem != null -> mapProblem
                    else -> "Pronta"
                },
                mapOk,
                if (!hasLoc) fixLoc else null,
            ),
            StatusRow(
                "Notifica «Tachimetro attivo»",
                when {
                    !serviceRunning -> "Non attiva"
                    !hasNotif -> "Nascosta: mancano le notifiche"
                    else -> "Visibile, con il pulsante Chiudi"
                },
                serviceRunning && hasNotif,
                if (!hasNotif) fixNotif else null,
            ),
        )
    }

    /** Righe della pagina Stato per la voce. */
    private fun voiceRows(
        hasMic: Boolean, hasMedia: Boolean, hasOverlay: Boolean, modelReady: Boolean?, ttsReady: Boolean?, hasVoices: Boolean,
        micProblem: Boolean, fixMic: () -> Unit,
    ): List<StatusRow> = listOf(
        StatusRow("Permesso microfono", if (hasMic) "Concesso" else "Mancante: Tachi non ti sente", hasMic, fixMic),
        StatusRow("Accesso alle notifiche", if (hasMedia) "Concesso" else "Mancante: «chiudi» non mette in pausa la musica", hasMedia, ::openMediaAccess),
        StatusRow("Mostra sopra altre app", if (hasOverlay) "Concesso" else "Mancante: niente pulsante fisso", hasOverlay, ::openOverlaySettings),
        StatusRow(
            "Ascolto di «Ehi Tachi»",
            when {
                !hasMic -> "Serve il permesso del microfono"
                modelReady == null -> "In preparazione"
                modelReady == false -> "Non disponibile in questa versione"
                micProblem -> "Microfono occupato da un'altra app"
                else -> "Pronto, senza internet"
            },
            hasMic && modelReady == true && !micProblem,
            if (!hasMic) fixMic else null,
        ),
        StatusRow(
            "Voce di Tachi",
            when {
                ttsReady == null -> "In preparazione"
                ttsReady == false || !hasVoices -> "Manca la voce italiana di Google"
                else -> "Pronta"
            },
            ttsReady == true && hasVoices,
            if (ttsReady == false || (ttsReady == true && !hasVoices)) ::openTtsSettings else null,
        ),
    )

    @Composable
    private fun CarPicker(onboarding: Boolean, cars: List<Car>, onDone: () -> Unit, onBack: () -> Unit) {
        var refresh by remember { mutableIntStateOf(0) }
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        val devices = remember(refresh) { CarLink.paired(this) }
        var selected by rememberSaveable { mutableStateOf<String?>(null) }
        if (!onboarding) BackHandler(onBack = onBack)
        CarPickerScreen(
            devices = devices,
            already = cars.map { it.address }.toSet(),
            selected = selected,
            onboarding = onboarding,
            onSelect = { selected = it },
            onBack = onBack,
            onSave = {
                devices.firstOrNull { it.address == selected }?.let { d ->
                    Prefs.addCar(this, Car(d.address, d.name))
                    onDone()
                }
            },
            onOpenBluetooth = ::openBluetoothSettings,
        )
    }
}
