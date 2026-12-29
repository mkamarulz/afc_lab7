package com.example.nfc

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Handler
import android.os.Looper
import com.example.model.NfcStatus
import java.util.Locale

class NfcReaderController(context: Context) {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context.applicationContext)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun getStatus(): NfcStatus {
        val nfcAdapter = adapter ?: return NfcStatus.UNAVAILABLE
        return if (nfcAdapter.isEnabled) NfcStatus.READY else NfcStatus.DISABLED
    }

    fun enableReaderMode(activity: Activity, onTagUidRead: (String) -> Unit): NfcStatus {
        val status = getStatus()
        if (status != NfcStatus.READY) return status

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

        adapter?.enableReaderMode(
            activity,
            { tag: Tag? ->
                val uidBytes = tag?.id ?: return@enableReaderMode
                if (uidBytes.isEmpty()) return@enableReaderMode
                val formattedUid = formatUid(uidBytes)
                mainHandler.post { onTagUidRead(formattedUid) }
            },
            flags,
            null
        )
        return NfcStatus.READY
    }

    fun disableReaderMode(activity: Activity) {
        try {
            adapter?.disableReaderMode(activity)
        } catch (_: IllegalStateException) {
            // Activity may already be finishing without NFC attached.
        }
    }

    companion object {
        fun formatUid(bytes: ByteArray): String =
            bytes.joinToString(separator = ":") { byte ->
                String.format(Locale.ROOT, "%02X", byte)
            }
    }
}
