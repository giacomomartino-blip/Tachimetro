package it.giacomo.tachi.map

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.GoogleMap
import com.google.android.libraries.navigation.ForceNightMode
import com.google.android.libraries.navigation.NavigationApi
import com.google.android.libraries.navigation.NavigationView
import com.google.android.libraries.navigation.Navigator
import it.giacomo.tachi.BuildConfig
import it.giacomo.tachi.session.Session

/**
 * La mappa di Google. È la stessa del navigatore che arriverà con il modulo 4:
 * per ora segue l'auto con il nord in alto e mostra il traffico.
 */
object MapController {
    var navigator: Navigator? = null
        private set
    private var initializing = false
    private var view: NavigationView? = null
    private val main = Handler(Looper.getMainLooper())
    private val recenter = Runnable { follow() }

    /** Prepara il navigatore di Google: la prima volta chiede di accettare i termini di Google. */
    fun init(activity: Activity) {
        if (navigator != null || initializing) return
        if (!BuildConfig.HAS_MAPS_KEY) {
            Session.mapProblem.value = "Manca la chiave di Google Maps."
            return
        }
        initializing = true
        val start = {
            NavigationApi.getNavigator(activity, object : NavigationApi.NavigatorListener {
                override fun onNavigatorReady(n: Navigator) {
                    navigator = n
                    initializing = false
                    Session.mapProblem.value = null
                    follow()
                }

                override fun onError(errorCode: Int) {
                    initializing = false
                    Session.mapProblem.value = when (errorCode) {
                        NavigationApi.ErrorCode.NOT_AUTHORIZED -> "La chiave di Google Maps non è autorizzata per questa app."
                        NavigationApi.ErrorCode.TERMS_NOT_ACCEPTED -> "Per usare la mappa servono i termini di Google."
                        NavigationApi.ErrorCode.NETWORK_ERROR -> "Nessuna connessione: la mappa riprova da sola."
                        NavigationApi.ErrorCode.LOCATION_PERMISSION_MISSING -> "Serve il permesso di posizione."
                        else -> "Mappa non disponibile (codice $errorCode)."
                    }
                }
            })
        }
        if (NavigationApi.areTermsAccepted(activity.application)) {
            start()
        } else {
            NavigationApi.showTermsAndConditionsDialog(activity, "Tachimetro") { accepted ->
                if (accepted) {
                    start()
                } else {
                    initializing = false
                    Session.mapProblem.value = "Per usare la mappa servono i termini di Google."
                }
            }
        }
    }

    /** Libera il navigatore: la posizione smette di essere letta. */
    fun release() {
        main.removeCallbacks(recenter)
        val n = navigator
        try {
            if (n != null) n.javaClass.getMethod("cleanup").invoke(n)
        } catch (e: Exception) {
            try { NavigationApi::class.java.getMethod("cleanup").invoke(null) } catch (e2: Exception) { }
        }
        navigator = null
        initializing = false
    }

    /**
     * Segue l'auto con il nord in alto e il traffico acceso.
     * Funziona solo con il navigatore pronto: prima Google lo rifiuta, quindi qui non si fa nulla
     * e ci pensa onNavigatorReady a richiamarla.
     */
    private fun follow() {
        val v = view ?: return
        if (navigator == null) return
        try {
            v.getMapAsync { map ->
                // la risposta arriva dopo: il navigatore potrebbe essere stato liberato nel frattempo
                if (navigator == null) return@getMapAsync
                try {
                    map.isTrafficEnabled = true
                    map.followMyLocation(GoogleMap.CameraPerspective.TOP_DOWN_NORTH_UP)
                    map.setOnCameraMoveStartedListener { reason ->
                        // spostata con il dito: dopo 10 secondi torna centrata sull'auto
                        if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                            main.removeCallbacks(recenter)
                            main.postDelayed(recenter, 10_000)
                        }
                    }
                } catch (e: Exception) {
                    Session.mapProblem.value = "La mappa non riesce a seguire l'auto: riprova tra poco."
                }
            }
        } catch (e: Exception) {
        }
    }

    @Composable
    fun Map(night: Boolean, modifier: Modifier = Modifier) {
        val context = LocalContext.current
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val v = remember { NavigationView(context) }

        DisposableEffect(lifecycle) {
            view = v
            v.onCreate(Bundle())
            val obs = LifecycleEventObserver { _, e ->
                when (e) {
                    Lifecycle.Event.ON_START -> {
                        v.onStart()
                        // al ritorno sul cruscotto la mappa, spenta in secondo piano, riparte
                        (context as? Activity)?.let { init(it) }
                    }
                    Lifecycle.Event.ON_RESUME -> v.onResume()
                    Lifecycle.Event.ON_PAUSE -> v.onPause()
                    Lifecycle.Event.ON_STOP -> v.onStop()
                    else -> {}
                }
            }
            // aggiungendo l'osservatore Android ripete da solo gli eventi già passati (avvio e ripresa):
            // chiamarli anche a mano li farebbe partire due volte
            lifecycle.addObserver(obs)
            onDispose {
                lifecycle.removeObserver(obs)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) v.onPause()
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) v.onStop()
                v.onDestroy()
                main.removeCallbacks(recenter)
                if (view === v) view = null
            }
        }

        LaunchedEffect(Unit) {
            v.setSpeedometerEnabled(false)
            v.setSpeedLimitIconEnabled(false)
            (context as? Activity)?.let { init(it) }
            follow()
        }

        LaunchedEffect(night) {
            v.setForceNightMode(if (night) ForceNightMode.FORCE_NIGHT else ForceNightMode.FORCE_DAY)
        }

        AndroidView(factory = { v }, modifier = modifier.fillMaxSize())
    }
}
