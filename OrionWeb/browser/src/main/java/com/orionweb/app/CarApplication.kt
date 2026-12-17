package com.orionweb.app

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import androidx.appcompat.app.AppCompatDelegate
import com.orionweb.app.model.WebStateRepository
import com.orionweb.app.settings.AdBlockSettings
import com.orionweb.app.settings.AppSettings
import com.orionweb.app.adblock.AdBlockHost
import com.orionweb.app.adblock.AdBlockLists
import com.orionweb.app.utils.AppLog
import com.orionweb.app.phone.PhoneMessagesGate
import com.orionweb.app.utils.CarShareTarget
import com.orionweb.app.web.DesktopModeSites
import com.google.android.material.color.DynamicColors

class CarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.orionweb.app.utils.DiagnosticLog.init(this)
        com.orionweb.app.utils.LogRecorder.start(this)
        com.orionweb.app.utils.DiagnosticLog.i("Device", com.orionweb.app.utils.DeviceInfo.line(this))
        AppSettings.init(this)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        DynamicColors.applyToActivitiesIfAvailable(this)

        // Inizializza il gestore delle pubblicità (AdBlock leggero). Qui e non nella Main:
        // se Android Auto avvia solo la Wide, le impostazioni restavano ai valori predefiniti
        // (AdBlock di YouTube spento) finché non si apriva la Main
        AdBlockSettings.init(this)
        AdBlockHost.init(this)
        DesktopModeSites.init(this)
        AdBlockLists.init(this)
        CarShareTarget.watch(this)
        PhoneMessagesGate.watch(this)
        com.orionweb.app.voice.ResumeGate.watch(this)
        com.orionweb.app.utils.BackgroundReport.start(this)
        com.orionweb.app.utils.BackgroundRest.start(this)
        WebStateRepository.init(this)
        watchStartupStalls()
        // Modalità diretta: se è accesa (server di sviluppo) il servizio riparte con l'app
        if (AppSettings.directMode.value && AppSettings.directDevServer.value) com.orionweb.app.direct.DirectModeService.apply(this)
        if (AppSettings.directMode.value) {
            com.orionweb.app.direct.DirectCertificate.ensureDownloaded(this)
            com.orionweb.app.direct.DirectCertificate.autoRenewIfDue(this)
        }
        // Modalità diretta spenta: se CarWeb aveva disattivato Android Auto, lo riattiva (con Shizuku)
        else com.orionweb.app.direct.DirectAndroidAuto.restoreIfNeeded(this)
        // Rimasto riattivato per una sessione diretta finita con l'app chiusa
        if (com.orionweb.app.settings.AppSettings.directMode.value) com.orionweb.app.direct.DirectAndroidAuto.takeBack(this)
    }

    /**
     * Nei primi secondi dopo l'avvio del processo (quando Android Auto apre la Main) registra ogni lavoro del thread principale che dura
     * più di 80 ms, con il nome di chi lo fa: se l'app sembra lenta al tocco, nel log condiviso (riga «StartupStall») si vede che cosa
     * teneva occupato il thread. Poi si spegne da solo: niente costo durante l'uso.
     */
    private fun watchStartupStalls() {
        val looper = Looper.getMainLooper()
        val started = SystemClock.uptimeMillis()
        var begin = 0L
        looper.setMessageLogging { line ->
            val now = SystemClock.uptimeMillis()
            if (line.startsWith(">>>>> Dispatching")) {
                begin = now
            } else if (line.startsWith("<<<<< Finished") && begin != 0L) {
                val took = now - begin
                if (took >= STALL_MS) {
                    // Solo nomi di classi del messaggio (Handler e callback): niente indirizzi né dati dell'utente
                    AppLog.w(TAG, "StartupStall ${took} ms at +${begin - started} ms: ${line.take(160)}")
                }
                begin = 0L
                if (now - started > WATCH_MS) looper.setMessageLogging(null)
            }
        }
    }

    companion object {
        private const val TAG = "CarApplication"
        private const val STALL_MS = 80L
        private const val WATCH_MS = 45_000L
    }
}
