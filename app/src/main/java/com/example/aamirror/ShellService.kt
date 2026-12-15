package com.example.aamirror

import android.os.Build
import android.os.IBinder
import kotlin.system.exitProcess

/**
 * Corre en un proceso con permisos de "shell" (lo lanza Shizuku). No tiene Context.
 * Apaga el panel físico igual que `scrcpy --turn-screen-off`: SurfaceControl.setDisplayPowerMode.
 * El estado lógico de la pantalla no cambia, así que las apps y la captura siguen funcionando.
 */
class ShellService : IUserService.Stub() {

    override fun destroy() {
        runCatching { setPanelPower(true) }
        exitProcess(0)
    }

    override fun exec(command: String?): String {
        if (command.isNullOrBlank()) return ""
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            p.waitFor()
            (out + err).trim()
        } catch (t: Throwable) {
            "error: ${t.message}"
        }
    }

    override fun setPanelPower(on: Boolean): String {
        return try {
            val token = displayToken()
            val sc = Class.forName("android.view.SurfaceControl")
            // 0 = apagado, 2 = normal
            sc.getMethod("setDisplayPowerMode", IBinder::class.java, Int::class.javaPrimitiveType)
                .invoke(null, token, if (on) 2 else 0)
            "ok"
        } catch (t: Throwable) {
            "error: ${t.cause?.message ?: t.message ?: t.javaClass.simpleName}"
        }
    }

    private fun displayToken(): IBinder {
        if (Build.VERSION.SDK_INT >= 34) {
            // Android 14+: DisplayControl vive en services.jar y hay que cargar su librería nativa.
            val factory = Class.forName("com.android.internal.os.ClassLoaderFactory")
            val create = factory.getDeclaredMethod(
                "createClassLoader",
                String::class.java, String::class.java, String::class.java,
                ClassLoader::class.java, Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType, String::class.java
            )
            val loader = create.invoke(
                null, "/system/framework/services.jar", null, null,
                ClassLoader.getSystemClassLoader(), 0, true, null
            ) as ClassLoader
            val displayControl = loader.loadClass("com.android.server.display.DisplayControl")
            val loadLibrary = Runtime::class.java
                .getDeclaredMethod("loadLibrary0", Class::class.java, String::class.java)
                .apply { isAccessible = true }
            loadLibrary.invoke(Runtime.getRuntime(), displayControl, "android_servers")
            val ids = displayControl.getMethod("getPhysicalDisplayIds").invoke(null) as LongArray
            return displayControl
                .getMethod("getPhysicalDisplayToken", Long::class.javaPrimitiveType)
                .invoke(null, ids[0]) as IBinder
        }
        val sc = Class.forName("android.view.SurfaceControl")
        return if (Build.VERSION.SDK_INT >= 29) {
            sc.getMethod("getInternalDisplayToken").invoke(null) as IBinder
        } else {
            sc.getMethod("getBuiltInDisplay", Int::class.javaPrimitiveType).invoke(null, 0) as IBinder
        }
    }
}
