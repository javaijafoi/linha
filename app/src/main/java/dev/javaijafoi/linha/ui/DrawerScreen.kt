package dev.javaijafoi.linha.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.ContactEntry
import dev.javaijafoi.linha.data.DrawerFormat
import dev.javaijafoi.linha.data.DrawerGestureAction
import dev.javaijafoi.linha.data.DrawerTab
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.Tema
import dev.javaijafoi.linha.data.normalizeSearchText
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    contacts: List<ContactEntry> = emptyList(),
    hasContactsPerm: Boolean = true,
    onRequestContactsPerm: () -> Unit = {},
    onDialContact: (String) -> Unit = {},
    onWhatsAppContact: (String) -> Unit = {},
    onToggleFavoriteContact: (String) -> Unit = {},
    onToggleDockItem: (String) -> Unit = {},
    onSetIconOverride: (String, String?) -> Unit = { _, _ -> },
    onLaunchApp: (AppEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenWizardFavorites: () -> Unit,
    onDrawerGesture: (DrawerGestureAction) -> Unit,
    onClose: () -> Unit
) {
    val pal = paletteFor(settings)
    val haptic = rememberHaptic(settings.hapticsEnabled)
    var query by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    var iconTarget by remember { mutableStateOf<AppEntry?>(null) }
    var contactTarget by remember { mutableStateOf<ContactEntry?>(null) }
    val favContacts = remember(contacts, settings.favoriteContacts) {
        val byKey = contacts.associateBy { it.favKey }
        settings.favoriteContacts.mapNotNull { byKey[it] }
    }
    val focusRequester = remember { FocusRequester() }
    val tabs = DrawerTab.entries
    val initialIdx = tabs.indexOf(settings.defaultDrawerTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    // Voltar fecha primeiro o menu/galeria aberto e limpa a busca; só depois sai da gaveta.
    androidx.activity.compose.BackHandler(
        enabled = actionTarget != null || iconTarget != null || contactTarget != null || query.isNotEmpty()
    ) {
        when {
            iconTarget != null -> iconTarget = null
            actionTarget != null -> actionTarget = null
            contactTarget != null -> contactTarget = null
            else -> query = ""
        }
    }

    LaunchedEffect(settings.openKeyboardOnDrawer) {
        if (settings.openKeyboardOnDrawer) {
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        }
    }

    val searchResults = remember(apps, query) {
        val q = normalizeSearchText(query)
        if (q.isEmpty()) emptyList()
        else {
            val prefix = apps.filter { it.normalizedLabel.startsWith(q) }
            val contains = apps.filter { !it.normalizedLabel.startsWith(q) && it.normalizedLabel.contains(q) }
            val pkg = apps.filter { !it.normalizedLabel.contains(q) && it.packageName.lowercase().contains(q) }
            prefix + contains + pkg
        }
    }

    val contactResults = remember(contacts, query) {
        val q = normalizeSearchText(query)
        if (q.isEmpty()) emptyList()
        else {
            val qDigits = q.filter { it.isDigit() }
            val prefix = contacts.filter { it.normalizedName.startsWith(q) }
            val contains = contacts.filter { !it.normalizedName.startsWith(q) && it.normalizedName.contains(q) }
            val byPhone = if (qDigits.length >= 2) {
                contacts.filter { !it.normalizedName.contains(q) && it.digits.contains(qDigits) }
            } else {
                emptyList()
            }
            (prefix + contains + byPhone).take(8)
        }
    }

    // Toque numa pessoa: WhatsApp se ela tiver, senão telefone.
    fun openContactPrimary(c: ContactEntry) {
        val wa = c.whatsappDigits
        if (wa != null) onWhatsAppContact(wa) else onDialContact(c.phone)
    }

    fun triggerDrawerAction(action: DrawerGestureAction) {
        if (action == DrawerGestureAction.BUSCA) {
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        } else {
            onDrawerGesture(action)
        }
    }

    val bodyHorizontalModifier = if (!settings.drawerSwipeSwitchesTabs) {
        Modifier.pointerInput(settings.drawerSwipeLeft, settings.drawerSwipeRight) {
            var dx = 0f
            detectHorizontalDragGestures(
                onDragStart = { dx = 0f },
                onHorizontalDrag = { _, dragAmount -> dx += dragAmount },
                onDragEnd = {
                    when {
                        dx < -110f -> triggerDrawerAction(settings.drawerSwipeLeft)
                        dx > 110f -> triggerDrawerAction(settings.drawerSwipeRight)
                    }
                }
            )
        }
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.backgroundBrush)
            .then(bodyHorizontalModifier)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        // Search bar (supports swipe down / left / right gestures)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(settings.drawerSwipeDown, settings.drawerSwipeLeft, settings.drawerSwipeRight) {
                    var dy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dy = 0f },
                        onVerticalDrag = { _, dragAmount -> dy += dragAmount },
                        onDragEnd = {
                            if (dy > 70f) triggerDrawerAction(settings.drawerSwipeDown)
                        }
                    )
                }
                .pointerInput(settings.drawerSwipeLeft, settings.drawerSwipeRight) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { _, dragAmount -> dx += dragAmount },
                        onDragEnd = {
                            when {
                                dx < -110f -> triggerDrawerAction(settings.drawerSwipeLeft)
                                dx > 110f -> triggerDrawerAction(settings.drawerSwipeRight)
                            }
                        }
                    )
                }
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Buscar app ou contato",
                        color = pal.dim,
                        fontFamily = pal.primaryFont,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = pal.ink, fontSize = 14.sp, fontFamily = pal.primaryFont),
                    cursorBrush = SolidColor(pal.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        // Enter abre o primeiro resultado: app cujo nome começa com o texto,
                        // senão a primeira pessoa, senão o primeiro app.
                        val q = normalizeSearchText(query)
                        val app = searchResults.firstOrNull()
                        val person = contactResults.firstOrNull()
                        when {
                            app != null && app.normalizedLabel.startsWith(q) -> onLaunchApp(app)
                            person != null -> openContactPrimary(person)
                            app != null -> onLaunchApp(app)
                        }
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Limpar",
                    tint = pal.muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { query = "" }
                )
            } else {
                Text(
                    text = "Fechar",
                    color = pal.dim,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onClose() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (query.isNotBlank()) {
            if (searchResults.isEmpty() && contactResults.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Nenhum app ou contato encontrado.", color = pal.muted, fontSize = 14.sp)
                        if (!hasContactsPerm) {
                            Box(
                                modifier = Modifier
                                    .pressSpringGesture()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                    .clickable { onRequestContactsPerm() }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text("Permitir buscar contatos", color = pal.accent, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (contactResults.isNotEmpty()) {
                        item(key = "hdr:contacts") {
                            Text(
                                text = "Contatos",
                                color = pal.accent,
                                fontFamily = pal.timeFont,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                            )
                        }
                        items(contactResults, key = { "c:${it.id}" }) { contact ->
                            ContactResultRow(
                                contact = contact,
                                pal = pal,
                                haptic = haptic,
                                isFavorite = contact.favKey in settings.favoriteContacts,
                                onDial = { onDialContact(contact.phone) },
                                onWhatsApp = { onWhatsAppContact(contact.whatsappDigits ?: contact.digits) },
                                onClick = {
                                    haptic(HapticKind.CONFIRM)
                                    openContactPrimary(contact)
                                },
                                onLongClick = {
                                    haptic(HapticKind.LONG_PRESS)
                                    contactTarget = contact
                                }
                            )
                        }
                    }
                    if (!hasContactsPerm && query.length >= 2) {
                        item(key = "perm:contacts") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .pressSpringGesture()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                    .clickable { onRequestContactsPerm() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text("Ativar busca de contatos na gaveta", color = pal.muted, fontSize = 12.sp)
                            }
                        }
                    }
                    if (searchResults.isNotEmpty()) {
                        if (contactResults.isNotEmpty()) {
                            item(key = "hdr:apps") {
                                Text(
                                    text = "Apps",
                                    color = pal.dim,
                                    fontFamily = pal.timeFont,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                )
                            }
                        }
                        items(searchResults, key = { it.packageName }) { app ->
                            AppRowItem(
                                app = app,
                                format = if (settings.drawerFormat == DrawerFormat.GRADE) DrawerFormat.LISTA_ICONES else settings.drawerFormat,
                                subtitle = null,
                                pal = pal,
                                onClick = { onLaunchApp(app) },
                                onLongClick = {
                                    haptic(HapticKind.LONG_PRESS)
                                    actionTarget = app
                                }
                            )
                        }
                    }
                }
            }
        } else {
            // Tabs row with live sliding indicator
            val tabBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
            val density = LocalDensity.current
            val boxed = pal.tema == Tema.CABINE || pal.tema == Tema.RECREIO
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (pal.tema == Tema.CABINE) 0.dp else if (boxed) 6.dp else 16.dp)
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        val active = pagerState.currentPage == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    tabBounds[idx] = coords.positionInParent().x to coords.size.width.toFloat()
                                }
                                .then(
                                    when (pal.tema) {
                                        // Cabine: teclas retas lado a lado; a ativa acende em âmbar.
                                        Tema.CABINE -> Modifier.weight(1f)
                                            .background(if (active) pal.accent else Color.Transparent)
                                            .border(1.dp, if (active) pal.accent else pal.line)
                                        // Recreio: pílulas; a ativa fica amarela.
                                        Tema.RECREIO -> Modifier.clip(RoundedCornerShape(50))
                                            .background(if (active) pal.accent else pal.surface)
                                        else -> Modifier
                                    }
                                )
                                .clickable {
                                    haptic(HapticKind.TICK)
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                                .padding(vertical = if (boxed) 10.dp else 6.dp, horizontal = if (pal.tema == Tema.RECREIO) 11.dp else 0.dp)
                        ) {
                            Text(
                                text = pal.t(tab.label),
                                color = if (active) (if (pal.tema == Tema.GRADE) pal.accent else if (boxed) pal.onAccent else pal.ink) else pal.muted,
                                maxLines = 1,
                                fontFamily = pal.primaryFont,
                                fontSize = if (pal.tema == Tema.PAPEL || pal.tema == Tema.GRADE) 14.5.sp else 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                val cur = pagerState.currentPage
                val frac = pagerState.currentPageOffsetFraction
                val curBox = tabBounds[cur]
                if (curBox != null && !boxed) {
                    val adjIdx = if (frac >= 0f) (cur + 1).coerceAtMost(tabs.lastIndex) else (cur - 1).coerceAtLeast(0)
                    val adjBox = tabBounds[adjIdx] ?: curBox
                    val t = abs(frac).coerceIn(0f, 1f)
                    val xPx = curBox.first + (adjBox.first - curBox.first) * t
                    val wPx = curBox.second + (adjBox.second - curBox.second) * t
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(xPx.roundToInt(), 0) }
                                .width(with(density) { wPx.toDp() })
                                .height(2.dp)
                                .background(pal.accent)
                        )
                    }
                }
                if (!boxed) Box(modifier = Modifier.fillMaxWidth().height(if (pal.tema == Tema.PAPEL) 1.dp else 1.dp).background(if (pal.tema == Tema.PAPEL) pal.ink else pal.line))
            }

            Spacer(Modifier.height(if (boxed) 10.dp else 6.dp))

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = settings.drawerSwipeSwitchesTabs,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                when (tabs[page]) {
                    DrawerTab.FAV -> {
                        val byPkg = remember(apps) { apps.associateBy { it.packageName } }
                        val favApps = remember(settings.favoritePackages, byPkg) {
                            settings.favoritePackages.mapNotNull { byPkg[it] }
                        }
                        if (favApps.isEmpty() && favContacts.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Nenhum favorito escolhido ainda.",
                                        color = pal.muted,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Segure qualquer app nas outras abas para favoritar ou toque abaixo. Para pessoas, busque o nome e segure o contato.",
                                        color = pal.dim,
                                        fontSize = 12.5.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pal.accent)
                                            .clickable { onOpenWizardFavorites() }
                                            .padding(horizontal = 14.dp, vertical = 9.dp)
                                    ) {
                                        Text("Escolher favoritos", color = pal.onAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                FavoriteContactsBlock(
                                    contacts = favContacts,
                                    showPhotos = settings.drawerFormat != DrawerFormat.LISTA,
                                    pal = pal,
                                    haptic = haptic,
                                    onOpen = { openContactPrimary(it) },
                                    onLongPress = { contactTarget = it }
                                )
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    AppCollection(
                                        apps = favApps,
                                        format = settings.drawerFormat,
                                        subtitleFor = { null },
                                        showAlphaIndex = false,
                                        pal = pal,
                                        haptic = haptic,
                                        onLaunchApp = onLaunchApp,
                                        onLongClick = {
                                            haptic(HapticKind.LONG_PRESS)
                                            actionTarget = it
                                        }
                                    )
                                }
                            }
                        }
                    }

                    DrawerTab.TOP -> {
                        val topApps = remember(apps) {
                            apps.filter { it.openCount > 0 }.sortedByDescending { it.openCount }
                                .ifEmpty { apps.take(12) }
                        }
                        AppCollection(
                            apps = topApps,
                            format = settings.drawerFormat,
                            subtitleFor = { app ->
                                if (app.openCount > 0) "${app.openCount} ${if (app.openCount == 1) "abertura" else "aberturas"}" else null
                            },
                            showAlphaIndex = false,
                            pal = pal,
                            haptic = haptic,
                            onLaunchApp = onLaunchApp,
                            onLongClick = {
                                haptic(HapticKind.LONG_PRESS)
                                actionTarget = it
                            }
                        )
                    }

                    DrawerTab.NEW -> {
                        val recentApps = remember(apps) {
                            apps.sortedByDescending { it.installTimeMs }.take(24)
                        }
                        val nowMs = System.currentTimeMillis()
                        AppCollection(
                            apps = recentApps,
                            format = settings.drawerFormat,
                            subtitleFor = { app ->
                                if (app.installTimeMs > 0L) formatInstallAge(nowMs, app.installTimeMs) else null
                            },
                            showAlphaIndex = false,
                            pal = pal,
                            haptic = haptic,
                            onLaunchApp = onLaunchApp,
                            onLongClick = {
                                haptic(HapticKind.LONG_PRESS)
                                actionTarget = it
                            }
                        )
                    }

                    DrawerTab.ALL -> {
                        AppCollection(
                            apps = apps,
                            format = settings.drawerFormat,
                            subtitleFor = { null },
                            showAlphaIndex = true,
                            pal = pal,
                            haptic = haptic,
                            onLaunchApp = onLaunchApp,
                            onLongClick = {
                                haptic(HapticKind.LONG_PRESS)
                                actionTarget = it
                            }
                        )
                    }
                }
            }
        }
    }

    contactTarget?.let { c ->
        ContactActionsDialog(
            contact = c,
            isFavorite = c.favKey in settings.favoriteContacts,
            isInDock = "c:${c.favKey}" in settings.dockItems,
            onToggleDock = {
                haptic(HapticKind.CONFIRM)
                onToggleDockItem("c:${c.favKey}")
            },
            pal = pal,
            onDismiss = { contactTarget = null },
            onDial = { phone -> onDialContact(phone) },
            onWhatsApp = { onWhatsAppContact(c.whatsappDigits ?: c.digits) },
            onToggleFavorite = {
                haptic(HapticKind.CONFIRM)
                onToggleFavoriteContact(c.favKey)
            }
        )
    }

    actionTarget?.let { target ->
        val isFav = target.packageName in settings.favoritePackages
        val inDock = "a:${target.packageName}" in settings.dockItems
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = pal.sheet,
            titleContentColor = pal.ink,
            textContentColor = pal.muted,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(target, pal, 36.dp, RoundedCornerShape(10.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(target.label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(target.packageName, fontSize = 11.sp, color = pal.dim)
                    }
                }
            },
            text = {
                // Todas as ações numa coluna só, para nenhuma ficar escondida na borda do diálogo.
                Column {
                    @Composable
                    fun action(label: String, color: Color, onClick: () -> Unit) {
                        Text(
                            text = label,
                            color = color,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onClick)
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                    action(if (isFav) "Remover dos favoritos" else "Adicionar aos favoritos", pal.accent) {
                        haptic(HapticKind.CONFIRM)
                        onToggleFavorite(target.packageName)
                        actionTarget = null
                    }
                    action(if (inDock) "Tirar do rodapé" else "Fixar no rodapé", pal.ink) {
                        haptic(HapticKind.CONFIRM)
                        onToggleDockItem("a:${target.packageName}")
                        actionTarget = null
                    }
                    action("Trocar ícone", pal.ink) {
                        iconTarget = target
                        actionTarget = null
                    }
                    action("Informações do app (desinstalar, permissões)", pal.ink) {
                        onOpenAppInfo(target.packageName)
                        actionTarget = null
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Fechar", color = pal.muted) }
            }
        )
    }

    iconTarget?.let { target ->
        IconPickerDialog(
            app = target,
            settings = settings,
            pal = pal,
            onPick = { choice ->
                haptic(HapticKind.CONFIRM)
                onSetIconOverride(target.packageName, choice)
                iconTarget = null
            },
            onDismiss = { iconTarget = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactResultRow(
    contact: ContactEntry,
    pal: Pal,
    haptic: (HapticKind) -> Unit,
    isFavorite: Boolean,
    onDial: () -> Unit,
    onWhatsApp: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 7.dp)
    ) {
        ContactAvatar(contact, pal, 34.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isFavorite) "${contact.name} ★" else contact.name,
                color = pal.ink,
                fontFamily = pal.primaryFont,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (contact.phones.size > 1) "${contact.phone} · +${contact.phones.size - 1}" else contact.phone,
                color = pal.muted,
                fontFamily = pal.timeFont,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .pressSpringGesture()
                .clip(RoundedCornerShape(8.dp))
                .background(pal.surface)
                .border(1.dp, pal.line, RoundedCornerShape(8.dp))
                .clickable {
                    haptic(HapticKind.CONFIRM)
                    onDial()
                }
                .padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Rounded.Call, contentDescription = "Ligar", tint = pal.ink, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text("Ligar", color = pal.ink, fontSize = 11.5.sp)
        }
        if (contact.hasWhatsApp) {
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .pressSpringGesture()
                .clip(RoundedCornerShape(8.dp))
                .background(pal.surface)
                .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .clickable {
                    haptic(HapticKind.CONFIRM)
                    onWhatsApp()
                }
                .padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Text("WhatsApp", color = pal.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        }
        }
    }
}

@Composable
private fun AppCollection(
    apps: List<AppEntry>,
    format: DrawerFormat,
    subtitleFor: (AppEntry) -> String?,
    showAlphaIndex: Boolean,
    pal: Pal,
    haptic: (HapticKind) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongClick: (AppEntry) -> Unit
) {
    if (format == DrawerFormat.GRADE) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(apps, key = { it.packageName }) { app ->
                AppGridItem(
                    app = app,
                    pal = pal,
                    onClick = { onLaunchApp(app) },
                    onLongClick = { onLongClick(app) }
                )
            }
        }
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val grouped = remember(apps, showAlphaIndex) {
        if (!showAlphaIndex) emptyList()
        else {
            val out = mutableListOf<Pair<String, List<AppEntry>>>()
            val map = linkedMapOf<String, MutableList<AppEntry>>()
            for (app in apps) {
                val ch = app.normalizedLabel.firstOrNull()?.uppercaseChar()?.let {
                    if (it in 'A'..'Z') it.toString() else "#"
                } ?: "#"
                map.getOrPut(ch) { mutableListOf() }.add(app)
            }
            map.forEach { (k, v) -> out += k to v }
            out
        }
    }

    val letterIndexMap = remember(grouped) {
        val m = mutableMapOf<String, Int>()
        var idx = 0
        for ((letter, groupApps) in grouped) {
            m[letter] = idx
            idx += 1 + groupApps.size
        }
        m
    }

    var dragY by remember { mutableStateOf<Float?>(null) }
    var railHeightPx by remember { mutableIntStateOf(0) }

    val fracIdx = if (dragY != null && railHeightPx > 0 && grouped.size > 1) {
        ((dragY!! / railHeightPx.toFloat()).coerceIn(0f, 1f)) * (grouped.size - 1)
    } else if (dragY != null && grouped.isNotEmpty()) {
        0f
    } else {
        null
    }
    val activeIdx = fracIdx?.roundToInt()?.coerceIn(0, (grouped.size - 1).coerceAtLeast(0))
    val activeLetter = activeIdx?.let { grouped.getOrNull(it)?.first }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(end = if (showAlphaIndex) 28.dp else 0.dp)
        ) {
            if (showAlphaIndex) {
                grouped.forEach { (letter, groupApps) ->
                    item(key = "hdr:$letter") {
                        when (pal.tema) {
                            // Papel: capitular grande em vermelho, com fio fino, como índice de jornal.
                            Tema.PAPEL -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) {
                                Text(letter, color = pal.accent, fontFamily = pal.primaryFont, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.width(10.dp))
                                Box(Modifier.weight(1f).height(1.dp).background(pal.line))
                            }
                            Tema.CABINE -> Text(
                                "── $letter ──", color = pal.muted, fontFamily = pal.timeFont, fontSize = 11.sp,
                                letterSpacing = 1.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                            )
                            Tema.RECREIO -> Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).size(30.dp).clip(CircleShape).background(pal.accent)
                            ) { Text(letter, color = pal.onAccent, fontFamily = pal.primaryFont, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                            // Grade: letra em preto pesado, grande, sem enfeite.
                            Tema.GRADE -> Text(
                                letter, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 34.sp, lineHeight = 36.sp,
                                fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp, bottom = 2.dp)
                            )
                            else -> Text(
                                text = letter,
                                color = pal.accent,
                                fontFamily = pal.timeFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                            )
                        }
                    }
                    items(groupApps, key = { it.packageName }) { app ->
                        AppRowItem(
                            app = app,
                            format = format,
                            subtitle = subtitleFor(app),
                            pal = pal,
                            onClick = { onLaunchApp(app) },
                            onLongClick = { onLongClick(app) }
                        )
                    }
                }
            } else {
                items(apps, key = { it.packageName }) { app ->
                    AppRowItem(
                        app = app,
                        format = format,
                        subtitle = subtitleFor(app),
                        pal = pal,
                        onClick = { onLaunchApp(app) },
                        onLongClick = { onLongClick(app) }
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }

        if (showAlphaIndex && grouped.isNotEmpty()) {
            if (dragY != null && activeLetter != null && railHeightPx > 0) {
                val bubbleSizePx = with(density) { 46.dp.toPx() }
                val yOffsetPx = (dragY!! - bubbleSizePx / 2f)
                    .coerceIn(0f, (railHeightPx - bubbleSizePx).coerceAtLeast(0f))
                    .roundToInt()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(-with(density) { 46.dp.roundToPx() }, yOffsetPx) }
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(pal.surface)
                        .border(1.dp, pal.accent, CircleShape)
                ) {
                    Text(
                        text = activeLetter,
                        color = pal.accent,
                        fontFamily = pal.primaryFont,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(26.dp)
                    .padding(vertical = 8.dp)
                    .onSizeChanged { railHeightPx = it.height }
                    .pointerInput(grouped) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var lastLetter = ""
                            fun updateDrag(posY: Float) {
                                dragY = posY
                                val h = railHeightPx.toFloat().coerceAtLeast(1f)
                                val idx = if (grouped.size > 1) {
                                    ((posY / h).coerceIn(0f, 1f) * (grouped.size - 1)).roundToInt()
                                } else 0
                                val l = grouped.getOrNull(idx.coerceIn(0, grouped.lastIndex))?.first ?: return
                                if (l != lastLetter) {
                                    lastLetter = l
                                    haptic(HapticKind.TICK)
                                    val targetIdx = letterIndexMap[l] ?: return
                                    scope.launch { listState.scrollToItem(targetIdx) }
                                }
                            }
                            updateDrag(down.position.y)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    dragY = null
                                    break
                                }
                                ch.consume()
                                updateDrag(ch.position.y)
                            }
                        }
                    },
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                grouped.forEachIndexed { idx, (letter, _) ->
                    val targetScale: Float
                    val targetTxPx: Float
                    val isActiveLetter = activeIdx == idx
                    if (fracIdx != null) {
                        val dist = abs(idx - fracIdx)
                        val t = (1f - dist / 2.6f).coerceIn(0f, 1f)
                        val eased = t * t * (3f - 2f * t)
                        targetScale = 1f + eased * 0.85f
                        targetTxPx = with(density) { (-eased * 20f).dp.toPx() }
                    } else {
                        targetScale = 1f
                        targetTxPx = 0f
                    }
                    val animScale by animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                        label = "alphaScale"
                    )
                    val animTx by animateFloatAsState(
                        targetValue = targetTxPx,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                        label = "alphaTx"
                    )

                    Text(
                        text = letter,
                        color = when {
                            isActiveLetter -> pal.accent
                            fracIdx != null && targetScale > 1.25f -> pal.ink
                            else -> pal.dim
                        },
                        fontSize = 10.sp,
                        fontWeight = if (isActiveLetter) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = animScale
                                scaleY = animScale
                                translationX = animTx
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRowItem(
    app: AppEntry,
    format: DrawerFormat,
    subtitle: String?,
    pal: Pal,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringGesture()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        if (format == DrawerFormat.LISTA_ICONES) {
            AppAvatar(app, 32, RoundedCornerShape(9.dp), pal)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            val lista = format == DrawerFormat.LISTA
            Text(
                text = pal.t(app.label),
                color = pal.ink,
                fontFamily = pal.primaryFont,
                fontSize = when {
                    pal.tema == Tema.GRADE && lista -> 28.sp
                    pal.tema == Tema.PAPEL && lista -> 20.sp
                    pal.tema == Tema.CABINE -> 15.sp
                    lista -> 18.sp
                    else -> 16.sp
                },
                fontWeight = when {
                    pal.tema == Tema.GRADE -> FontWeight.Bold
                    pal.tema == Tema.CABINE || pal.tema == Tema.RECREIO -> FontWeight.Medium
                    pal.tema == Tema.PAPEL -> FontWeight.Normal
                    lista -> FontWeight.Light
                    else -> FontWeight.Normal
                },
                letterSpacing = if (pal.tema == Tema.GRADE && lista) (-0.8).sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = pal.muted,
                    fontFamily = pal.primaryFont,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridItem(
    app: AppEntry,
    pal: Pal,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .pressSpringGesture()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        val recreio = pal.tema == Tema.RECREIO
        AppAvatar(app, if (recreio) 54 else 44, if (recreio) RoundedCornerShape(18.dp) else CircleShape, pal)
        Spacer(Modifier.height(6.dp))
        Text(
            text = pal.t(app.label),
            color = if (recreio) pal.ink else pal.muted,
            fontFamily = pal.primaryFont,
            fontSize = if (recreio) 12.5.sp else 11.sp,
            fontWeight = if (recreio) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AppAvatar(
    app: AppEntry,
    sizeDp: Int,
    shape: androidx.compose.ui.graphics.Shape,
    pal: Pal
) {
    AppIcon(app, pal, sizeDp.dp, shape)
}

private fun formatInstallAge(nowMs: Long, installMs: Long): String {
    val days = ((nowMs - installMs) / 86_400_000L).coerceAtLeast(0)
    return when {
        days == 0L -> "instalado hoje"
        days == 1L -> "instalado ontem"
        days < 7L -> "há $days dias"
        else -> "há ${days / 7} sem"
    }
}
