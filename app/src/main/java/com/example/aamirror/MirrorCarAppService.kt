package com.example.aamirror

import android.content.Intent
import android.graphics.Rect
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.AppManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class MirrorCarAppService : CarAppService() {
    // Para un APK de uso personal se aceptan todos los hosts. No publiques esto en Play Store así.
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = MirrorSession()
}

class MirrorSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = MirrorScreen(carContext)
}

class MirrorScreen(carContext: CarContext) : Screen(carContext) {

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            val surface = surfaceContainer.surface ?: return
            if (surfaceContainer.width <= 0 || surfaceContainer.height <= 0) return
            CaptureService.attachSurface(
                SurfaceInfo(surface, surfaceContainer.width, surfaceContainer.height, surfaceContainer.dpi)
            )
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            CaptureService.detachSurface()
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {}
        override fun onStableAreaChanged(stableArea: Rect) {}

        override fun onClick(x: Float, y: Float) = CarInput.tap(x, y)
        override fun onScroll(distanceX: Float, distanceY: Float) = CarInput.scroll(distanceX, distanceY)
        override fun onFling(velocityX: Float, velocityY: Float) = CarInput.fling(velocityX, velocityY)
    }

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                CaptureService.detachSurface()
            }
        })
    }

    override fun onGetTemplate(): Template {
        fun button(title: String, onClick: () -> Unit) =
            Action.Builder().setTitle(title).setOnClickListener { onClick() }.build()

        val actions = ActionStrip.Builder()
            .addAction(button("Atrás") { TouchInjectorService.instance?.back() })
            .addAction(button("Inicio") { TouchInjectorService.instance?.home() })
            .addAction(button("Recientes") { TouchInjectorService.instance?.recents() })
            .addAction(button("Detener") {
                CaptureService.stop(carContext)
                carContext.finishCarApp()
            })
            .build()

        // Action.PAN habilita el modo "arrastrar": solo en ese modo el auto envía onScroll/onFling.
        val mapActions = ActionStrip.Builder().addAction(Action.PAN).build()

        return NavigationTemplate.Builder()
            .setActionStrip(actions)
            .setMapActionStrip(mapActions)
            .setPanModeListener { /* el modo pan solo habilita scroll/fling */ }
            .build()
    }
}
