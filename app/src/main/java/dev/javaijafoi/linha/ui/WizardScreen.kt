package dev.javaijafoi.linha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.Accent
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.Bg
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.CalendarAccount
import dev.javaijafoi.linha.data.FavMode
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.normalizeSearchText
import dev.javaijafoi.linha.data.restrictedSettingsHint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WizardScreen(
    settings: LauncherSettings,
    initialStep: Int = 0,
    apps: List<AppEntry>,
    calendars: List<CalendarAccount>,
    previewEvents: List<CalEvent>,
    nowMs: Long,
    hasCalendarPerm: Boolean,
    hasLocationPerm: Boolean,
    hasNotifAccess: Boolean,
    hasContactsPerm: Boolean,
    isDefaultHome: Boolean,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onRequestCalendarPerm: () -> Unit,
    onRequestLocationPerm: () -> Unit,
    onRequestContactsPerm: () -> Unit,
    onLeaveDefaultHome: () -> Unit,
    onOpenNotifSettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenOutlook: () -> Unit,
    onAddIcsFeed: (String, String) -> Unit,
    onRemoveIcsFeed: (Long) -> Unit,
    onFinish: () -> Unit
) {
    val pal = paletteFor(settings).forDarkUi()
    val restrictedHint = remember { restrictedSettingsHint() }
    var step by remember { mutableIntStateOf(initialStep.coerceIn(0, WIZARD_LAST_STEP)) }
    var favQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Passo ${step + 1} de ${WIZARD_LAST_STEP + 1}",
                color = pal.accent,
                fontFamily = pal.timeFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            // No último passo "Pular" não faz sentido (o botão de baixo já termina).
            if (settings.wizardDone || step < WIZARD_LAST_STEP) Text(
                // Aberto de novo pelos Ajustes/gaveta: não é "pular", é fechar.
                text = if (settings.wizardDone) "Fechar" else "Pular",
                color = pal.muted,
                fontFamily = pal.primaryFont,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onFinish() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        // Progress bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(WIZARD_LAST_STEP + 1) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx <= step) pal.accent else pal.line)
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Box(modifier = Modifier.weight(1f)) {
            when (step) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "Deixe o Linha com a sua cara",
                            color = pal.ink,
                            fontFamily = pal.primaryFont,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Escolha a cor do destaque “agora” e o fundo da home. Ícones (originais, de uma cor, desenhos do Linha ou pacotes de ícones) ficam em Ajustes > Personalização. Dá para mudar tudo depois.",
                            color = pal.muted,
                            fontFamily = pal.primaryFont,
                            fontSize = 14.sp
                        )

                        // Compact preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                                .background(pal.backgroundBrush)
                                .padding(16.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("15:52", color = pal.ink, fontSize = 30.sp, fontWeight = FontWeight.Medium)
                                    Text("ter, 1 dez\n27° nublado", color = pal.muted, fontSize = 12.sp)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("agora", color = pal.accent, fontFamily = pal.timeFont, fontSize = 11.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.weight(1f).height(1.dp).background(pal.accent.copy(alpha = 0.45f)))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("16:30  Reunião", color = pal.ink, fontSize = 13.sp)
                            }
                        }

                        Text("Cor de destaque", color = pal.muted, fontSize = 13.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Accent.entries.forEach { acc ->
                                val selected = settings.accent == acc
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) pal.ink else pal.cardBg)
                                        .border(1.dp, if (selected) pal.ink else pal.line, RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings { it.copy(accent = acc) } }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(acc.hex))
                                            .border(1.dp, Color.Black.copy(alpha = 0.3f), CircleShape)
                                    )
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = acc.label,
                                        color = if (selected) Color.Black else pal.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Text("Fundo", color = pal.muted, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Bg.entries.forEach { bg ->
                                val selected = settings.bg == bg
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) pal.ink else pal.cardBg)
                                        .border(1.dp, if (selected) pal.ink else pal.line, RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings { it.copy(bg = bg) } }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = bg.label,
                                        color = if (selected) Color.Black else pal.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val q = normalizeSearchText(favQuery)
                    val filtered = remember(apps, q) {
                        if (q.isEmpty()) apps else apps.filter { it.normalizedLabel.contains(q) }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "Escolha seus apps favoritos",
                            color = pal.ink,
                            fontFamily = pal.primaryFont,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Eles ficam na aba Favoritos da gaveta (${settings.favoritePackages.size} selecionados).",
                            color = pal.muted,
                            fontSize = 13.5.sp
                        )
                        Spacer(Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.muted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (favQuery.isEmpty()) {
                                    Text("Filtrar apps...", color = pal.dim, fontSize = 14.sp)
                                }
                                BasicTextField(
                                    value = favQuery,
                                    onValueChange = { favQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = pal.ink, fontSize = 14.sp, fontFamily = pal.primaryFont),
                                    cursorBrush = SolidColor(pal.accent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(filtered, key = { it.packageName }) { app ->
                                val isFav = app.packageName in settings.favoritePackages
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onUpdateSettings { cur ->
                                                val next = if (isFav) {
                                                    cur.favoritePackages - app.packageName
                                                } else {
                                                    cur.favoritePackages + app.packageName
                                                }
                                                cur.copy(favoritePackages = next)
                                            }
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isFav) pal.accent else Color.Transparent)
                                            .border(1.dp, if (isFav) pal.accent else pal.line, RoundedCornerShape(6.dp))
                                    ) {
                                        if (isFav) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = app.label,
                                        color = pal.ink,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> WizardDockStep(settings, apps, pal, onUpdateSettings)

                3 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = "Qual agenda mostrar?",
                                color = pal.ink,
                                fontFamily = pal.primaryFont,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Marque apenas as agendas que devem aparecer na sua linha do tempo.",
                                color = pal.muted,
                                fontSize = 14.sp
                            )
                        }

                        if (!hasCalendarPerm) {
                            item {
                                WizardActionCard(
                                    title = "Permitir leitura da agenda",
                                    subtitle = "O Linha lê seus compromissos localmente e nunca envia para fora.",
                                    buttonLabel = "Permitir agenda",
                                    pal = pal,
                                    onClick = onRequestCalendarPerm
                                )
                            }
                        }

                        if (calendars.isEmpty()) {
                            if (hasCalendarPerm) {
                                item {
                                    Text(
                                        text = "Nenhuma agenda encontrada neste aparelho ainda.",
                                        color = pal.muted,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        } else {
                            item {
                                CalendarPickerSection(
                                    calendars = calendars,
                                    previewEvents = previewEvents,
                                    selectedIds = settings.selectedCalendarIds,
                                    filterConfigured = settings.calendarFilterConfigured,
                                    pal = pal,
                                    nowMs = nowMs,
                                    onToggleCalendar = { cal ->
                                        onUpdateSettings { cur ->
                                            val base = if (cur.calendarFilterConfigured) {
                                                cur.selectedCalendarIds
                                            } else {
                                                calendars.filter { it.visible }.map { it.id }.toSet()
                                            }
                                            val next = if (cal.id in base) base - cal.id else base + cal.id
                                            cur.copy(
                                                selectedCalendarIds = next,
                                                calendarFilterConfigured = true
                                            )
                                        }
                                    },
                                    onSelectIds = { ids ->
                                        onUpdateSettings { cur ->
                                            cur.copy(
                                                selectedCalendarIds = ids,
                                                calendarFilterConfigured = true
                                            )
                                        }
                                    },
                                    scrollable = false
                                )
                            }
                        }

                        item {
                            MicrosoftCalendarSection(
                                feeds = settings.icsFeeds,
                                pal = pal,
                                onOpenOutlook = onOpenOutlook,
                                onAddFeed = onAddIcsFeed,
                                onRemoveFeed = onRemoveIcsFeed
                            )
                        }
                    }
                }

                4 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Text(
                                text = "Notificações, pessoas e clima",
                                color = pal.ink,
                                fontFamily = pal.primaryFont,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tudo é lido só no aparelho. Cada permissão é opcional: sem ela, aquela parte some da home.",
                                color = pal.muted,
                                fontSize = 14.sp
                            )
                        }
                        item {
                            WizardActionCard(
                                title = if (hasNotifAccess) "Notificações ativadas" else "Acesso às notificações",
                                subtitle = if (hasNotifAccess) {
                                    "Tudo certo — suas notificações vão aparecer acima do “agora”."
                                } else {
                                    "Necessário para mostrar e responder mensagens direto na linha do tempo."
                                },
                                buttonLabel = if (hasNotifAccess) "Configurações de notificação" else "Ativar notificações",
                                pal = pal,
                                active = hasNotifAccess,
                                onClick = onOpenNotifSettings
                            )
                        }
                        if (!hasNotifAccess) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(pal.accent.copy(alpha = 0.1f))
                                        .border(1.dp, pal.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                        .padding(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = pal.accent, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Se o Android bloquear", color = pal.accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }
                                        Text(
                                            text = restrictedHint,
                                            color = pal.ink,
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(pal.accent)
                                                .clickable { onOpenAppDetails() }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text("Abrir Info do App", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            WizardActionCard(
                                title = if (hasContactsPerm) "Contatos ativos" else "Pessoas",
                                subtitle = if (hasContactsPerm) {
                                    "Pessoas aparecem na busca da gaveta (com Ligar e WhatsApp) e podem ir para o rodapé da home."
                                } else {
                                    "Opcional: achar pessoas na busca da gaveta e fixar quem você mais fala no rodapé da home."
                                },
                                buttonLabel = if (hasContactsPerm) "Permitida" else "Permitir contatos",
                                pal = pal,
                                active = hasContactsPerm,
                                onClick = onRequestContactsPerm
                            )
                        }
                        item {
                            WizardActionCard(
                                title = if (hasLocationPerm) "Localização aproximada ativa" else "Clima na sua região",
                                subtitle = if (hasLocationPerm) {
                                    "Clima atualizado via Open-Meteo usando localização aproximada."
                                } else {
                                    "Opcional — sem ela, o Linha usa São Paulo como padrão."
                                },
                                buttonLabel = if (hasLocationPerm) "Permitida" else "Permitir localização",
                                pal = pal,
                                active = hasLocationPerm,
                                onClick = onRequestLocationPerm
                            )
                        }
                    }
                }

                5 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            Text(
                                text = "Tudo pronto!",
                                color = pal.ink,
                                fontFamily = pal.primaryFont,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Para começar:",
                                color = pal.muted,
                                fontSize = 14.sp
                            )
                        }
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.cardBg)
                                    .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                                    .padding(14.dp)
                            ) {
                                WIZARD_TIPS.forEach { tip ->
                                    Text("• $tip", color = pal.ink, fontSize = 13.5.sp, lineHeight = 19.sp)
                                }
                            }
                        }
                        item {
                            WizardActionCard(
                                title = if (isDefaultHome) "O Linha é a sua tela inicial" else "Usar como tela inicial",
                                subtitle = if (isDefaultHome) {
                                    "O botão/gesto de início já abre o Linha."
                                } else {
                                    "Faz o botão de início abrir o Linha."
                                },
                                buttonLabel = if (isDefaultHome) "Ativo" else "Usar o Linha como início",
                                pal = pal,
                                active = isDefaultHome,
                                onClick = onOpenHomeSettings
                            )
                        }
                        item {
                            WizardActionCard(
                                title = "Quer voltar ao launcher de antes?",
                                subtitle = "Dá para voltar quando quiser, em Ajustes > Permissões e sistema.",
                                buttonLabel = "Escolher outro app de início",
                                pal = pal,
                                onClick = onLeaveDefaultHome
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { step -= 1 }
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text("Voltar", color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.accent)
                    .clickable {
                        if (step < WIZARD_LAST_STEP) step += 1 else onFinish()
                    }
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (step < WIZARD_LAST_STEP) "Continuar" else "Começar a usar",
                    color = Color.Black,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun WizardActionCard(
    title: String,
    subtitle: String,
    buttonLabel: String,
    pal: Pal,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(pal.cardBg)
            .border(1.dp, if (active) pal.accent.copy(alpha = 0.5f) else pal.line, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(title, color = pal.ink, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        Text(subtitle, color = pal.muted, fontSize = 13.sp, lineHeight = 18.sp)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) pal.line else pal.ink)
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = buttonLabel,
                color = if (active) pal.ink else Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Dicas do último passo do assistente (também testadas para não sumirem as novidades). */
/** Passo "Escolha seus apps favoritos" (o botão da aba Favoritos vazia abre direto nele). */
const val WIZARD_FAVORITES_STEP = 1

internal val WIZARD_TIPS = listOf(
    "Deslize para cima: gaveta de apps.",
    "Segure na home: Ajustes.",
    "Segure um app: fixar no rodapé ou trocar o ícone.",
    "O sofá no topo liga e desliga o modo fim de semana."
)

/** Último passo ("Tudo pronto!"); os passos vão de 0 até ele. */
const val WIZARD_LAST_STEP = 5

/** Passo do rodapé: escolher até 5 apps, ou ficar sem ícones de propósito. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardDockStep(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    pal: Pal,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val chosen = settings.dockItems.filter { it.startsWith("a:") }.map { it.drop(2) }
    val q = normalizeSearchText(query)
    val ordered = remember(apps, q, settings.favoritePackages) {
        val base = if (q.isEmpty()) apps else apps.filter { it.normalizedLabel.contains(q) }
        base.sortedBy { if (it.packageName in settings.favoritePackages) 0 else 1 }
    }
    val none = settings.favMode == FavMode.NENHUM
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "O que fica no rodapé",
            color = pal.ink,
            fontFamily = pal.primaryFont,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (none) "Sem ícones: a home fica só com a linha do tempo."
            else "Até 5 apps, sempre embaixo da home (${settings.dockItems.size} de 5).",
            color = pal.muted,
            fontSize = 13.5.sp
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FavMode.ICONES, FavMode.NOMES, FavMode.NENHUM).forEach { m ->
                val sel = settings.favMode == m
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (sel) pal.ink else pal.cardBg)
                        .border(1.dp, if (sel) pal.ink else Color(0xFF33333A), RoundedCornerShape(9.dp))
                        .clickable { onUpdateSettings { it.copy(favMode = m) } }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(m.label, color = if (sel) Color.Black else pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (!none) {
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Filtrar apps...", color = pal.dim, fontSize = 14.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = pal.ink, fontSize = 14.sp, fontFamily = pal.primaryFont),
                        cursorBrush = SolidColor(pal.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(ordered, key = { it.packageName }) { app ->
                    val idx = chosen.indexOf(app.packageName)
                    val on = idx >= 0
                    val full = !on && settings.dockItems.size >= 5
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !full) {
                                onUpdateSettings { cur ->
                                    val key = "a:" + app.packageName
                                    if (key in cur.dockItems) cur.copy(dockItems = cur.dockItems - key)
                                    else if (cur.dockItems.size >= 5) cur
                                    else cur.copy(dockItems = cur.dockItems + key)
                                }
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (on) pal.accent else Color.Transparent)
                                .border(1.dp, if (on) pal.accent else pal.line, CircleShape)
                        ) {
                            if (on) Text("${idx + 1}", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = app.label,
                            color = if (full) pal.dim else pal.ink,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
