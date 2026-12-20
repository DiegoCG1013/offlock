package com.diego.offlock

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.widget.Toast

/**
 * Recibe el tag cuando Offlock no está en pantalla: Android la abre al leer `offlock://toggle`.
 * Invisible y sin Compose (arranca al instante): comprueba que es tu tag, cambia el estado,
 * vibra, avisa y se cierra. Tiene que cerrarse dentro de onCreate (tema NoDisplay).
 * Con Offlock abierto no se usa: ahí lee el tag MainActivity (modo lector).
 */
class ToggleActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle()
        finish()
    }

    private fun handle() {
        if (intent?.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        } ?: return

        when {
            Prefs(this).tagId == null -> toast("Registra el tag en Offlock primero")
            !Tags.isMine(this, tag) -> { Haptics.refuse(this); toast("Este no es tu tag") }
            !Tags.notBounce() -> Unit
            // Lectura real del tag: descarta intents con un Tag falso enviados por otras apps.
            !Tags.isPresent(tag) -> toast("Mantén el tag quieto un momento")
            else -> {
                if (Prefs(this).locked) Haptics.unlock(this) else Haptics.lock(this)
                Locker.toggle(this) // con el aviso de la galleta/cuadrado en el centro
            }
        }
    }

    private fun toast(msg: String) = Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
}
