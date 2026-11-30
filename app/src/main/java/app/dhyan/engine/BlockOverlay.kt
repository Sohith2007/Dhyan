package app.dhyan.engine

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.dhyan.core.AppsRepo
import app.dhyan.core.Palette
import app.dhyan.core.ThemeChoice
import app.dhyan.core.paletteFor
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

data class BlockSpec(
    val appId: String,
    val appLabel: String,
    val reason: BlockReason,
    val title: String,
    val body: String,
    val canEndSession: Boolean,
    val strict: Boolean = false,
    val canSnooze: Boolean = false,
    val canIgnoreToday: Boolean = false,
    val leaveLabel: String = "Leave this app",
)

sealed interface OverlayAction {
    data object Leave : OverlayAction
    data class Snooze(val ms: Long) : OverlayAction
    data object IgnoreToday : OverlayAction
    data object EndSession : OverlayAction
}

/**
 * A single block surface drawn as a system overlay window. One renderer, one
 * look, regardless of which rule decided to block.
 *
 * The accessibility service passes TYPE_ACCESSIBILITY_OVERLAY so website and
 * channel blocks work even when the user has not granted draw-over-apps.
 */
class BlockOverlay(
    private val context: Context,
    private val apps: AppsRepo,
    private val windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    private val palette: Palette = paletteFor(ThemeChoice.MIDNIGHT),
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var root: View? = null

    private var paletteValue: Palette = palette

    var showingFor: String? = null
        private set
    var reason: BlockReason? = null
        private set

    fun updatePalette(value: Palette) {
        paletteValue = value
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    /**
     * [key] identifies what the overlay is showing: the blocked package for app
     * limits, or a content key such as `web:example.com`. The guard and the
     * accessibility service use it to avoid rebuilding the same surface on every
     * scan and to hide only their own overlay.
     */
    fun show(
        spec: BlockSpec,
        key: String = spec.appId,
        onAction: (OverlayAction) -> Unit,
    ): Boolean {
        if (windowType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY &&
            !android.provider.Settings.canDrawOverlays(context)
        ) return false

        // WindowManager only accepts view changes from the thread that owns the
        // window. The guard polls on a background dispatcher, so hop to main and
        // wait for the result; the caller needs it to decide on the fallback.
        if (Looper.myLooper() == Looper.getMainLooper()) return showOnMain(spec, key, onAction)

        var shown = false
        val latch = CountDownLatch(1)
        main.post {
            shown = showOnMain(spec, key, onAction)
            latch.countDown()
        }
        return try {
            if (latch.await(2, TimeUnit.SECONDS)) shown else false
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    private fun showOnMain(spec: BlockSpec, key: String, onAction: (OverlayAction) -> Unit): Boolean {
        hideOnMain()

        val view = build(spec, onAction)
        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        return try {
            wm.addView(view, params)
            root = view
            showingFor = key
            reason = spec.reason
            true
        } catch (e: Exception) {
            root = null
            showingFor = null
            reason = null
            false
        }
    }

    fun hide() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideOnMain()
        } else {
            main.post { hideOnMain() }
        }
    }

    private fun hideOnMain() {
        val view = root ?: return
        try {
            wm.removeView(view)
        } catch (e: Exception) {
            // Already detached.
        }
        root = null
        showingFor = null
        reason = null
    }

    private fun build(spec: BlockSpec, onAction: (OverlayAction) -> Unit): View {
        val scrim = FrameLayout(context).apply {
            setBackgroundColor(paletteValue.bg)
            isClickable = true
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(32), dp(28), dp(28))
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(paletteValue.surface1)
                setStroke(dp(1), paletteValue.outline)
            }
        }

        val icon = ImageView(context).apply {
            val drawable = apps.icon(spec.appId)
            if (drawable != null) setImageDrawable(drawable)
            else setImageResource(android.R.drawable.sym_def_app_icon)
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
        }
        card.addView(icon)

        card.addView(
            TextView(context).apply {
                text = spec.title
                setTextColor(Color.WHITE)
                textSize = 22f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding(0, dp(20), 0, dp(8))
            }
        )

        card.addView(
            TextView(context).apply {
                text = spec.body
                setTextColor(paletteValue.muted)
                textSize = 15f
                gravity = Gravity.CENTER
                setLineSpacing(dp(4).toFloat(), 1f)
            }
        )

        if (spec.strict) {
            card.addView(
                TextView(context).apply {
                    text = "Strict mode is on"
                    setTextColor(paletteValue.warn)
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(14), 0, 0)
                }
            )
        }

        card.addView(
            button(spec.leaveLabel, paletteValue.accent, paletteValue.onAccent) {
                onAction(OverlayAction.Leave)
            }.apply { layoutParams = cardParams(top = 24) }
        )

        if (spec.canSnooze) {
            card.addView(
                button("5 more minutes", paletteValue.surface2, Color.WHITE) {
                    onAction(OverlayAction.Snooze(5 * 60_000L))
                }.apply { layoutParams = cardParams(top = 10) }
            )
        }

        if (spec.canIgnoreToday) {
            card.addView(
                button("Ignore for today", paletteValue.surface2, paletteValue.muted) {
                    onAction(OverlayAction.IgnoreToday)
                }.apply { layoutParams = cardParams(top = 10) }
            )
        }

        if (spec.canEndSession) {
            card.addView(
                button("End session", paletteValue.surface2, paletteValue.muted) {
                    onAction(OverlayAction.EndSession)
                }.apply { layoutParams = cardParams(top = 10) }
            )
        }

        val cardWrapper = FrameLayout(context).apply {
            setPadding(dp(24), 0, dp(24), 0)
            addView(
                card,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER,
                )
            )
        }

        scrim.addView(
            cardWrapper,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER,
            )
        )
        return scrim
    }

    private fun cardParams(top: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(top) }

    private fun button(text: String, bg: Int, fg: Int, onClick: () -> Unit): TextView =
        TextView(context).apply {
            this.text = text
            setTextColor(fg)
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(bg)
            }
            isClickable = true
            setOnClickListener { onClick() }
        }
}
