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
    private val snowCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(232, 246, 255)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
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

        snowCrossPaint.shader = null
        snowCrossPaint.colorFilter = null
        snowCrossPaint.color = Color.rgb(232, 246, 255)
        snowCrossPaint.alpha = alpha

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
            canvas.drawCircle(flake.x, flake.y, flake.radius, snowPaint)
            if (flake.radius > 2.5f) {
                snowCrossPaint.strokeWidth = 0.8f
                canvas.drawLine(
                    flake.x - flake.radius * 1.5f, flake.y,
                    flake.x + flake.radius * 1.5f, flake.y,
                    snowCrossPaint
                )
                canvas.drawLine(
                    flake.x, flake.y - flake.radius * 1.5f,
                    flake.x, flake.y + flake.radius * 1.5f,
                    snowCrossPaint
                )
            }
        }
    }

    private fun drawFrost(canvas: Canvas) {
        val alpha = (settings.frostOpacity * 1.9f).toInt().coerceIn(0, 190)
        val thickness = (1.2f + settings.frostThickness / 14f) * resources.displayMetrics.density
        frostPaint.color = Color.argb(alpha, 174, 224, 255)
        frostPaint.strokeWidth = thickness
        val edge = height * (0.025f + settings.frostThickness / 900f)

        frostPaint.shader = LinearGradient(
            0f, 0f, 0f, edge * 2.5f,
            Color.argb(alpha, 205, 239, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), edge * 2.5f, frostPaint)
        frostPaint.shader = null

        drawFrostCorner(canvas, 0f, 0f, 1f, 1f, edge)
        drawFrostCorner(canvas, width.toFloat(), 0f, -1f, 1f, edge)
        drawFrostCorner(canvas, 0f, height.toFloat(), 1f, -1f, edge)
        drawFrostCorner(canvas, width.toFloat(), height.toFloat(), -1f, -1f, edge)
    }

    private fun drawFrostCorner(canvas: Canvas, x: Float, y: Float, dx: Float, dy: Float, length: Float) {
        val branch = Path().apply {
            moveTo(x, y)
            lineTo(x + dx * length * 0.72f, y + dy * length * 0.55f)
            lineTo(x + dx * length * 1.35f, y + dy * length * 0.92f)
        }
        canvas.drawPath(branch, frostPaint)
        for (i in 1..5) {
            val t = i / 6f
            val px = x + dx * length * 0.72f * t
            val py = y + dy * length * 0.55f * t
            val arm = length * (0.16f - t * 0.08f)
            canvas.drawLine(px, py, px + dx * arm, py - dy * arm, frostPaint)
            canvas.drawLine(px, py, px - dx * arm, py + dy * arm, frostPaint)
        }
        val crystal = length * 0.18f
        canvas.drawLine(x + dx * length * 0.18f, y, x + dx * length * 0.18f, y + dy * crystal, frostPaint)
        canvas.drawLine(x, y + dy * length * 0.18f, x + dx * crystal, y + dy * length * 0.18f, frostPaint)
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
