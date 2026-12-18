package it.giacomo.tachi.voice

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import it.giacomo.tachi.session.Session

/**
 * Serve solo come «chiave» per mettere in pausa la musica di un'app precisa.
 * Android la collega da solo quando dai l'accesso alle notifiche: la stacco subito,
 * così non resta nulla in esecuzione e Tachimetro non legge le tue notifiche.
 */
class MediaListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        try { requestUnbind() } catch (e: Exception) { }
    }
}

object MediaControl {
    fun hasAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    private fun sessions(context: Context): List<MediaController> = try {
        context.getSystemService(MediaSessionManager::class.java)
            ?.getActiveSessions(ComponentName(context, MediaListener::class.java))
            .orEmpty()
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * Mette in pausa la musica di [pkg] (o, se null, quella in primo piano).
     * Senza accesso alle notifiche usa il tasto pausa, che agisce sull'app che sta suonando.
     */
    fun pause(context: Context, pkg: String?) {
        if (hasAccess(context)) {
            val all = sessions(context)
            val targets = if (pkg != null) all.filter { it.packageName == pkg } else all.take(1)
            targets.forEach { c -> try { c.transportControls.pause() } catch (e: Exception) { } }
            return
        }
        if (pkg == null || pkg in Session.openedApps.value) mediaKeyPause(context)
    }

    /** Dopo che Tachi ha finito di parlare, la musica potrebbe essere ripartita: la fermo di nuovo. */
    fun pauseIfPlaying(context: Context, pkg: String?) {
        if (hasAccess(context)) {
            val all = sessions(context)
            val targets = if (pkg != null) all.filter { it.packageName == pkg } else all.take(1)
            targets.filter { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                .forEach { c -> try { c.transportControls.pause() } catch (e: Exception) { } }
            return
        }
        val am = context.getSystemService(AudioManager::class.java) ?: return
        if (am.isMusicActive && (pkg == null || pkg in Session.openedApps.value)) mediaKeyPause(context)
    }

    private fun mediaKeyPause(context: Context) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        try {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
        } catch (e: Exception) { }
    }
}
