package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object TagadaSender {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    private val MESSENGER_PACKAGES = listOf("com.facebook.orca", "com.facebook.mlite")

    /**
     * Normalizes a phone number into digits suitable for WhatsApp deep links.
     * Handles Bangladesh local numbers (01XXXXXXXXX -> 8801XXXXXXXXX),
     * '+' international prefixes, and '00' international prefixes.
     */
    fun normalizePhoneForWhatsApp(rawPhone: String?): String {
        val raw = rawPhone?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val hasPlus = raw.startsWith("+")
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 7) return ""
        return when {
            hasPlus -> digits
            digits.startsWith("00") && digits.length > 9 -> digits.drop(2)
            digits.startsWith("01") && digits.length == 11 && digits[2] in '3'..'9' -> "88$digits"
            else -> digits
        }
    }

    fun sendViaWhatsApp(context: Context, phone: String?, message: String, chooserTitle: String) {
        val normalized = normalizePhoneForWhatsApp(phone)
        if (normalized.isNotEmpty()) {
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$normalized&text=${Uri.encode(message)}")
            for (pkg in WHATSAPP_PACKAGES) {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (tryStartActivity(context, intent)) return
            }
        }
        for (pkg in WHATSAPP_PACKAGES) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, sendIntent)) return
        }
        Toast.makeText(context, "WhatsApp not found — choose an app to send", Toast.LENGTH_SHORT).show()
        shareViaSystemChooser(context, message, chooserTitle)
    }

    fun sendViaMessenger(context: Context, message: String, chooserTitle: String) {
        for (pkg in MESSENGER_PACKAGES) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, sendIntent)) return
        }
        Toast.makeText(context, "Messenger not found — choose an app to send", Toast.LENGTH_SHORT).show()
        shareViaSystemChooser(context, message, chooserTitle)
    }

    fun sendViaSms(context: Context, phone: String?, message: String, chooserTitle: String) {
        val target = phone?.trim().orEmpty()
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(target)}")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStartActivity(context, smsIntent)) {
            shareViaSystemChooser(context, message, chooserTitle)
        }
    }

    fun shareViaSystemChooser(context: Context, message: String, chooserTitle: String) {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(share, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStartActivity(context, chooser)
    }

    fun copyMessage(context: Context, message: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Tagada", message))
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
