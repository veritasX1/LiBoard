// SPDX-License-Identifier: GPL-3.0-only
// LiBoard (f02dfbd2): the keyboard as Liquid Glass after Olaf's eye test of 23.10.2026.
// A keyboard never sees the app below it, so the glass is the system's window blur (SurfaceFlinger
// blurs behind the IME window) with a tint on top – no refraction, no saturation, no clear band.
// The blur covers the whole IME window, so in glass mode the window is only as high as the keyboard
// and key previews / popup keys are drawn in a separate, untouchable window above it.
package helium314.keyboard.latin.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.PopupWindow
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.settings.Settings
import java.lang.ref.WeakReference
import java.util.function.Consumer

object LiGlass {
    private const val TAG = "LiGlass"

    // Olaf's values (SOLLWERTE.md on f02dfbd2), in dp
    const val SIGMA_DP = 28f
    const val TINT = 0.65f
    const val CORNER_DP = 26f
    const val EDGE_DP = 1f

    /** Debug build only, see [DebugReceiver]: Gaussian σ of the window blur, tint alpha, blur forced off. */
    private var sigmaDp = SIGMA_DP
    @JvmStatic var tint = TINT
        private set
    private var blurForcedOff = false
    /** Debug: tint colour instead of the colour scheme's (680671e7: white over white apps hides the keys) */
    @JvmStatic var tintColorOverride: Int? = null
        private set
    /** Debug (Michelle 23.10., eye test „mehr Frost“): corner, light edge, key opacity and a curvature gradient */
    @JvmStatic var cornerDp = CORNER_DP
        private set
    @JvmStatic var edgeDp = EDGE_DP
        private set
    @JvmStatic var edgeAlphaOverride: Float? = null
        private set
    private var keyAlpha: Float? = null
    /** 0 = flat tint; up to 1: the tint is lighter in the middle and stronger at the rim (a hint of a dome – the IME
     *  does not see the app behind it, so no real refraction) */
    @JvmStatic var curvature = 0f
        private set

    /** Key colour of the glass schemes with the debug opacity, if set (needs a settings reload, see [DebugReceiver]). */
    @JvmStatic fun keyColor(color: Int): Int =
        keyAlpha?.let { Color.argb((it * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color)) } ?: color

    /** The system blurs behind windows right now (off with battery saver, "disable_window_blurs" or no GPU support). */
    private var blurAvailable = false
    /** The IME window currently has keyboard height and a blur behind it (not floating, not fullscreen). */
    private var glassWindow = false

    private var ime = WeakReference<InputMethodService>(null)
    /** trays of the keyboard and of previews in the settings; all are redrawn when the blur changes */
    private val trays = ArrayList<WeakReference<GlassTrayDrawable>>()
    private var blurListener: Consumer<Boolean>? = null
    private var debugReceiver: BroadcastReceiver? = null

    /** The tray is translucent: the window is blurred behind it. Otherwise it is drawn opaque. */
    @JvmStatic val isBlurring get() = glassWindow && blurAvailable && !blurForcedOff

    /** The IME window is only keyboard high: anything above it is drawn in the overlay and cannot be touched. */
    @JvmStatic val isGlassWindow get() = glassWindow

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
    @JvmStatic fun isSupported() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /** Glass tray for the LiBoard colour schemes; [fallback] is the opaque colour without blur. */
    @JvmStatic fun newTray(context: Context, tintColor: Int, fallback: Int, edgeAlpha: Float, opaque: Boolean = false): GlassTrayDrawable =
        GlassTrayDrawable(tintColor, fallback, edgeAlpha, context.resources.displayMetrics.density, opaque).also {
            trays.removeAll { ref -> ref.get() == null }
            trays.add(WeakReference(it))
        }

    @JvmStatic fun onCreate(ims: InputMethodService) {
        ime = WeakReference(ims)
        if (!isSupported()) return
        registerBlurListener(ims)
        if (BuildConfig.DEBUG) {
            val receiver = DebugReceiver()
            ContextCompat.registerReceiver(ims, receiver, IntentFilter(DebugReceiver.ACTION), ContextCompat.RECEIVER_EXPORTED)
            debugReceiver = receiver
        }
    }

    @JvmStatic fun onDestroy(ims: InputMethodService) {
        if (isSupported()) blurListener?.let { ims.getSystemService(WindowManager::class.java)?.removeCrossWindowBlurEnabledListener(it) }
        blurListener = null
        debugReceiver?.let { ims.unregisterReceiver(it) }
        debugReceiver = null
        overlay?.dismiss()
        overlay = null
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerBlurListener(ims: InputMethodService) {
        val wm = ims.getSystemService(WindowManager::class.java) ?: return
        val listener = Consumer<Boolean> { enabled ->
            blurAvailable = enabled
            Log.i(TAG, "Fensterunschärfe des Systems: ${if (enabled) "an" else "aus (deckender Rückfall)"}")
            applyBlur()
        }
        try {
            wm.addCrossWindowBlurEnabledListener(ims.mainExecutor, listener) // also called right away with the current state
            blurListener = listener
        } catch (e: RuntimeException) { // e.g. main looper already shut down (unit tests): stay opaque
            Log.w(TAG, "Fensterunschärfe nicht abfragbar, deckend", e)
        }
    }

    /** Whether the IME window should be glass: LiBoard colours, Android 12+, keyboard docked at the bottom. */
    @JvmStatic fun wantsGlassWindow(ims: InputMethodService, floating: Boolean): Boolean {
        val values = Settings.getValues() ?: return false
        return isSupported() && values.mColors.isGlass && !floating && !ims.isFullscreenMode
    }

    /** Called from [updateSoftInputWindowLayoutParameters]: the window is glass from now on, or not. */
    @JvmStatic fun setGlassWindow(ims: InputMethodService, glass: Boolean) {
        ime = WeakReference(ims)
        if (glass && !glassWindow) {
            val window = ims.window.window ?: return
            window.setFormat(PixelFormat.TRANSLUCENT)
            // DecorView takes the corner radius of the blur from the outline of the window background
            window.setBackgroundDrawable(GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = cornerDp * ims.resources.displayMetrics.density
            })
        }
        glassWindow = glass
        applyBlur()
    }

    private fun applyBlur() {
        trays.forEach { it.get()?.invalidateSelf() }
        val ims = ime.get() ?: return
        if (!isSupported()) return
        val window = ims.window.window ?: return
        if (glassWindow) (window.decorView.background as? GradientDrawable)?.cornerRadius = cornerDp * ims.resources.displayMetrics.density
        window.setBackgroundBlurRadius(if (isBlurring) blurRadiusPx(ims) else 0)
    }

    /** setBackgroundBlurRadius takes a radius in px; σ = 0.57735 · r + 0.5 as in Skia (RenderEffect). */
    private fun blurRadiusPx(context: Context): Int {
        val sigmaPx = sigmaDp * context.resources.displayMetrics.density
        return ((sigmaPx - 0.5f) / 0.57735f).coerceAtLeast(0f).toInt()
    }

    // ---- separate window for key previews, popup keys and gesture trails ----

    private var overlay: PopupWindow? = null
    private var overlayRoot: FrameLayout? = null
    private var overlayAnchor = WeakReference<View>(null)
    private val location = IntArray(2)

    /** Puts [placer] into the overlay window above the IME window if the keyboard is glass.
     *  Returns false if the caller should add it to the IME window as before. */
    @JvmStatic fun installInOverlay(placer: View, keyboardView: View): Boolean {
        if (!isSupported() || Settings.getValues()?.mColors?.isGlass != true) return false
        val imeRoot = keyboardView.rootView ?: return false
        if (imeRoot.windowToken == null) return false
        (placer.parent as? ViewGroup)?.removeView(placer)
        val root = overlayRoot ?: FrameLayout(keyboardView.context).apply {
            clipChildren = false
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> overlayAnchor.get()?.let { updateOffset(it) } }
        }.also { overlayRoot = it }
        root.addView(placer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        if (overlayAnchor.get() !== imeRoot) {
            overlay?.dismiss()
            overlay = null
        }
        overlayAnchor = WeakReference(imeRoot)
        syncOverlay(keyboardView)
        return true
    }

    @JvmStatic fun removeFromOverlay(placer: View) {
        val root = overlayRoot ?: return
        if (placer.parent !== root) return
        root.removeView(placer)
        if (root.childCount == 0) {
            overlay?.dismiss()
            overlay = null
        }
    }

    /** Overlay covers the screen from the top down to the bottom of the IME window; its content is
     *  scrolled so that coordinates in the IME window (getLocationInWindow) stay valid. */
    @JvmStatic fun syncOverlay(keyboardView: View) {
        val root = overlayRoot ?: return
        if (root.childCount == 0) return
        val imeRoot = keyboardView.rootView ?: return
        if (imeRoot.windowToken == null) return
        imeRoot.getLocationOnScreen(location)
        val width = imeRoot.width
        val height = location[1] + imeRoot.height
        if (width <= 0 || height <= 0) return
        val popup = overlay
        if (popup == null || !popup.isShowing) {
            popup?.dismiss()
            overlay = PopupWindow(root, width, height, false).apply {
                isTouchable = false
                isClippingEnabled = false
                setIsLaidOutInScreen(true)
                isAttachedInDecor = false
                inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
                animationStyle = 0
                setBackgroundDrawable(null)
                showAtLocation(imeRoot, Gravity.TOP or Gravity.START, 0, 0)
            }
        } else if (popup.width != width || popup.height != height) {
            popup.update(0, 0, width, height)
        }
        updateOffset(imeRoot)
    }

    private fun updateOffset(imeRoot: View) {
        val root = overlayRoot ?: return
        if (!root.isAttachedToWindow) return
        imeRoot.getLocationOnScreen(location)
        val imeX = location[0]
        val imeY = location[1]
        root.getLocationOnScreen(location)
        val dx = imeX - location[0]
        val dy = imeY - location[1]
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child.scrollX != -dx || child.scrollY != -dy) child.scrollTo(-dx, -dy)
        }
    }

    /** Debug build only:
     *
     *     adb shell am broadcast -a io.github.veritasx1.liboard.DEBUG_GLASS --ef sigma <dp>
     *     adb shell am broadcast -a io.github.veritasx1.liboard.DEBUG_GLASS --ef tint <0–1>
     *     adb shell am broadcast -a io.github.veritasx1.liboard.DEBUG_GLASS --ez blur false
     *     adb shell am broadcast -a io.github.veritasx1.liboard.DEBUG_GLASS --es tintfarbe "#D1D3D9"
     *     adb shell am broadcast -a io.github.veritasx1.liboard.DEBUG_GLASS --ef ecke <dp> --ef kante <dp> --ef kantealpha <0–1>
     *     adb shell am broadcast -a io.github.veritasx1.liboard.DEBUG_GLASS --ef tasten <0–1> --ef woelbung <0–1>
     *
     * σ of the window blur (0 = Olaf's 28), alpha of the tint over the blur (negative = 0.65), and
     * the opaque fallback without changing the system setting, and the tint colour of the mode
     * shown right now ("werk" = the colour scheme's); top corners, width and opacity of the light edge (negative =
     * as built), opacity of the keys (negative = as built; reloads the settings), and the curvature gradient
     * (0 = flat). Lasts until the keyboard restarts;
     * the values in effect are logged with tag LiGlass. */
    private class DebugReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.hasExtra(EXTRA_SIGMA)) intent.getFloatExtra(EXTRA_SIGMA, 0f).let { sigmaDp = if (it > 0f) it else SIGMA_DP }
            if (intent.hasExtra(EXTRA_TINT)) intent.getFloatExtra(EXTRA_TINT, -1f).let { tint = if (it in 0f..1f) it else TINT }
            if (intent.hasExtra(EXTRA_BLUR)) blurForcedOff = !intent.getBooleanExtra(EXTRA_BLUR, true)
            if (intent.hasExtra(EXTRA_TINT_COLOR)) tintColorOverride = try {
                Color.parseColor(intent.getStringExtra(EXTRA_TINT_COLOR))
            } catch (e: RuntimeException) { null } // anything else, e.g. "werk": colour of the scheme
            if (intent.hasExtra(EXTRA_CORNER)) intent.getFloatExtra(EXTRA_CORNER, -1f).let { cornerDp = if (it >= 0f) it else CORNER_DP }
            if (intent.hasExtra(EXTRA_EDGE)) intent.getFloatExtra(EXTRA_EDGE, -1f).let { edgeDp = if (it >= 0f) it else EDGE_DP }
            if (intent.hasExtra(EXTRA_EDGE_ALPHA)) intent.getFloatExtra(EXTRA_EDGE_ALPHA, -1f).let { edgeAlphaOverride = it.takeIf { a -> a in 0f..1f } }
            if (intent.hasExtra(EXTRA_CURVATURE)) curvature = intent.getFloatExtra(EXTRA_CURVATURE, 0f).coerceIn(0f, 1f)
            if (intent.hasExtra(EXTRA_KEYS)) {
                keyAlpha = intent.getFloatExtra(EXTRA_KEYS, -1f).takeIf { it in 0f..1f }
                // the key colours are made when the settings load
                Settings.getInstance().onSharedPreferenceChanged(context.prefs(), null)
                helium314.keyboard.keyboard.KeyboardSwitcher.getInstance().setThemeNeedsReload()
            }
            applyBlur()
            Log.i(TAG, "σ $sigmaDp dp → Radius ${blurRadiusPx(context)} px, Tönung ${(tint * 100).toInt()} %, " +
                    "Tönungsfarbe ${tintColorOverride?.let { String.format("#%06X", it and 0xFFFFFF) } ?: "Werk"}, " +
                    "Ecke $cornerDp dp, Kante $edgeDp dp / ${edgeAlphaOverride ?: "Werk"}, Tasten ${keyAlpha ?: "Werk"}, Wölbung $curvature, " +
                    "Systemunschärfe ${if (blurAvailable) "an" else "aus"}, erzwungen aus $blurForcedOff, Glasfenster $glassWindow → " +
                    if (isBlurring) "Glas" else "deckend")
        }

        companion object {
            const val ACTION = "io.github.veritasx1.liboard.DEBUG_GLASS"
            const val EXTRA_SIGMA = "sigma"
            const val EXTRA_TINT = "tint"
            const val EXTRA_BLUR = "blur"
            const val EXTRA_TINT_COLOR = "tintfarbe"
            const val EXTRA_CORNER = "ecke"
            const val EXTRA_EDGE = "kante"
            const val EXTRA_EDGE_ALPHA = "kantealpha"
            const val EXTRA_KEYS = "tasten"
            const val EXTRA_CURVATURE = "woelbung"
        }
    }
}

/** Keyboard tray: top corners [LiGlass.cornerDp], tint [tintColor] at [LiGlass.tint] over the window blur,
 *  [fallback] opaque without blur, light edge of [LiGlass.EDGE_DP] along the top edge and top corners. */
class GlassTrayDrawable(
    private val tintColor: Int,
    private val fallback: Int,
    private val edgeAlpha: Float,
    private val density: Float,
    /** Colour combinations (830eb614): always [fallback] – over an unknown app behind the glass no contrast would hold. */
    private val opaque: Boolean = false,
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
    }
    private val fillPath = Path()
    private val edgePath = Path()
    private val arc = RectF()
    /** corner and edge width the paths were made for – the debug switches can change them at any time */
    private var madeFor = Triple(-1f, -1f, android.graphics.Rect())

    private fun makePaths() {
        val corner = LiGlass.cornerDp * density
        val edgeWidth = LiGlass.edgeDp * density
        if (madeFor.first == corner && madeFor.second == edgeWidth && madeFor.third == bounds) return
        madeFor = Triple(corner, edgeWidth, android.graphics.Rect(bounds))
        val l = bounds.left.toFloat()
        val t = bounds.top.toFloat()
        val r = bounds.right.toFloat()
        val b = bounds.bottom.toFloat()
        val c = minOf(corner, (r - l) / 2, b - t)
        fillPath.reset()
        fillPath.addRoundRect(RectF(l, t, r, b), floatArrayOf(c, c, c, c, 0f, 0f, 0f, 0f), Path.Direction.CW)
        // the edge runs half a stroke inside, so it is not cut off at the window border
        val h = edgeWidth / 2
        val ce = (c - h).coerceAtLeast(0f)
        edgePath.reset()
        edgePath.moveTo(l + h, t + h + ce)
        arc.set(l + h, t + h, l + h + 2 * ce, t + h + 2 * ce)
        edgePath.arcTo(arc, 180f, 90f)
        edgePath.lineTo(r - h - ce, t + h)
        arc.set(r - h - 2 * ce, t + h, r - h, t + h + 2 * ce)
        edgePath.arcTo(arc, 270f, 90f)
        edge.strokeWidth = edgeWidth
    }

    override fun draw(canvas: Canvas) {
        makePaths()
        val tc = LiGlass.tintColorOverride ?: tintColor
        fill.shader = null
        if (LiGlass.isBlurring && !opaque) {
            val a = LiGlass.tint
            val w = LiGlass.curvature
            if (w > 0f && !bounds.isEmpty) {
                // lighter in the middle, stronger at the rim: an ellipse over the whole tray
                fun col(alpha: Float) = Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(tc), Color.green(tc), Color.blue(tc))
                val cx = bounds.exactCenterX()
                val cy = bounds.exactCenterY()
                val rx = bounds.width() / 2f
                fill.shader = android.graphics.RadialGradient(cx, cy, rx, col(a * (1f - w / 2)), col(a * (1f + w / 2)),
                    android.graphics.Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(android.graphics.Matrix().apply { setScale(1f, bounds.height() / bounds.width().toFloat(), cx, cy) })
                }
            } else fill.color = Color.argb((a * 255).toInt(), Color.red(tc), Color.green(tc), Color.blue(tc))
        } else fill.color = fallback
        canvas.drawPath(fillPath, fill)
        edge.alpha = ((LiGlass.edgeAlphaOverride ?: edgeAlpha) * 255).toInt()
        if (LiGlass.edgeDp > 0f) canvas.drawPath(edgePath, edge)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
