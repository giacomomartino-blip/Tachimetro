package it.giacomo.tachi.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import it.giacomo.tachi.session.Session
import it.giacomo.tachi.ui.MainActivity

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

    /** Nomi delle app con un'icona nella Home, senza icone: per capire i comandi a voce. */
    fun labels(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return try {
            pm.queryIntentActivities(intent, 0)
                .filter { it.activityInfo.packageName != context.packageName }
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun label(context: Context, pkg: String): String? = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        null
    }

    /** Apre l'app a tutto schermo. Si torna al cruscotto con il pulsante fisso o con «Ehi Tachi, cruscotto». */
    fun launch(context: Context, pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            Session.openedApps.value = Session.openedApps.value + pkg
            Session.frontApp.value = pkg
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Riporta davanti Tachimetro, sul cruscotto o sulla pagina [page] ("status", "settings"). */
    fun showDashboard(context: Context, page: String = "home") {
        Session.navRequest.value = page
        try {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        } catch (e: Exception) {
        }
    }

    /** «Chiudi»: l'app non si può chiudere davvero, ma il cruscotto torna davanti e il punto ambra sparisce. */
    fun closed(context: Context, pkg: String?) {
        if (pkg != null) Session.openedApps.value = Session.openedApps.value - pkg
        if (Session.frontApp.value == pkg || pkg == null) Session.frontApp.value = null
        showDashboard(context)
    }
}
