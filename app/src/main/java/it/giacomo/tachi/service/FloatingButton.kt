package it.giacomo.tachi.service

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import it.giacomo.tachi.R

/**
 * Il pulsante fisso con il logo, in basso a sinistra sopra le altre app.
 * Tocco: torna al cruscotto. Pressione lunga: parla con Tachi.
 * Compare solo quando davanti c'è un'altra app, e solo con l'auto collegata o in prova.
 */
class FloatingButton(
    private val context: Context,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit,
) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: ImageView? = null
    private val ring = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(0xFF111418.toInt())
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()

    val isShown: Boolean get() = view != null

    fun show() {
        if (view != null || !Settings.canDrawOverlays(context)) return
        setListening(false)
        val v = ImageView(context).apply {
            setImageResource(R.drawable.logo_mark)
            background = ring
            setPadding(dp(9), dp(9), dp(9), dp(9))
            elevation = dp(6).toFloat()
            contentDescription = "Torna al cruscotto. Tieni premuto per parlare con Tachi"
            isClickable = true
            isLongClickable = true
            setOnClickListener { onTap() }
            setOnLongClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                onLongPress()
                true
            }
        }
        val size = dp(60)
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = dp(16)
            y = dp(16)
        }
        try {
            wm.addView(v, lp)
            view = v
        } catch (e: Exception) {
            view = null
        }
    }

    fun hide() {
        val v = view ?: return
        view = null
        try { wm.removeView(v) } catch (e: Exception) { }
    }

    /** Bordo ambra pieno mentre Tachi ascolta o parla. */
    fun setListening(on: Boolean) {
        ring.setStroke(dp(if (on) 4 else 2), if (on) 0xFFFFC35C.toInt() else 0xFFF5A524.toInt())
        ring.setColor(if (on) 0xFF2A2414.toInt() else 0xFF111418.toInt())
        view?.invalidate()
    }
}
