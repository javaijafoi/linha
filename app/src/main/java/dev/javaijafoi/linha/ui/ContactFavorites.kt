package dev.javaijafoi.linha.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.ContactEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Foto do contato (miniatura da agenda) ou as iniciais num círculo. */
@Composable
fun ContactAvatar(contact: ContactEntry, pal: Pal, size: Dp) {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(initialValue = null, contact.photoUri) {
        val uri = contact.photoUri ?: return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap()
                }
            } catch (_: Throwable) {
                null
            }
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(pal.accent.copy(alpha = 0.18f))
    ) {
        val bmp = photo
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contact.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                text = initialsOf(contact.name),
                color = pal.accent,
                fontFamily = pal.primaryFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.36f).sp
            )
        }
    }
}

private fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
    }
}

/** Faixa "Pessoas" no topo da aba Favoritos. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoriteContactsBlock(
    contacts: List<ContactEntry>,
    showPhotos: Boolean,
    pal: Pal,
    haptic: (HapticKind) -> Unit,
    onOpen: (ContactEntry) -> Unit,
    onLongPress: (ContactEntry) -> Unit
) {
    if (contacts.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
        Text(
            text = "Pessoas",
            color = pal.accent,
            fontFamily = pal.timeFont,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(if (showPhotos) 14.dp else 8.dp)) {
            items(contacts, key = { "fc:${it.favKey}" }) { c ->
                if (showPhotos) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .pressSpringGesture()
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = { haptic(HapticKind.TICK); onOpen(c) },
                                onLongClick = { haptic(HapticKind.LONG_PRESS); onLongPress(c) }
                            )
                            .padding(vertical = 4.dp)
                    ) {
                        ContactAvatar(c, pal, 52.dp)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = c.name.substringBefore(' '),
                            color = pal.ink,
                            fontFamily = pal.primaryFont,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .pressSpringGesture()
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .combinedClickable(
                                onClick = { haptic(HapticKind.TICK); onOpen(c) },
                                onLongClick = { haptic(HapticKind.LONG_PRESS); onLongPress(c) }
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(c.name, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 13.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Menu da pessoa (segurar): cada número para ligar, WhatsApp e favoritar/remover. */
@Composable
fun ContactActionsDialog(
    contact: ContactEntry,
    isFavorite: Boolean,
    pal: Pal,
    onDismiss: () -> Unit,
    isInDock: Boolean = false,
    onToggleDock: () -> Unit = {},
    onDial: (String) -> Unit,
    onWhatsApp: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val phones = contact.phones.ifEmpty { listOf(contact.phone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1B1E),
        titleContentColor = pal.ink,
        textContentColor = pal.muted,
        icon = { ContactAvatar(contact, pal, 56.dp) },
        title = { Text(contact.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (contact.hasWhatsApp) {
                    TextButton(onClick = { onWhatsApp(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text("WhatsApp", color = pal.accent, fontWeight = FontWeight.Medium)
                    }
                }
                phones.forEach { ph ->
                    TextButton(onClick = { onDial(ph); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = pal.ink, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ligar $ph", color = pal.ink, fontFamily = pal.timeFont, fontSize = 13.sp)
                    }
                }
                TextButton(onClick = { onToggleDock(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isInDock) "Tirar do rodapé da home" else "Pôr no rodapé da home", color = pal.muted)
                }
                TextButton(onClick = { onToggleFavorite(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = pal.muted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isFavorite) "Remover dos favoritos" else "Favoritar", color = pal.muted)
                }
            }
        },
        confirmButton = {}
    )
}
