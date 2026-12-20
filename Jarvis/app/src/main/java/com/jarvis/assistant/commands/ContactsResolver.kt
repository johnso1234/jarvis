package com.jarvis.assistant.commands

import android.content.Context
import android.provider.ContactsContract
import com.jarvis.assistant.core.JarvisPermissions
import java.util.Locale

data class ResolvedContact(
    val displayName: String,
    val phoneNumber: String
)

class ContactsResolver(private val context: Context) {

    fun resolve(rawQuery: String): ResolvedContact? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null

        // Direct phone number spoken ("call 555 123 4567")
        val digitsOnly = trimmed.replace(Regex("[^0-9+]"), "")
        if (digitsOnly.length >= 6 && digitsOnly.count { it.isDigit() } >= 6) {
            return ResolvedContact(displayName = trimmed, phoneNumber = digitsOnly)
        }

        if (!JarvisPermissions.hasContacts(context)) return null

        val lowerQuery = trimmed.lowercase(Locale.US)
        val searchCandidates = expandAliases(lowerQuery)

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY
        )

        val contacts = mutableListOf<Triple<String, String, Int>>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val primaryIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    val isPrimary = cursor.getInt(primaryIdx)
                    if (name.isNotEmpty() && num.isNotEmpty()) {
                        contacts.add(Triple(name, num, isPrimary))
                    }
                }
            }
        }

        if (contacts.isEmpty()) return null

        // 1. Exact match on name or alias
        for (candidate in searchCandidates) {
            val match = contacts
                .filter { it.first.lowercase(Locale.US) == candidate }
                .maxByOrNull { it.third }
            if (match != null) return ResolvedContact(match.first, match.second)
        }

        // 2. Starts-with match
        for (candidate in searchCandidates) {
            val match = contacts
                .filter { it.first.lowercase(Locale.US).startsWith(candidate) }
                .maxByOrNull { it.third }
            if (match != null) return ResolvedContact(match.first, match.second)
        }

        // 3. Contains match
        for (candidate in searchCandidates) {
            val match = contacts
                .filter { it.first.lowercase(Locale.US).contains(candidate) }
                .maxByOrNull { it.third }
            if (match != null) return ResolvedContact(match.first, match.second)
        }

        return null
    }

    private fun expandAliases(query: String): List<String> = when (query) {
        "dad", "father", "papa" -> listOf("dad", "father", "papa")
        "mom", "mum", "mother", "mama" -> listOf("mom", "mum", "mother", "mama")
        "brother", "bro" -> listOf("brother", "bro")
        "sister", "sis" -> listOf("sister", "sis")
        else -> listOf(query)
    }
}
