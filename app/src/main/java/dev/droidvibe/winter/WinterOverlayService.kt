package dev.droidvibe.winter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.LinearGradient
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class WinterOverlayService : Service() {

    companion object {
        const val ACTION_SYNC = "dev.droidvibe.winter.action.SYNC"
        const val ACTION_STOP = "dev.droidvibe.winter.action.STOP"
        private const val CHANNEL_ID = "winter_overlay"
        private const val NOTIFICATION_ID = 410
    }

    private lateinit var windowManager: WindowManager
    private var overlayView: WinterOverlayView? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground()
        if (!Settings.canDrawOverlays(this) || !WinterPrefs.hasAnyEffect(this)) {
            removeOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        if (overlayView == null) {
            val newOverlay = WinterOverlayView(this)
            overlayView = newOverlay
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                // Keep below Android's default obscuring-opacity threshold so underlying apps remain touchable.
                alpha = 0.75f
            }
            try {
                windowManager.addView(newOverlay, params)
            } catch (_: Exception) {
                overlayView = null
                stopSelf()
            }
        } else {
            overlayView?.invalidate()
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("DroidVibe Winter")
            .setContentText("Зимние эффекты активны")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Зимние эффекты", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

private data class SnowParticle(
    var x: Float,
    var y: Float,
    var radius: Float,
    var speed: Float,
    var drift: Float,
    var phase: Float
)

private class WinterOverlayView(context: Context) : View(context) {
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        isDither = true
    }
    private val frostGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
    }
    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val snowBankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val particles = mutableListOf<SnowParticle>()
    private var settings = WinterPrefs.load(context)
    private var lastFrame = SystemClock.elapsedRealtime()
    private var lastSettingsRead = 0L
    private var snowDepth = 0f

    init {
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        setBackgroundColor(Color.TRANSPARENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setForceDarkAllowed(false)
        }
        isClickable = false
        isFocusable = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resetParticles()
    }

    private fun resetParticles() {
        particles.clear()
        if (width <= 0 || height <= 0) return
        val count = (25 + settings.snowDensity * 1.65f).toInt().coerceIn(20, 200)
        val densityScale = resources.displayMetrics.density
        repeat(count) {
            particles += SnowParticle(
                x = Random.nextFloat() * width,
                y = Random.nextFloat() * height,
                radius = (1.0f + Random.nextFloat() * (1.2f + settings.snowSize / 16f)) * densityScale,
                speed = 25f + Random.nextFloat() * 65f,
                drift = Random.nextFloat() * 1.6f + 0.2f,
                phase = Random.nextFloat() * (PI.toFloat() * 2f)
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.elapsedRealtime()
        val dt = ((now - lastFrame).coerceAtMost(60L) / 1000f).coerceAtLeast(0f)
        lastFrame = now

        if (now - lastSettingsRead > 700L) {
            val oldCount = (25 + settings.snowDensity * 1.65f).toInt()
            val oldSize = settings.snowSize
            settings = WinterPrefs.load(context)
            val newCount = (25 + settings.snowDensity * 1.65f).toInt()
            if (oldCount != newCount || oldSize != settings.snowSize) resetParticles()
            lastSettingsRead = now
        }

        if (settings.snowEnabled) drawSnow(canvas, dt)
        if (settings.frostEnabled) drawFrost(canvas)
        if (settings.accumulationEnabled) drawSnowBank(canvas, dt)

        val targetFps = if (settings.batterySaver) min(settings.fps, 30) else settings.fps
        postInvalidateDelayed((1000f / targetFps.coerceIn(15, 60)).toLong().coerceAtLeast(16L))
    }

    private fun drawSnow(canvas: Canvas, dt: Float) {
        val alpha = (settings.snowOpacity * 2.55f).toInt().coerceIn(0, 255)
        snowPaint.shader = null
        snowPaint.colorFilter = null
        snowPaint.color = Color.WHITE
        snowPaint.alpha = alpha

        val wind = (settings.wind - 50f) / 50f * 95f
        val speedFactor = 0.45f + settings.snowSpeed / 65f

        particles.forEach { flake ->
            flake.y += flake.speed * speedFactor * dt
            flake.x += (wind + sin(flake.phase + flake.y / 70f) * 15f * flake.drift) * dt
            if (flake.y > height + 8f) {
                flake.y = -8f
                flake.x = Random.nextFloat() * width
                if (settings.accumulationEnabled) {
                    snowDepth = min(height * settings.maxSnowDepth / 100f, snowDepth + flake.radius * 0.012f)
                }
            }
            if (flake.x < -12f) flake.x = width + 8f
            if (flake.x > width + 12f) flake.x = -8f
            // Simple, fully round snowflakes without crosses or star-shaped details.
            canvas.drawCircle(flake.x, flake.y, flake.radius, snowPaint)
        }
    }

    private fun drawFrost(canvas: Canvas) {
        val alpha = (settings.frostOpacity * 2.05f).toInt().coerceIn(0, 195)
        val density = resources.displayMetrics.density
        val edge = height * (0.012f + settings.frostThickness / 2800f)

        // A soft icy haze along all four edges makes the effect read as frost on glass.
        val hazeAlpha = (alpha * 0.34f).toInt()
        frostGlowPaint.shader = LinearGradient(
            0f, 0f, 0f, edge,
            Color.argb(hazeAlpha, 199, 232, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), edge, frostGlowPaint)

        frostGlowPaint.shader = LinearGradient(
            0f, height.toFloat() - edge, 0f, height.toFloat(),
            Color.TRANSPARENT,
            Color.argb(hazeAlpha, 199, 232, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, height - edge, width.toFloat(), height.toFloat(), frostGlowPaint)

        frostGlowPaint.shader = LinearGradient(
            0f, 0f, edge, 0f,
            Color.argb((hazeAlpha * 0.8f).toInt(), 199, 232, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, edge, height.toFloat(), frostGlowPaint)

        frostGlowPaint.shader = LinearGradient(
            width.toFloat() - edge, 0f, width.toFloat(), 0f,
            Color.TRANSPARENT,
            Color.argb((hazeAlpha * 0.8f).toInt(), 199, 232, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(width - edge, 0f, width.toFloat(), height.toFloat(), frostGlowPaint)
        frostGlowPaint.shader = null

        frostPaint.shader = null
        frostPaint.colorFilter = null
        frostPaint.color = Color.argb(alpha, 202, 235, 255)
        frostPaint.strokeWidth = (0.65f + settings.frostThickness / 52f) * density
        frostPaint.strokeCap = Paint.Cap.ROUND

        val reach = min(width * 0.29f, height * 0.12f) *
            (0.60f + settings.frostThickness / 250f)

        // Branching ice-fern patterns, rather than the old crossed diagonal bars.
        drawFrostCorner(canvas, 0f, 0f, 1f, 1f, reach)
        drawFrostCorner(canvas, width.toFloat(), 0f, -1f, 1f, reach)
        drawFrostCorner(canvas, 0f, height.toFloat(), 1f, -1f, reach)
        drawFrostCorner(canvas, width.toFloat(), height.toFloat(), -1f, -1f, reach)
    }

    private fun drawFrostCorner(
        canvas: Canvas,
        x: Float,
        y: Float,
        dx: Float,
        dy: Float,
        length: Float
    ) {
        // Two delicate frost ferns grow inward from the adjoining screen edges.
        drawFrostFern(
            canvas,
            x,
            y + dy * length * 0.06f,
            dx,
            0f,
            0f,
            dy,
            length * 0.94f
        )
        drawFrostFern(
            canvas,
            x + dx * length * 0.06f,
            y,
            0f,
            dy,
            dx,
            0f,
            length * 0.94f
        )

        val crystalSize = length * 0.10f
        canvas.drawLine(
            x + dx * crystalSize * 0.35f,
            y + dy * crystalSize * 0.35f,
            x + dx * crystalSize,
            y + dy * crystalSize,
            frostPaint
        )
    }

    private fun drawFrostFern(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        dirX: Float,
        dirY: Float,
        inwardX: Float,
        inwardY: Float,
        length: Float
    ) {
        val stem = Path().apply {
            moveTo(startX, startY)
            cubicTo(
                startX + dirX * length * 0.30f + inwardX * length * 0.025f,
                startY + dirY * length * 0.30f + inwardY * length * 0.025f,
                startX + dirX * length * 0.68f - inwardX * length * 0.015f,
                startY + dirY * length * 0.68f - inwardY * length * 0.015f,
                startX + dirX * length,
                startY + dirY * length
            )
        }
        canvas.drawPath(stem, frostPaint)

        for (i in 1..7) {
            val t = i / 8f
            val baseX = startX + dirX * length * t
            val baseY = startY + dirY * length * t
            val branchLength = length * (0.23f - t * 0.075f)
            val tipX = baseX + dirX * branchLength * 0.42f + inwardX * branchLength
            val tipY = baseY + dirY * branchLength * 0.42f + inwardY * branchLength

            canvas.drawLine(baseX, baseY, tipX, tipY, frostPaint)

            // Small split tips give each branch the recognizable shape of an ice fern.
            val fork = branchLength * 0.27f
            canvas.drawLine(
                tipX,
                tipY,
                tipX + dirX * fork,
                tipY + inwardY * fork,
                frostPaint
            )
            canvas.drawLine(
                tipX,
                tipY,
                tipX - dirX * fork * 0.72f,
                tipY + inwardY * fork * 0.82f,
                frostPaint
            )
        }
    }

    private fun drawSnowBank(canvas: Canvas, dt: Float) {
        val cap = height * settings.maxSnowDepth / 100f
        if (snowDepth < cap) {
            snowDepth = min(cap, snowDepth + height * (settings.accumulationSpeed / 100f) * 0.00022f * dt)
        }
        if (settings.autoClear && snowDepth > height * 0.08f) {
            snowDepth = max(0f, snowDepth - height * 0.00035f * dt)
        }
        if (snowDepth <= 1f) return

        val base = height.toFloat()
        val path = Path().apply {
            moveTo(0f, base)
            lineTo(0f, base - snowDepth * 0.72f)
            cubicTo(width * 0.18f, base - snowDepth * 1.15f, width * 0.28f, base - snowDepth * 0.55f, width * 0.48f, base - snowDepth * 0.82f)
            cubicTo(width * 0.68f, base - snowDepth * 1.18f, width * 0.82f, base - snowDepth * 0.56f, width.toFloat(), base - snowDepth * 0.9f)
            lineTo(width.toFloat(), base)
            close()
        }
        snowBankPaint.shader = LinearGradient(
            0f, base - snowDepth, 0f, base,
            Color.argb(230, 239, 249, 255),
            Color.argb(150, 151, 198, 229),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, snowBankPaint)
        snowBankPaint.shader = null
    }
}
