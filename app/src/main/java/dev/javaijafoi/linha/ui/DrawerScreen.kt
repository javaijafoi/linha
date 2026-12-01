package dev.javaijafoi.linha.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.DrawerFormat
import dev.javaijafoi.linha.data.DrawerGestureAction
import dev.javaijafoi.linha.data.DrawerTab
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.normalizeSearchText
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    onLaunchApp: (AppEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenWizardFavorites: () -> Unit,
    onDrawerGesture: (DrawerGestureAction) -> Unit,
    onClose: () -> Unit
) {
    val pal = paletteFor(settings)
    var query by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    val focusRequester = remember { FocusRequester() }
    val tabs = DrawerTab.entries
    val initialIdx = tabs.indexOf(settings.defaultDrawerTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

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
                        text = "Buscar app",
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
                        searchResults.firstOrNull()?.let { onLaunchApp(it) }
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
            if (searchResults.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Nenhum app encontrado.", color = pal.muted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(searchResults, key = { it.packageName }) { app ->
                        AppRowItem(
                            app = app,
                            format = if (settings.drawerFormat == DrawerFormat.GRADE) DrawerFormat.LISTA_ICONES else settings.drawerFormat,
                            subtitle = null,
                            pal = pal,
                            onClick = { onLaunchApp(app) },
                            onLongClick = { actionTarget = app }
                        )
                    }
                }
            }
        } else {
            // Tabs row (NO favorites block above tabs — Favoritos IS a tab!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.dp, color = Color.Transparent),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val active = pagerState.currentPage == idx
                    Column(
                        modifier = Modifier
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = tab.label,
                            color = if (active) pal.ink else pal.muted,
                            fontFamily = pal.primaryFont,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .height(2.dp)
                                .width(if (active) 36.dp else 0.dp)
                                .background(if (active) pal.accent else Color.Transparent)
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(pal.line))

            Spacer(Modifier.height(6.dp))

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
                        if (favApps.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Nenhum favorito escolhido ainda.",
                                        color = pal.muted,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Segure qualquer app nas outras abas para favoritar ou toque abaixo.",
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
                                        Text("Escolher favoritos", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            AppCollection(
                                apps = favApps,
                                format = settings.drawerFormat,
                                subtitleFor = { null },
                                showAlphaIndex = false,
                                pal = pal,
                                onLaunchApp = onLaunchApp,
                                onLongClick = { actionTarget = it }
                            )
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
                            onLaunchApp = onLaunchApp,
                            onLongClick = { actionTarget = it }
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
                            onLaunchApp = onLaunchApp,
                            onLongClick = { actionTarget = it }
                        )
                    }

                    DrawerTab.ALL -> {
                        AppCollection(
                            apps = apps,
                            format = settings.drawerFormat,
                            subtitleFor = { null },
                            showAlphaIndex = true,
                            pal = pal,
                            onLaunchApp = onLaunchApp,
                            onLongClick = { actionTarget = it }
                        )
                    }
                }
            }
        }
    }

    actionTarget?.let { target ->
        val isFav = target.packageName in settings.favoritePackages
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = Color(0xFF1A1B1E),
            titleContentColor = pal.ink,
            textContentColor = pal.muted,
            title = { Text(target.label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text(target.packageName, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    onToggleFavorite(target.packageName)
                    actionTarget = null
                }) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = pal.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isFav) "Remover dos favoritos" else "Adicionar aos favoritos",
                        color = pal.accent
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onOpenAppInfo(target.packageName)
                    actionTarget = null
                }) {
                    Text("Informações do app", color = pal.ink)
                }
            }
        )
    }
}

@Composable
private fun AppCollection(
    apps: List<AppEntry>,
    format: DrawerFormat,
    subtitleFor: (AppEntry) -> String?,
    showAlphaIndex: Boolean,
    pal: Pal,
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(end = if (showAlphaIndex) 24.dp else 0.dp)
        ) {
            if (showAlphaIndex) {
                grouped.forEach { (letter, groupApps) ->
                    item(key = "hdr:$letter") {
                        Text(
                            text = letter,
                            color = pal.accent,
                            fontFamily = pal.timeFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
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
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                grouped.forEach { (letter, _) ->
                    Text(
                        text = letter,
                        color = pal.dim,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable {
                                val targetIdx = letterIndexMap[letter] ?: return@clickable
                                scope.launch { listState.scrollToItem(targetIdx) }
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
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        if (format == DrawerFormat.LISTA_ICONES) {
            AppAvatar(app, 32, RoundedCornerShape(9.dp), pal)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                color = pal.ink,
                fontFamily = pal.primaryFont,
                fontSize = if (format == DrawerFormat.LISTA) 18.sp else 16.sp,
                fontWeight = if (format == DrawerFormat.LISTA) FontWeight.Light else FontWeight.Normal,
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
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        AppAvatar(app, 44, CircleShape, pal)
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            color = pal.muted,
            fontFamily = pal.primaryFont,
            fontSize = 11.sp,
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
    val bmp = app.icon
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = app.label,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(shape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(shape)
                .background(Color(0xFF1C1C1C))
        ) {
            Text(
                text = app.label.firstOrNull()?.uppercase() ?: "?",
                color = pal.muted,
                fontSize = (sizeDp / 2.6).sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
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
