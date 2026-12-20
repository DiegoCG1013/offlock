package com.diego.offlock

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.diego.offlock.ui.HomeScreen
import com.diego.offlock.ui.InkHost
import com.diego.offlock.ui.HomeState
import com.diego.offlock.ui.OfflockTheme
import com.diego.offlock.ui.PickerScreen
import com.diego.offlock.ui.SetupScreen
import com.diego.offlock.ui.TagChip
import com.diego.offlock.ui.TagRegistration
import com.diego.offlock.ui.TagSheet
import kotlinx.coroutines.delay

/** Las pantallas de la app. Sin librería de navegación: un simple estado. */
private enum class Screen { Home, Setup, Picker }

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs

    // Estado observable por Compose. Se rellena desde Prefs y los permisos.
    private var locked by mutableStateOf(false)
    private var lockedAt by mutableLongStateOf(0L)
    private var apps by mutableStateOf(emptySet<String>())
    private var emergencyAt by mutableLongStateOf(0L)
    private var accessibilityOn by mutableStateOf(false)
    private var usageOn by mutableStateOf(false)
    private var notificationsOn by mutableStateOf(false)
    private var hasTag by mutableStateOf(false)
    private var nfcState by mutableStateOf(Tags.NfcState.Missing)

    /** Hoja de registro del tag: null = cerrada. */
    private var registration by mutableStateOf<TagRegistration?>(null)
    @Volatile private var registering = false
    /** Se incrementa cada vez que tu tag se acerca con la app abierta (lo recoge Compose). */
    private var tagTaps by mutableIntStateOf(0)

    // Con Offlock en pantalla, el tag lo lee la propia app (modo lector), no ToggleActivity:
    // así se registra, y al cambiar de estado se ve la mancha. Llega en un hilo aparte.
    private val onTag = NfcAdapter.ReaderCallback { tag -> onTagRead(tag) }

    // Si se enciende o apaga el NFC con la app abierta (p. ej. desde los ajustes rápidos).
    private val nfcReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { readPermissions(); startReader() }
    }

    // La ventana del sistema "¿Permitir que Offlock envíe notificaciones?" (Android 13+).
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        readPermissions()
        // Denegado y el sistema ya no pregunta más: a sus Ajustes, con el interruptor.
        if (!granted && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            startActivity(Permissions.notificationsIntent(this))
        }
    }

    private fun requestNotifications() {
        prefs.askedNotifications = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startActivity(Permissions.notificationsIntent(this))
        }
    }
    private var resumed by mutableStateOf(false)

    // Si el widget o el servicio cambian el estado con la app abierta, la UI se entera.
    // (Referencia fuerte: SharedPreferences solo guarda una débil.)
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> readPrefs() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        readPrefs()
        readPermissions()
        LockWidget.redrawAll(this)

        // Como el resto de apps: al entrar por primera vez, la ventana de permiso de notificaciones.
        if (!notificationsOn && !prefs.askedNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotifications()
        }

        setContent {
            // Al entrar, si falta lo imprescindible, directo a la configuración.
            var screen by rememberSaveable {
                mutableStateOf(if (accessibilityOn && notificationsOn) Screen.Home else Screen.Setup)
            }
            var now by androidx.compose.runtime.remember { mutableLongStateOf(System.currentTimeMillis()) }

            // Reloj para la cuenta atrás y el "desde hace": solo con la app visible.
            LaunchedEffect(resumed) {
                while (resumed) {
                    now = System.currentTimeMillis()
                    if (emergencyAt != 0L && now >= emergencyAt) Emergency.checkExpired(this@MainActivity)
                    delay(1_000)
                }
            }

            BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

            InkHost { ink ->
            // Tu tag con la app abierta: mancha desde el candado del centro y cambio de estado.
            LaunchedEffect(tagTaps) {
                if (tagTaps == 0) return@LaunchedEffect
                val goLock = !locked
                if (goLock) Haptics.lock(this@MainActivity) else Haptics.unlock(this@MainActivity)
                ink.reveal()
                if (goLock) Locker.lock(this@MainActivity) else Locker.unlock(this@MainActivity)
            }
            OfflockTheme(locked = locked, instant = ink.active) {
                registration?.let { r ->
                    TagSheet(
                        state = r,
                        nfcOn = nfcState == Tags.NfcState.On,
                        onOpenNfc = { startActivity(Tags.nfcPanel()) },
                        onDismiss = { closeRegistration() },
                    )
                }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val forward = targetState != Screen.Home
                        (slideInHorizontally(tween(300)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(300)))
                            .togetherWith(slideOutHorizontally(tween(300)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(200)))
                    },
                    label = "pantalla",
                ) { s ->
                    when (s) {
                        Screen.Home -> HomeScreen(
                            s = HomeState(locked, lockedAt, apps.sorted(), emergencyAt, now, accessibilityOn, hasTag, tagChip()),
                            onLock = { Locker.lock(this@MainActivity) },
                            onUnlock = { Locker.unlock(this@MainActivity) },
                            onStartEmergency = { Emergency.start(this@MainActivity) },
                            onOpenSetup = { screen = Screen.Setup },
                            onOpenPicker = { screen = Screen.Picker },
                            onTagChip = {
                                when (tagChip()) {
                                    TagChip.Register -> openRegistration()
                                    TagChip.NfcOff -> startActivity(Tags.nfcPanel())
                                    else -> Unit
                                }
                            },
                            onMessage = { toast(it) },
                        )
                        Screen.Setup -> SetupScreen(
                            accessibilityOn = accessibilityOn,
                            usageOn = usageOn,
                            notificationsOn = notificationsOn,
                            hasTag = hasTag,
                            tagChip = tagChip(),
                            locked = locked,
                            onAskNotifications = { requestNotifications() },
                            onRegisterTag = { openRegistration() },
                            onOpenAccessibility = { startActivity(Permissions.accessibilityIntent(this@MainActivity)) },
                            onOpenRestricted = { startActivity(Permissions.appInfoIntent(this@MainActivity)) },
                            onOpenUsage = { startActivity(Permissions.usageAccessIntent(this@MainActivity)) },
                            onDone = { screen = Screen.Home },
                        )
                        Screen.Picker -> PickerScreen(
                            initial = apps,
                            usageOn = usageOn,
                            onAskUsage = { startActivity(Permissions.usageAccessIntent(this@MainActivity)) },
                            onBack = { screen = Screen.Home },
                            onSave = { chosen ->
                                if (Locker.setBlockedApps(this@MainActivity, chosen)) {
                                    toast("Guardado: ${chosen.size} apps"); screen = Screen.Home
                                } else toast("Con el candado puesto no se puede editar")
                            },
                        )
                    }
                }
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val f = IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) registerReceiver(nfcReceiver, f, RECEIVER_NOT_EXPORTED)
        else registerReceiver(nfcReceiver, f)
        prefs.sp.registerOnSharedPreferenceChangeListener(prefsListener)
        Emergency.checkExpired(this)
        readPrefs()
        readPermissions() // por si vuelve de Ajustes con un permiso nuevo
        resumed = true
        startReader()
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        unregisterReceiver(nfcReceiver)
        NfcAdapter.getDefaultAdapter(this)?.let { runCatching { it.disableReaderMode(this) } }
        prefs.sp.unregisterOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun readPrefs() {
        locked = prefs.locked
        lockedAt = prefs.lockedAt
        apps = prefs.blockedApps
        emergencyAt = prefs.emergencyAt
        hasTag = prefs.tagId != null
    }

    private fun readPermissions() {
        accessibilityOn = Accessibility.isEnabled(this)
        usageOn = Permissions.hasUsageAccess(this)
        notificationsOn = Permissions.hasNotifications(this)
        nfcState = Tags.state(this)
    }

    private fun tagChip() = when {
        nfcState == Tags.NfcState.Missing -> TagChip.NoNfc
        !hasTag -> TagChip.Register
        nfcState == Tags.NfcState.Off -> TagChip.NfcOff
        else -> TagChip.Ready
    }

    private fun startReader() {
        val a = NfcAdapter.getDefaultAdapter(this) ?: return
        if (!resumed || !a.isEnabled) return
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS // en su lugar, nuestra vibración
        runCatching { a.enableReaderMode(this, onTag, flags, null) }
    }

    /** Registrar o cambiar el tag: solo en Online (con el tag puesto no se cambia). */
    private fun openRegistration() {
        if (locked && hasTag) { toast("Ponte online para cambiar el tag"); return }
        registering = true
        registration = TagRegistration.Waiting
    }

    private fun closeRegistration() {
        registering = false
        registration = null
    }

    /** Hilo del NFC: registrar (escribir y guardar) o, si ya es tu tag, cambiar de estado. */
    private fun onTagRead(tag: Tag) {
        if (registering) {
            val error = Tags.write(tag)
            runOnUiThread {
                if (!registering) return@runOnUiThread
                if (error == null) {
                    prefs.tagId = Tags.uid(tag)
                    registering = false
                    Haptics.lock(this)
                    registration = TagRegistration.Done
                } else {
                    Haptics.refuse(this)
                    registration = TagRegistration.Error(error)
                }
            }
            return
        }
        runOnUiThread {
            when {
                !hasTag -> toast("Primero registra el tag")
                !Tags.isMine(this, tag) -> { Haptics.refuse(this); toast("Este no es tu tag") }
                Tags.notBounce() -> tagTaps++
            }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
