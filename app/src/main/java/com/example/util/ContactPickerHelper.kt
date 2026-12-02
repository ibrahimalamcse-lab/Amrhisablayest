package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract

data class PickedContact(val name: String, val phone: String?)

object ContactPickerHelper {
    fun createPhonePickIntent(): Intent =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

    fun extractContact(context: Context, uri: Uri?): PickedContact? {
        if (uri == null) return null
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else ""
                    val phone = if (numIdx >= 0) cursor.getString(numIdx) else null
                    if (!name.isNullOrBlank()) PickedContact(name.trim(), phone?.trim()) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
