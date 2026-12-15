package com.example.aamirror

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import rikka.shizuku.Shizuku

/** Lado "app" de Shizuku: permiso, conexión al servicio shell y las acciones que se piden desde la UI. */
object ShizukuController {

    private const val REQUEST_CODE = 1001

    @Volatile var service: IUserService? = null
    private var waiting = mutableListOf<(IUserService) -> Unit>()
    private var binding = false

    fun isRunning(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }

    fun hasPermission(): Boolean = try {
        isRunning() && !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun requestPermission() {
        try { Shizuku.requestPermission(REQUEST_CODE) } catch (_: Throwable) {}
    }

    private fun args(ctx: Context) =
        Shizuku.UserServiceArgs(ComponentName(ctx.packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .version(1)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            binding = false
            if (binder == null || !binder.pingBinder()) return
            val s = IUserService.Stub.asInterface(binder)
            service = s
            val callbacks = waiting
            waiting = mutableListOf()
            callbacks.forEach { it(s) }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            binding = false
        }
    }

    /** Ejecuta [block] cuando el servicio shell esté conectado (lo conecta si hace falta). */
    fun whenReady(ctx: Context, block: (IUserService) -> Unit) {
        service?.let { block(it); return }
        waiting.add(block)
        if (binding) return
        binding = true
        try {
            Shizuku.bindUserService(args(ctx.applicationContext), connection)
        } catch (_: Throwable) {
            binding = false
        }
    }

    fun unbind(ctx: Context) {
        try { Shizuku.unbindUserService(args(ctx.applicationContext), connection, true) } catch (_: Throwable) {}
        service = null
        binding = false
    }

    /**
     * Concede sin pasar por los ajustes: modificar ajustes del sistema, notificaciones y el servicio
     * de accesibilidad (sin borrar los que ya tuvieras activos). Devuelve un resumen.
     */
    fun grantPermissions(ctx: Context, done: (String) -> Unit) {
        val pkg = ctx.packageName
        val component = "$pkg/${TouchInjectorService::class.java.name}"
        whenReady(ctx) { s ->
            val log = StringBuilder()
            s.exec("appops set $pkg WRITE_SETTINGS allow")
            log.append("✔ Modificar ajustes\n")
            if (Build.VERSION.SDK_INT >= 33) {
                s.exec("pm grant $pkg android.permission.POST_NOTIFICATIONS")
                log.append("✔ Notificaciones\n")
            }
            val current = s.exec("settings get secure enabled_accessibility_services")
            val list = if (current.isBlank() || current == "null") emptyList() else current.split(":")
            if (component !in list) {
                val updated = (list + component).joinToString(":")
                s.exec("settings put secure enabled_accessibility_services $updated")
            }
            s.exec("settings put secure accessibility_enabled 1")
            log.append("✔ Accesibilidad")
            done(log.toString())
        }
    }
}
