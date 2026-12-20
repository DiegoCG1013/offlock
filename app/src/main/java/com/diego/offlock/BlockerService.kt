package com.diego.offlock

import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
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
     * La app en primer plano, según los últimos eventos de accesibilidad. Es solo el plan B de
     * [appInFront]: al volver al inicio con el gesto no siempre llega un evento del launcher,
     * así que puede quedarse con la última app aunque ya no esté delante.
     */
    private var foreground: String? = null

    /** Se está en la pantalla de inicio (el widget solo se toca desde ahí). */
    fun atHome() {
        foreground = null
    }

    private fun reload() {
        val wasLocked = locked
        locked = prefs.locked
        apps = prefs.blockedApps
        emergencyAt = prefs.emergencyAt
        // Al pasar a Offline con una app bloqueada delante (tag o widget), te echa de ella:
        // de esa app no llega ningún evento nuevo que lo dispare.
        if (!wasLocked && locked) appInFront()?.let { if (it in apps) block(it) }
    }

    /**
     * ¿Qué app está delante de verdad? Con «Datos de uso», la última pantalla que Android dice
     * que se abrió (el launcher también cuenta: si estás en el inicio, no te echa a ninguna
     * parte ni te mueve de página). La pantalla del tag (ToggleActivity) no cuenta: se abre
     * encima de la app en la que estás. Sin ese permiso, lo que dijeron los eventos.
     */
    private fun appInFront(): String? {
        if (!Permissions.hasUsageAccess(this)) return foreground
        val now = System.currentTimeMillis()
        val events = getSystemService(UsageStatsManager::class.java)
            .queryEvents(now - 24 * 3_600_000L, now) ?: return foreground
        val e = UsageEvents.Event()
        var last: String? = null
        while (events.getNextEvent(e)) {
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED && e.className != ToggleActivity::class.java.name)
                last = e.packageName
        }
        return last ?: foreground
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
