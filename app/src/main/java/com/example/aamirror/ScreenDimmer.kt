package com.example.aamirror

import android.content.Context
import android.provider.Settings

/**
 * "Pantalla apagada": la captura de pantalla (MediaProjection) deja de producir imagen si el
 * panel se apaga de verdad, así que el teléfono se deja ENCENDIDO pero con el brillo al mínimo.
 * Requiere el permiso especial "Modificar ajustes del sistema" (WRITE_SETTINGS).
 */
object ScreenDimmer {
    private const val PREFS = "dimmer"
    private const val KEY_BRIGHTNESS = "prev_brightness"
    private const val KEY_MODE = "prev_mode"
    private const val KEY_ACTIVE = "active"

    fun canWrite(ctx: Context) = Settings.System.canWrite(ctx)

    fun enable(ctx: Context) {
        if (!canWrite(ctx)) return
        val cr = ctx.contentResolver
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Solo guardamos los valores originales la primera vez (por si el proceso muere y reinicia)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) {
            prefs.edit()
                .putInt(KEY_MODE, Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL))
                .putInt(KEY_BRIGHTNESS, Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128))
                .putBoolean(KEY_ACTIVE, true)
                .apply()
        }
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, 1)
    }

    fun restore(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false) || !canWrite(ctx)) return
        val cr = ctx.contentResolver
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, prefs.getInt(KEY_BRIGHTNESS, 128))
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
            prefs.getInt(KEY_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL))
        prefs.edit().putBoolean(KEY_ACTIVE, false).apply()
    }
}
