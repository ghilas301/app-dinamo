package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

@Composable
fun PhoneContactAction(
    phone: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    var showActions by remember(phone) { mutableStateOf(false) }
    val context = LocalContext.current

    Text(
        text = phone,
        style = style.copy(
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline
        ),
        modifier = modifier.clickable { showActions = true }
    )

    if (showActions) {
        AlertDialog(
            onDismissRequest = { showActions = false },
            title = { Text("Numéro du client") },
            text = { Text(phone) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        copyPhone(context, phone)
                        Toast.makeText(context, "Numéro copié", Toast.LENGTH_SHORT).show()
                        showActions = false
                    }) { Text("Copier") }
                    TextButton(onClick = {
                        val dialNumber = phone.filter { it.isDigit() || it == '+' }
                        if (dialNumber.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialNumber")))
                            }
                        }
                        showActions = false
                    }) { Text("Appeler") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showActions = false }) { Text("Fermer") }
            }
        )
    }
}

private fun copyPhone(context: Context, phone: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText("Téléphone client", phone))
}

@Composable
fun InstagramProfileButton(
    instagram: String,
    modifier: Modifier = Modifier,
) {
    val profileUrl = remember(instagram) { instagramProfileUrl(instagram) } ?: return
    val uriHandler = LocalUriHandler.current
    IconButton(
        onClick = { runCatching { uriHandler.openUri(profileUrl) } },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = "Ouvrir le profil Instagram",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

private fun instagramProfileUrl(raw: String): String? {
    val value = raw.trim().removePrefix("@")
    if (value.isBlank()) return null

    val hasScheme = value.startsWith("https://", ignoreCase = true) ||
        value.startsWith("http://", ignoreCase = true)
    if (hasScheme) {
        val uri = Uri.parse(value)
        val host = uri.host?.lowercase()
        if (host != "instagram.com" && host != "www.instagram.com") return null
        return uri.buildUpon().scheme("https").build().toString()
    }

    val path = when {
        value.startsWith("www.instagram.com/", ignoreCase = true) -> value
        value.startsWith("instagram.com/", ignoreCase = true) -> "www.$value"
        else -> "www.instagram.com/${value.trim('/')}/"
    }
    return "https://$path"
}
