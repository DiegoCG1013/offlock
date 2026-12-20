# Offlock

App personal para Android que bloquea las apps que elijas. Pasas a **Offline** y esas apps no se
abren. Para volver a **Online** tienes que acercar un tag NFC físico, que puedes dejar en otra
habitación.

No pretende ser una cárcel. Si haces trampas (por ejemplo, te fabricas otro tag), es cosa tuya: la
app solo comprueba que el tag es el que registraste.

## Cómo funciona

- **Online / Offline.** Se cambia con el deslizable de la app, con el widget o acercando el tag.
  Para pasar a Offline basta con deslizar; para volver a Online hace falta el tag.
- **Modo prueba.** Mientras no hay ningún tag registrado, el deslizable también te devuelve a Online.
  Al registrar el tag, el modo prueba se desactiva solo.
- **Bloqueo.** Un servicio de accesibilidad (`BlockerService`) detecta cuándo se abre una app
  bloqueada y te lleva a la pantalla de inicio, con un aviso «X bloqueado». No lee el contenido de la
  pantalla.
- **Tag NFC.** Se registra desde la app (chip «Registrar tag» o el paso 3 de la configuración). Offlock
  guarda el identificador (UID) del tag y le escribe `offlock://toggle`, así que funciona aunque la
  app esté cerrada.
  - Sirven tags NTAG213, NTAG215 o NTAG216. Si lo vas a pegar sobre metal, que sea «on-metal».
- **Emergencia.** Si no tienes el tag a mano, puedes pedir un desbloqueo que llega a los 15 minutos.
  Si pasas el tag antes, la emergencia se cancela.
- **Animaciones.**
  - Con la app abierta, el tema cambia con una mancha de tinta que se extiende desde el deslizable:
    el modo Online usa los colores del sistema y el Offline es negro con el color de acento.
  - Fuera de la app (tag o widget), aparece en el centro de la pantalla una forma de galleta que se
    convierte en cuadrado (o al revés), y una onda que se desvanece.

## Instalar (sin compilar nada)

1. Descarga el `.apk` de la última versión en
   [Releases](https://github.com/DiegoCG1013/offlock/releases) e instálalo. Android avisará de que
   la app no viene de Play Store; acepta.
2. Abre Offlock y sigue la pantalla de configuración (ver [Instalación en el móvil](#instalación-en-el-móvil)).

Para recibir las actualizaciones automáticamente: añade la URL del repositorio en
[Obtainium](https://github.com/ImranR98/Obtainium) y activa **Include prereleases** (por ahora todas
las versiones son pre-release).

## Entorno de desarrollo (todo en Docker)

En el ordenador no se instala ninguna herramienta de Android: solo hace falta Docker. Si usas VS
Code, también la extensión **Dev Containers**. El JDK, el Android SDK, adb y Gradle están dentro de
la imagen `offlock-dev`; el código está en esta carpeta, que se monta dentro del contenedor.

El script `./dev` ejecuta un comando dentro del contenedor y, la primera vez, construye la imagen:

```bash
./dev ./gradlew assembleDebug lintDebug   # compilar y revisar
./dev ./gradlew installDebug              # instalar en el móvil
./dev adb devices
./dev                                     # abrir una terminal dentro del contenedor
```

Otra opción: abrir la carpeta en VS Code y elegir *Reopen in Container*.

### Conectar el móvil por wifi
1. En el móvil: Opciones de desarrollador → **Depuración inalámbrica** → *Vincular con código*.
2. Ejecuta `./dev adb pair IP:PUERTO CÓDIGO`. Solo hace falta la primera vez, porque la clave se
   guarda en el volumen `offlock-android`. Si no ves la IP, `./dev adb mdns services` la muestra.
3. A partir de ahí, adb encuentra el móvil por la red mientras la depuración inalámbrica esté activa.
   A veces el primer intento falla con «No connected devices!»; si pasa, repite el comando.

Para instalar por cable: `USB=1 ./dev ./gradlew installDebug`.

### Borrarlo todo del ordenador
```bash
docker rmi offlock-dev
docker volume rm offlock-gradle offlock-android
```

## Instalación en el móvil

1. Ejecuta `./dev ./gradlew installDebug`.
2. Abre Offlock y sigue la pantalla de configuración:
   1. **Accesibilidad** (imprescindible). Como la app no viene de Play Store, Android la marca como
      «ajuste restringido». Para permitirla: Ajustes → Apps → Offlock → ⋮ → *Permitir ajustes
      restringidos*.
   2. **Avisos.** Sin este permiso, Android oculta los avisos de la app.
   3. **Tu tag.** Lo registras acercándolo al móvil.
   4. **Datos de uso** (opcional). Sirve para ordenar las apps por tiempo de uso.
3. Elige las apps que quieres bloquear y desliza a Offline.

Opcional: para que el servicio de accesibilidad se reactive solo si se desactiva:
```bash
./dev adb shell pm grant com.diego.offlock android.permission.WRITE_SECURE_SETTINGS
```

Para probar la emergencia sin esperar 15 minutos, cambia temporalmente `Emergency.DELAY_MS` (por
ejemplo a `60_000L`, un minuto) y vuelve a instalar.

## Sacar una versión nueva

La clave de firma está en `~/.offlock-signing/` (`release.jks` y `keystore.properties`), **fuera del
repositorio**. `./dev` la monta en el contenedor en modo solo lectura. **Guarda una copia de
seguridad**: si se pierde, quien tenga la app instalada no podrá actualizar sin desinstalarla.

1. Sube `versionCode` (+1) y `versionName` en `app/build.gradle.kts`.
2. `./dev ./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.
3. `gh release create vX.Y.Z Offlock-X.Y.Z.apk --prerelease --title "Offlock X.Y.Z" --notes "…"`

La versión release está firmada con otra clave que la de desarrollo (`installDebug`): para pasar
de una a otra en el mismo móvil hay que desinstalar.

## Estructura

Todo está en `app/src/main/java/com/diego/offlock/`:

| Fichero | Qué hace |
|---|---|
| `Locker.kt` | Único punto de entrada para cambiar de modo: toggle, lock, unlock |
| `Prefs.kt` | Estado guardado: modo, apps bloqueadas, tag, emergencia |
| `BlockerService.kt` | Servicio de accesibilidad: te saca de las apps bloqueadas y dibuja la animación central |
| `Tags.kt` | NFC: leer el UID, escribir el tag, evitar lecturas dobles |
| `ToggleActivity.kt` | Recibe el tag cuando la app está cerrada (`offlock://toggle`) |
| `SwitchOverlay.kt` | Animación central al cambiar de modo fuera de la app |
| `LockWidget.kt` | Widget deslizable 2×1 |
| `Emergency.kt` | Desbloqueo de emergencia a los 15 minutos (AlarmManager) |
| `BootReceiver.kt` | Tras reiniciar: reprograma la emergencia y reactiva el servicio |
| `Accessibility.kt`, `Permissions.kt`, `Haptics.kt` | Utilidades |
| `MainActivity.kt` | Pantalla principal, lector NFC con la app abierta, registro del tag |
| `ui/` | Pantallas en Jetpack Compose (Material 3): inicio, configuración, selector de apps, hoja del tag, tema y animación de tinta |
