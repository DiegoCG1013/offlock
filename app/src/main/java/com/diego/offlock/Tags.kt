package com.diego.offlock

import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.SystemClock
import android.provider.Settings

/**
 * El tag NFC. Un solo tag registrado: se reconoce por su número de serie de fábrica (UID).
 *
 * En el tag se escribe `offlock://toggle` solo para que Android abra Offlock (ToggleActivity)
 * al acercarlo con la app cerrada; lo que vale es el UID. Offlock ayuda, no es una cárcel:
 * no hay más protecciones que esa (y comprobar que el tag está de verdad delante, ver isPresent).
 */
object Tags {
    const val URI = "offlock://toggle"

    enum class NfcState { Missing, Off, On }

    fun state(ctx: Context): NfcState {
        val a = NfcAdapter.getDefaultAdapter(ctx) ?: return NfcState.Missing
        return if (a.isEnabled) NfcState.On else NfcState.Off
    }

    /** Panel del sistema para encender el NFC. */
    fun nfcPanel() = Intent(Settings.Panel.ACTION_NFC)

    fun uid(tag: Tag): String = tag.id.joinToString("") { "%02X".format(it) }

    fun isMine(ctx: Context, tag: Tag) = Prefs(ctx).tagId == uid(tag)

    /**
     * ¿Está el tag de verdad delante del móvil? Lo lee en este momento (no se fía de lo que
     * venga en el intent): otra app podría lanzar ToggleActivity con un Tag inventado con tu UID,
     * pero un Tag inventado no se puede leer. Bloquea unas decenas de ms (E/S con el tag).
     */
    fun isPresent(tag: Tag): Boolean = try {
        val ndef = Ndef.get(tag)
        ndef != null && try {
            ndef.connect()
            ndef.ndefMessage?.records?.any { it.toUri()?.toString() == URI } == true
        } finally {
            runCatching { ndef.close() }
        }
    } catch (_: Exception) {
        false
    }

    private var lastAt = 0L

    /**
     * false si es un rebote: con el móvil al borde del alcance, Android puede leer el tag dos
     * veces seguidas, y eso bloquearía y desbloquearía al momento.
     */
    @Synchronized
    fun notBounce(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastAt < 2_000) return false
        lastAt = now
        return true
    }

    /**
     * Escribe [URI] en el tag. Bloquea (E/S con el tag): llamar fuera del hilo principal.
     * Devuelve null si ha ido bien, o el mensaje de error para mostrar.
     */
    fun write(tag: Tag): String? {
        val msg = NdefMessage(NdefRecord.createUri(URI))
        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                try {
                    if (!ndef.isWritable) return "Este tag está protegido contra escritura."
                    if (ndef.maxSize < msg.byteArrayLength) return "Este tag es demasiado pequeño."
                    ndef.writeNdefMessage(msg)
                } finally {
                    runCatching { ndef.close() }
                }
                null
            } else {
                // Tag nuevo sin formato: se formatea y se escribe a la vez.
                val f = NdefFormatable.get(tag) ?: return "Este tipo de tag no es compatible."
                f.connect()
                try { f.format(msg) } finally { runCatching { f.close() } }
                null
            }
        } catch (_: Exception) {
            "No se ha podido escribir. Mantén el tag quieto hasta que vibre e inténtalo otra vez."
        }
    }
}
