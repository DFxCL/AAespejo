package com.example.aamirror

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.view.Surface
import android.widget.Toast

class SurfaceInfo(val surface: Surface, val width: Int, val height: Int, val dpi: Int)

/**
 * Servicio en primer plano que mantiene la captura (MediaProjection) y la dibuja en la
 * superficie que entrega Android Auto. Sigue funcionando aunque la app del teléfono no esté visible.
 */
class CaptureService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "data"
        const val ACTION_STOP = "com.example.aamirror.STOP"
        private const val CHANNEL_ID = "capture"
        private const val NOTIFICATION_ID = 1

        @Volatile var instance: CaptureService? = null
        @Volatile var surfaceWidth = 0
        @Volatile var surfaceHeight = 0
        @Volatile private var pending: SurfaceInfo? = null

        val isRunning: Boolean get() = instance != null

        /** Lo llama la pantalla del auto cuando Android Auto entrega la superficie. */
        fun attachSurface(info: SurfaceInfo) {
            pending = info
            surfaceWidth = info.width
            surfaceHeight = info.height
            instance?.applySurface()
        }

        fun detachSurface() {
            pending = null
            instance?.releaseSurface()
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, CaptureService::class.java).setAction(ACTION_STOP))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var panelOff = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        // En Android 14+ hay que llamar a startForeground (tipo mediaProjection) ANTES de getMediaProjection.
        startAsForeground()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(resultCode, data)
        if (p == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Android 14+ exige registrar un callback antes de crear el VirtualDisplay
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                handler.post { stopSelf() }
            }
        }, handler)
        projection = p
        instance = this

        keepScreenOn()
        applyScreenOffMode()

        applySurface()
        return START_NOT_STICKY
    }

    /** Apaga el panel de verdad con Shizuku; si no se puede, baja el brillo al mínimo. */
    private fun applyScreenOffMode() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        if (prefs.getBoolean("panel_off", false) && ShizukuController.hasPermission()) {
            ShizukuController.whenReady(this) { s ->
                val result = try { s.setPanelPower(false) } catch (t: Throwable) { "error: ${t.message}" }
                if (result == "ok") {
                    panelOff = true
                } else {
                    Toast.makeText(this, "No se pudo apagar el panel ($result). Uso brillo mínimo.", Toast.LENGTH_LONG).show()
                    if (prefs.getBoolean("dim", true)) ScreenDimmer.enable(this)
                }
            }
        } else if (prefs.getBoolean("dim", true)) {
            ScreenDimmer.enable(this)
        }
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Espejo de pantalla", NotificationManager.IMPORTANCE_LOW)
        )
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("AA Mirror activo")
            .setContentText("Duplicando la pantalla en Android Auto")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Detener", stopIntent).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @Suppress("DEPRECATION")
    private fun keepScreenOn() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "aamirror:screen"
        ).also { it.acquire() }
    }

    private fun applySurface() {
        val info = pending ?: return
        val p = projection ?: return
        val vd = virtualDisplay
        if (vd == null) {
            // Solo se puede crear UN VirtualDisplay por MediaProjection (Android 14+); luego se reutiliza.
            virtualDisplay = p.createVirtualDisplay(
                "AAMirror", info.width, info.height, info.dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                info.surface, null, handler
            )
        } else {
            vd.resize(info.width, info.height, info.dpi)
            vd.surface = info.surface
        }
    }

    private fun releaseSurface() {
        virtualDisplay?.surface = null
    }

    override fun onDestroy() {
        instance = null
        virtualDisplay?.release()
        virtualDisplay = null
        projection?.stop()
        projection = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        if (panelOff) {
            runCatching { ShizukuController.service?.setPanelPower(true) }
            panelOff = false
        }
        ShizukuController.unbind(this)
        ScreenDimmer.restore(this)
        super.onDestroy()
    }
}
