# AA Mirror

App para Android que duplica la pantalla del teléfono en Android Auto, con brillo mínimo en el teléfono ("pantalla apagada") y toques desde la pantalla del auto.

> Código escrito sin poder compilarlo ni probarlo en un auto. Es un punto de partida sólido, pero espera ajustar algún detalle al primer build.

## Compilar

1. Abre esta carpeta en Android Studio (Koala o más nuevo). Descargará Gradle y las dependencias.
2. `Build > Build Bundle(s) / APK(s) > Build APK(s)`.
3. El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Instalar para que aparezca en Android Auto

Android Auto solo muestra apps de Play Store, salvo que actives esto:

1. Android Auto en el teléfono: toca 10 veces "Versión" para activar **Ajustes de desarrollador**.
2. Menú ⋮ > Ajustes de desarrollador > activa **Fuentes desconocidas**.
3. Instala el APK con tu instalador (AAAD, KingInstaller, UnknownAuto o el que uses con AAEnable) para que figure como "instalado desde Play Store". Instalarlo directo con el instalador normal suele no bastar.

No encontré documentación fiable de "AAEnable" como herramienta. Si su método de instalación es equivalente al de AAAD, este APK funcionará igual, porque es un APK normal con el manifiesto que Android Auto espera.

## Usar

1. Abre **AA Mirror** en el teléfono y concede: accesibilidad, modificar ajustes del sistema y notificaciones.
2. Toca **Iniciar captura** y acepta el aviso de grabación de pantalla.
3. Conecta el teléfono al auto y abre **AA Mirror** en el menú de apps.
4. Botones del auto: Atrás, Inicio, Recientes, Detener. Los toques funcionan directo. Para **arrastrar**, activa el botón de mano (modo pan) del mapa.

## Cómo funciona la "pantalla apagada"

Si el panel se apaga de verdad, la captura se congela en negro. Por eso la app mantiene el teléfono **encendido con el brillo al mínimo** (wake lock + brillo 1). En pantallas OLED casi no consume. El brillo original se restaura al detener.

## Apagar el panel de verdad con Shizuku (opcional)

Con [Shizuku](https://shizuku.rikka.app/) en marcha, AA Mirror puede apagar el panel físico igual que `scrcpy --turn-screen-off` (`SurfaceControl.setDisplayPowerMode`). El teléfono sigue "encendido" para el sistema, así que las apps y la captura continúan.

1. Instala Shizuku e inícialo (depuración inalámbrica, sin root). Hay que repetirlo tras reiniciar el teléfono.
2. En AA Mirror: **Conceder permiso de Shizuku** y activa **Apagar el panel de verdad**.
3. Opcional: **Autoconceder permisos con Shizuku** activa por ti accesibilidad, modificar ajustes y notificaciones.
4. Inicia la captura. Si el panel no se puede apagar, vuelve al brillo mínimo y lo avisa.

Es la parte menos probada: usa APIs ocultas de Android que cambian entre versiones. Si no apaga, dime tu versión de Android y el mensaje de error que muestra.

## Límites a tener en cuenta

- **Arrastre**: el sentido puede salir invertido según el auto; si pasa, cambia `-=` por `+=` en `CarInput.scroll`.
- **Video/DRM**: apps con contenido protegido (Netflix, etc.) se ven negras. Es una restricción de Android.
- **Seguridad**: Android Auto limita el video mientras conduces. Úsalo estacionado o como acompañante.
- Google parchea el sideload de Android Auto con cierta frecuencia; puede dejar de funcionar tras una actualización.
- `ALLOW_ALL_HOSTS_VALIDATOR` es solo para uso personal.
