package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.text.NumberFormat
import java.util.Locale

fun formatPrice(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.US)
    formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return formatter.format(amount)
}

fun launchDial(context: Context, phone: String) {
    val cleaned = phone.trim()
    if (cleaned.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}"))
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No dialer app available", Toast.LENGTH_SHORT).show() }
}

fun launchSms(context: Context, phone: String, body: String = "") {
    val cleaned = phone.trim()
    if (cleaned.isEmpty()) return
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(cleaned)}")).apply {
        if (body.isNotBlank()) putExtra("sms_body", body)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No messaging app available", Toast.LENGTH_SHORT).show() }
}

fun launchEmail(context: Context, email: String, subject: String = "", body: String = "") {
    val cleaned = email.trim()
    if (cleaned.isEmpty()) return
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(cleaned)}")).apply {
        if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
        if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No email app available", Toast.LENGTH_SHORT).show() }
}

fun launchWhatsApp(context: Context, rawContact: String, message: String = "") {
    val trimmed = rawContact.trim()
    if (trimmed.isEmpty()) return
    val url = if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
        val parsed = Uri.parse(trimmed)
        if (parsed.scheme?.lowercase() in listOf("http", "https")) trimmed else return
    } else {
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return
        val encodedMsg = Uri.encode(message)
        if (encodedMsg.isNotEmpty()) "https://wa.me/$digits?text=$encodedMsg" else "https://wa.me/$digits"
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "Unable to open contact link", Toast.LENGTH_SHORT).show() }
}
