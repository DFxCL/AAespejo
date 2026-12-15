package com.example.aamirror

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/** Pantalla de configuración en el teléfono: permisos + iniciar/detener la captura. */
class MainActivity : ComponentActivity() {

    private lateinit var status: TextView

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data
            if (result.resultCode == RESULT_OK && data != null) {
                val i = Intent(this, CaptureService::class.java)
                    .putExtra(CaptureService.EXTRA_RESULT_CODE, result.resultCode)
                    .putExtra(CaptureService.EXTRA_DATA, data)
                ContextCompat.startForegroundService(this, i)
            }
            refresh()
        }

    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        fun label(text: String) = TextView(this).apply {
            this.text = text
            textSize = 15f
            setPadding(0, pad / 2, 0, pad / 4)
        }

        fun button(text: String, onClick: () -> Unit) = Button(this).apply {
            this.text = text
            isAllCaps = false
            setOnClickListener { onClick() }
        }

        status = TextView(this).apply { textSize = 15f }

        root.addView(TextView(this).apply {
            text = "AA Mirror"
            textSize = 24f
            gravity = Gravity.START
        })
        root.addView(status)

        root.addView(label("1. Permisos (una sola vez)"))
        root.addView(button("Servicio de accesibilidad (toques desde el auto)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("Permitir modificar ajustes (brillo mínimo)") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
            )
        })
        if (Build.VERSION.SDK_INT >= 33) {
            root.addView(button("Permitir notificaciones") {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
        }

        root.addView(Switch(this).apply {
            text = "Modo pantalla apagada (brillo al mínimo)"
            isChecked = prefs.getBoolean("dim", true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("dim", checked).apply() }
        })

        root.addView(label("Shizuku (opcional)"))
        root.addView(button("Conceder permiso de Shizuku a AA Mirror") {
            if (!ShizukuController.isRunning()) {
                Toast.makeText(this, "Abre Shizuku e inícialo primero", Toast.LENGTH_LONG).show()
            } else {
                ShizukuController.requestPermission()
            }
        })
        root.addView(button("Autoconceder permisos con Shizuku") {
            if (!ShizukuController.hasPermission()) {
                Toast.makeText(this, "Falta el permiso de Shizuku", Toast.LENGTH_LONG).show()
            } else {
                ShizukuController.grantPermissions(this) { summary ->
                    runOnUiThread {
                        Toast.makeText(this, summary, Toast.LENGTH_LONG).show()
                        refresh()
                    }
                }
            }
        })
        root.addView(Switch(this).apply {
            text = "Apagar el panel de verdad (Shizuku)"
            isChecked = prefs.getBoolean("panel_off", false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("panel_off", checked).apply() }
        })

        root.addView(label("2. Captura"))
        root.addView(button("Iniciar captura") {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        })
        root.addView(button("Detener") {
            CaptureService.stop(this)
            refresh()
        })

        root.addView(label("3. Conecta el teléfono al auto y abre \"AA Mirror\" en el menú de apps de Android Auto."))

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { refresh() } }
    private val binderListener = Shizuku.OnBinderReceivedListener { runOnUiThread { refresh() } }

    override fun onStart() {
        super.onStart()
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
    }

    override fun onStop() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val a11y = TouchInjectorService.instance != null
        val write = ScreenDimmer.canWrite(this)
        val notif = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val running = CaptureService.isRunning
        fun mark(ok: Boolean) = if (ok) "✔" else "✘"
        status.text = """
            ${mark(a11y)} Accesibilidad (toques)
            ${mark(write)} Ajustes del sistema (brillo)
            ${mark(notif)} Notificaciones
            ${mark(ShizukuController.isRunning())} Shizuku en marcha
            ${mark(ShizukuController.hasPermission())} Permiso de Shizuku
            ${mark(running)} Captura ${if (running) "activa" else "detenida"}
        """.trimIndent()
    }
}
