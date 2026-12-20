# Personalización de Menú Pool

Se integró la imagen cuadrada elegida como icono adaptativo de la aplicación y como imagen superior del menú flotante. La copia optimizada para Android está en `app/src/main/res/drawable-nodpi/pool_logo.webp`.

Se conserva el panel flotante arrastrable desde **MOVER DESDE AQUÍ**, el control de radio de bola y los botones para ocultar/mostrar el menú. Las guías ahora se activan o se ocultan, se pueden limpiar y sus puntos se pueden arrastrar para ajustar la posición.

**IR AL JUEGO** intenta abrir Pool Max directamente mediante el paquete `com.poolmax.game` y usa `com.godot.game.GodotAppLauncher` como alternativa explícita. Esto abre el juego instalado; no lo incluye ni lo instala.

## Compilación

La compilación local en el entorno ARM no pudo completarse por falta del Android SDK. La rama `feature/menupool-branding` se compilará con el workflow **Android CI** del repositorio, que produce un APK debug en `app/build/outputs/apk/debug/app-debug.apk` con identificador `com.example.myapp.debug`.

No se ha probado en un teléfono; el APK debe verificarse en el dispositivo antes de dar por confirmada la apertura del juego.
