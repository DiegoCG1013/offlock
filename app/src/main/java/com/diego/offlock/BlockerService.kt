package com.diego.offlock

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/**
 * El bloqueo. Solo recibe TYPE_WINDOW_STATE_CHANGED y no lee el contenido de la pantalla.
 * Sin polling ni wakelocks: el sistema nos despierta cuando cambia la ventana en primer plano.
 *
 * Al abrir una app bloqueada, te manda a la pantalla de inicio (como el botón de inicio).
 * Cerrar otras apps no es posible desde Android 14.
 * Asumido: la app bloqueada asoma un instante antes de salir.
 */
class BlockerService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        /** El servicio en marcha (para dibujar el aviso de cambio de modo), o null. */
        @Volatile var instance: BlockerService? = null
            private set
    }

    private lateinit var prefs: Prefs

    // Caché en memoria del estado: cada evento solo hace un par de comparaciones.
    private var locked = false
    private var apps: Set<String> = emptySet()
    private var emergencyAt = 0L

    private var lastToastAt = 0L

    override fun onServiceConnected() {
        instance = this
        prefs = Prefs(this)
        Emergency.checkExpired(this)
        reload()
        prefs.sp.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) = reload()

    /**
     * La app en primer plano, según los últimos eventos. Sirve para echarte de una app
     * bloqueada que ya estaba abierta cuando pasas a Offline (con el tag o el widget no llega
     * ningún evento nuevo de esa app).
     */
    private var foreground: String? = null

    /**
     * Se está en la pantalla de inicio (el widget solo se toca desde ahí). Hace falta porque al
     * volver al inicio con el gesto no siempre llega un evento del launcher, y [foreground]
     * seguiría siendo la última app: al pasar a Offline te "echaría" del inicio y el launcher
     * saltaría a su primera página.
     */
    fun atHome() {
        foreground = null
    }

    private fun reload() {
        val wasLocked = locked
        locked = prefs.locked
        apps = prefs.blockedApps
        emergencyAt = prefs.emergencyAt
        if (!wasLocked && locked) foreground?.let { if (it in apps) block(it) }
    }

    /**
     * ¿Este evento dice qué app está delante? No cuentan la barra del sistema, el teclado ni
     * las ventanas propias que no son la pantalla de Offlock (ToggleActivity, el aviso central).
     */
    private fun isForegroundApp(pkg: String, cls: String?): Boolean = when (pkg) {
        "com.android.systemui" -> false
        packageName -> cls == MainActivity::class.java.name
        else -> pkg != Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (isForegroundApp(pkg, event.className?.toString())) foreground = pkg

        if (!locked || pkg !in apps) return
        block(pkg)
    }

    private fun block(pkg: String) {

        // ¿Venció la emergencia? Entonces no se bloquea (y se desbloquea todo).
        if (emergencyAt != 0L && System.currentTimeMillis() >= emergencyAt) {
            Emergency.checkExpired(this)
            return
        }

        performGlobalAction(GLOBAL_ACTION_HOME)

        // Como mucho un aviso cada 2 s (al salir pueden llegar varios eventos).
        // El sistema pone el icono de Offlock al lado, así que basta con "Instagram bloqueado".
        val now = SystemClock.elapsedRealtime()
        if (now - lastToastAt >= 2_000) {
            lastToastAt = now
            Toast.makeText(this, "${label(pkg)} bloqueado", Toast.LENGTH_SHORT).show()
        }
    }

    private fun label(pkg: String): CharSequence = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0))
    } catch (_: Exception) {
        pkg
    }

    override fun onInterrupt() {}

    private var switchView: android.view.View? = null

    /** El aviso de cambio de modo en el centro de la pantalla (ver SwitchOverlay). */
    fun showSwitch(locked: Boolean) {
        switchView = runCatching { SwitchOverlay.attach(this, locked, switchView) }.getOrNull()
    }

    override fun onDestroy() {
        instance = null
        if (::prefs.isInitialized) prefs.sp.unregisterOnSharedPreferenceChangeListener(this)
        super.onDestroy()
    }
}
