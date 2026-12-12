package dev.javaijafoi.linha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.News
import kotlin.math.abs

@Composable
fun NewsScreen(
    settings: LauncherSettings,
    news: List<News>,
    loading: Boolean,
    lastUpdatedMs: Long?,
    onOpenUrl: (String) -> Unit,
    onRefresh: () -> Unit,
    onBackHome: () -> Unit
) {
    val pal = paletteFor(settings).forDarkUi()
    val nowMs = System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.backgroundBrush)
            .pointerInput(Unit) {
                var totalDx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDx = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDx += dragAmount },
                    onDragEnd = {
                        if (totalDx < -110f && abs(totalDx) > 80f) {
                            onBackHome()
                        }
                    }
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Notícias",
                    color = pal.ink,
                    fontFamily = pal.primaryFont,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium
                )
                val updatedTxt = lastUpdatedMs?.let { "atualizado ${formatHHmm(it)}" } ?: "toque para atualizar"
                Text(
                    text = updatedTxt,
                    color = pal.muted,
                    fontFamily = pal.timeFont,
                    fontSize = 11.5.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.cardBg)
                        .clickable { onRefresh() }
                        .padding(8.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Atualizar", tint = pal.ink, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "Home",
                    color = pal.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onBackHome() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (news.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (loading) "Carregando notícias..." else "Sem notícias no momento.\nVerifique sua conexão ou toque em atualizar.",
                    color = pal.muted,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(news, key = { "${it.sourceId}:${it.link}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenUrl(item.link) }
                            .padding(vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(pal.accent.copy(alpha = 0.8f))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = relativeAge(nowMs, item.publishedMs),
                                color = pal.muted,
                                fontFamily = pal.timeFont,
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.title,
                                color = pal.ink,
                                fontFamily = pal.primaryFont,
                                fontSize = 14.5.sp,
                                lineHeight = 19.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.sourceName,
                                color = pal.dim,
                                fontFamily = pal.primaryFont,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "fontes configuráveis nos Ajustes · deslize para a esquerda para voltar",
            color = pal.dim,
            fontSize = 11.sp
        )
    }
}

private fun relativeAge(nowMs: Long, publishedMs: Long): String {
    val diffMin = ((nowMs - publishedMs) / 60_000L).coerceAtLeast(1)
    return when {
        diffMin < 60 -> "há $diffMin min"
        diffMin < 24 * 60 -> "há ${diffMin / 60} h"
        else -> "há ${diffMin / (24 * 60)} d"
    }
}
