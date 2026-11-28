package it.giacomo.tachi.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import it.giacomo.tachi.session.Session

/** Un'app installata che si può mettere nella barra. */
data class AppInfo(val packageName: String, val label: String, val icon: Bitmap?)

object Apps {
    private val iconCache = HashMap<String, Bitmap?>()

    /** Tutte le app con un'icona nella schermata Home, in ordine alfabetico. Da chiamare fuori dal thread principale. */
    fun installed(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .distinct()
            .mapNotNull { info(context, it) }
            .sortedBy { it.label.lowercase() }
    }

    /** Nome e icona di un'app, o null se non è più installata. */
    fun info(context: Context, pkg: String): AppInfo? {
        val pm = context.packageManager
        return try {
            val ai = pm.getApplicationInfo(pkg, 0)
            val icon = iconCache.getOrPut(pkg) {
                try { pm.getApplicationIcon(ai).toBitmap(96, 96) } catch (e: Exception) { null }
            }
            AppInfo(pkg, pm.getApplicationLabel(ai).toString(), icon)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Apre l'app accanto a Tachimetro, in schermo diviso. Se il telefono non lo consente
     * in quel momento, l'app si apre a tutto schermo.
     */
    fun launch(context: Context, pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        return try {
            context.startActivity(intent, ActivityOptions.makeBasic().toBundle())
            Session.openedApps.value = Session.openedApps.value + pkg
            true
        } catch (e: Exception) {
            false
        }
    }
}
