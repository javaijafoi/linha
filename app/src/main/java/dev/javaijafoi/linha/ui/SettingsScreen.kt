package dev.javaijafoi.linha.ui

import dev.javaijafoi.linha.data.IconBg
import dev.javaijafoi.linha.data.IconColor
import dev.javaijafoi.linha.data.IconFallback
import dev.javaijafoi.linha.data.IconStyle

import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.ALL_NEWS_SOURCES
import dev.javaijafoi.linha.data.Accent
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.Bg
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.CalendarAccount
import dev.javaijafoi.linha.data.ClockPos
import dev.javaijafoi.linha.data.ClockSize
import dev.javaijafoi.linha.data.DayTapMode
import dev.javaijafoi.linha.data.Density
import dev.javaijafoi.linha.data.DrawerFormat
import dev.javaijafoi.linha.data.DrawerGestureAction
import dev.javaijafoi.linha.data.DrawerTab
import dev.javaijafoi.linha.data.FavMode
import dev.javaijafoi.linha.data.FontChoice
import dev.javaijafoi.linha.data.HomeGestureAction
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.withTema
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import dev.javaijafoi.linha.data.SearchBarMode
import dev.javaijafoi.linha.data.TimeFont
import dev.javaijafoi.linha.data.TlStyle
import dev.javaijafoi.linha.data.TomorrowMode
import dev.javaijafoi.linha.data.TopStripMode
import dev.javaijafoi.linha.data.WeatherMode

data class SettingsActions(
    val onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    val onResetVisual: () -> Unit,
    val onOpenWizard: () -> Unit,
    val onOpenNotifSettings: () -> Unit,
    val onOpenAppDetails: () -> Unit,
    val onRequestCalendarPerm: () -> Unit,
    val onRequestLocationPerm: () -> Unit,
    val onRequestContactsPerm: () -> Unit,
    val onOpenHomeSettings: () -> Unit,
    val onLeaveDefaultHome: () -> Unit = {},
    val onOpenOutlook: () -> Unit,
    val onAddIcsFeed: (String, String) -> Unit,
    val onRemoveIcsFeed: (Long) -> Unit,
    val onUpdateApp: () -> Unit = {},
    val onBack: () -> Unit
)

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    calendars: List<CalendarAccount>,
    previewEvents: List<CalEvent>,
    nowMs: Long,
    hasNotifAccess: Boolean,
    hasCalendarPerm: Boolean,
    hasLocationPerm: Boolean,
    hasContactsPerm: Boolean,
    actions: SettingsActions,
    contacts: List<dev.javaijafoi.linha.data.ContactEntry> = emptyList(),
    isDefaultHome: Boolean = false,
    updateState: dev.javaijafoi.linha.data.UpdateState = dev.javaijafoi.linha.data.UpdateState.Idle
) {
    val pal = paletteFor(settings).forDarkUi()
    val bgUi = Color(0xFF121214)
    val cardUi = Color(0xFF1B1B1F)
    val lineUi = Color(0xFF2E2E34)
    // Página 1 = básico; "Opções avançadas" abre a página 2 (voltar retorna ao básico).
    var advanced by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(advanced) { listState.scrollToItem(0) }
    androidx.activity.compose.BackHandler(enabled = advanced) { advanced = false }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgUi)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { if (advanced) advanced = false else actions.onBack() }
                    .padding(4.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = pal.ink)
                Spacer(Modifier.width(8.dp))
                Text(if (advanced) "Opções avançadas" else "Ajustes do Linha", color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = "Assistente",
                color = pal.accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { actions.onOpenWizard() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Live preview card
        LivePreviewCard(settings = settings, pal = paletteFor(settings), modifier = Modifier.padding(horizontal = 16.dp))

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!advanced) {
            item {
                SettingGroup("Aparência", cardUi, lineUi, pal, number = 1) {
                    TemaPicker(settings, pal) { t -> actions.onUpdate { it.withTema(t) } }
                    if (settings.tema == dev.javaijafoi.linha.data.Tema.CLASSICO) {
                    OptionRow("Cor de destaque", Accent.entries, settings.accent, pal, dotHex = { Color(it.hex) }, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(accent = v) }
                    }
                    OptionRow("Fundo", Bg.entries, settings.bg, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(bg = v) }
                    }
                    OptionRow("Fonte", FontChoice.entries, settings.font, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(font = v) }
                    }
                    } else {
                        Text("Cor, fundo e fonte vêm do tema. Para escolher à mão, use o tema Linha.", color = pal.dim, fontSize = 11.5.sp)
                    }
                    OptionRow("Ícones dos apps", IconStyle.entries, settings.iconStyle, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(iconStyle = v) }
                    }
                    OptionRow("Gaveta", DrawerFormat.entries, settings.drawerFormat, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(drawerFormat = v) }
                    }
                    Text("Trocar de tema não mexe nos ícones nem na gaveta. Pacotes, cores e fundo dos ícones ficam em 9. Opções avançadas.", color = pal.dim, fontSize = 11.5.sp)
                }
            }

            item {
                SettingGroup("Relógio", cardUi, lineUi, pal, number = 2) {
                    OptionRow("Tamanho", ClockSize.entries, settings.clockSize, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(clockSize = v) }
                    }
                }
            }

            item {
                SettingGroup("Rodapé da home", cardUi, lineUi, pal, number = 3) {
                    OptionRow("Rodapé", FavMode.entries, settings.favMode, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(favMode = v) }
                    }
                    DockEditor(settings = settings, apps = apps, contacts = contacts, pal = pal, onChange = { items ->
                        actions.onUpdate { it.copy(dockItems = items) }
                    })
                    OptionRow("Busca", SearchBarMode.entries, settings.searchBarMode, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(searchBarMode = v) }
                    }
                }
            }

            item {
                val calCount = if (settings.calendarFilterConfigured) settings.selectedCalendarIds.size
                else calendars.count { it.visible }
                SettingGroup(
                    "Agendas exibidas", cardUi, lineUi, pal, number = 4,
                    collapsible = true,
                    summary = "$calCount ${if (calCount == 1) "marcada" else "marcadas"}"
                ) {
                    if (!hasCalendarPerm) {
                        PermissionRow("Permissão de agenda", "Necessária para listar agendas do aparelho", "Permitir", pal, false, actions.onRequestCalendarPerm)
                    }
                    if (calendars.isEmpty()) {
                        if (hasCalendarPerm) {
                            Text("Nenhuma agenda encontrada no aparelho.", color = pal.muted, fontSize = 13.sp)
                        }
                    } else {
                        CalendarPickerSection(
                            calendars = calendars,
                            previewEvents = previewEvents,
                            selectedIds = settings.selectedCalendarIds,
                            filterConfigured = settings.calendarFilterConfigured,
                            pal = pal,
                            nowMs = nowMs,
                            onToggleCalendar = { cal ->
                                actions.onUpdate { cur ->
                                    val base = if (cur.calendarFilterConfigured) {
                                        cur.selectedCalendarIds
                                    } else {
                                        calendars.filter { it.visible }.map { it.id }.toSet()
                                    }
                                    val next = if (cal.id in base) base - cal.id else base + cal.id
                                    cur.copy(selectedCalendarIds = next, calendarFilterConfigured = true)
                                }
                            },
                            onSelectIds = { ids ->
                                actions.onUpdate { cur ->
                                    cur.copy(selectedCalendarIds = ids, calendarFilterConfigured = true)
                                }
                            },
                            scrollable = false
                        )
                    }
                }
            }

            item {
                SettingGroup("Gaveta de apps", cardUi, lineUi, pal, number = 5) {
                    OptionRow("Aba que abre primeiro", DrawerTab.entries, settings.defaultDrawerTab, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(defaultDrawerTab = v) }
                    }
                }
            }

            item {
                SettingGroup("Modo fim de semana", cardUi, lineUi, pal, number = 6) {
                    WeekendSettings(settings, nowMs, pal, actions.onUpdate)
                }
            }

            item {
                SettingGroup("Permissões e sistema", cardUi, lineUi, pal, number = 7) {
                    val family = remember { dev.javaijafoi.linha.data.deviceFamily() }
                    val isXiaomi = family == dev.javaijafoi.linha.data.DeviceFamily.XIAOMI
                    PermissionRow(
                        title = "Acesso às notificações",
                        subtitle = if (hasNotifAccess) "Ativo" else if (isXiaomi) "Tente ativar 1x; depois libere no rodapé de Info do App" else "Se aparecer “Configuração restrita”, libere em Info do App > ⋮",
                        button = if (hasNotifAccess) "Ativo" else "Ativar",
                        pal = pal,
                        active = hasNotifAccess,
                        onClick = actions.onOpenNotifSettings
                    )
                    if (!hasNotifAccess) {
                        PermissionRow(
                            title = "Configurações restritas",
                            subtitle = if (isXiaomi) "Role até o fim da tela de Info do App (ou menu ⋮) > Permitir configurações restritas" else "Info do App > menu ⋮ (canto de cima) > Permitir configurações restritas",
                            button = "Info do App",
                            pal = pal,
                            active = false,
                            onClick = actions.onOpenAppDetails
                        )
                    }
                    PermissionRow(
                        title = "Localização aproximada (clima)",
                        subtitle = if (hasLocationPerm) "Ativa" else "Opcional (padrão: São Paulo)",
                        button = if (hasLocationPerm) "Ativa" else "Permitir",
                        pal = pal,
                        active = hasLocationPerm,
                        onClick = actions.onRequestLocationPerm
                    )
                    PermissionRow(
                        title = "Contatos (busca na gaveta)",
                        subtitle = if (hasContactsPerm) "Ativa" else "Opcional: pessoas na busca e no rodapé da home",
                        button = if (hasContactsPerm) "Ativa" else "Permitir",
                        pal = pal,
                        active = hasContactsPerm,
                        onClick = actions.onRequestContactsPerm
                    )
                    PermissionRow(
                        title = "Launcher padrão",
                        subtitle = if (isDefaultHome) "O Linha é a sua tela inicial" else "Define o Linha como tela inicial do sistema",
                        button = if (isDefaultHome) "Ativo" else "Usar o Linha",
                        pal = pal,
                        active = isDefaultHome,
                        onClick = actions.onOpenHomeSettings
                    )
                    PermissionRow(
                        title = "Voltar ao launcher anterior",
                        subtitle = "Abre a tela do sistema para escolher outro app de início (o Linha continua instalado e dá para voltar quando quiser)",
                        button = "Trocar",
                        pal = pal,
                        active = false,
                        onClick = actions.onLeaveDefaultHome
                    )
                    val navCtx = androidx.compose.ui.platform.LocalContext.current
                    PermissionRow(
                        title = "Botões ou risquinho embaixo",
                        subtitle = if (isXiaomi) "Quem decide é o HyperOS. Abre a tela de navegação do sistema (Tela cheia / Gestos)" else "Quem decide é o sistema. Abre a tela de navegação (gestos ou 3 botões)",
                        button = "Abrir",
                        pal = pal,
                        active = false,
                        onClick = { openSystemNavigationSettings(navCtx) }
                    )
                }
            }

            item {
                SettingGroup("Atualizações", cardUi, lineUi, pal, number = 8) {
                    val current = dev.javaijafoi.linha.BuildConfig.VERSION_NAME
                    val (sub, btn, busy) = when (updateState) {
                        is dev.javaijafoi.linha.data.UpdateState.Idle -> Triple("Versão $current", "Verificar", false)
                        is dev.javaijafoi.linha.data.UpdateState.Checking -> Triple("Versão $current · verificando…", "…", true)
                        is dev.javaijafoi.linha.data.UpdateState.UpToDate -> Triple("Versão $current · é a mais nova", "Verificar", false)
                        is dev.javaijafoi.linha.data.UpdateState.Available -> Triple("Versão ${updateState.release.versionName} disponível (você tem a $current)", "Atualizar", false)
                        is dev.javaijafoi.linha.data.UpdateState.Downloading -> Triple("Baixando ${updateState.release.versionName}… ${(updateState.progress * 100).toInt()}%", "…", true)
                        is dev.javaijafoi.linha.data.UpdateState.ReadyToInstall -> Triple("Versão ${updateState.release.versionName} baixada", "Instalar", false)
                        is dev.javaijafoi.linha.data.UpdateState.Error -> Triple(updateState.message, "Tentar de novo", false)
                    }
                    PermissionRow(
                        title = "Linha",
                        subtitle = sub,
                        button = btn,
                        pal = pal,
                        active = busy,
                        onClick = actions.onUpdateApp
                    )
                }
            }

            item {
                AdvancedEntry(number = 9, pal = pal, borderColor = lineUi, cardBg = cardUi) { advanced = true }
                Spacer(Modifier.height(24.dp))
            }
            } else {
            item {
                SettingGroup("Ícones", cardUi, lineUi, pal, number = 1) {
                    // Prévia com os apps do rodapé (ou os primeiros com ícone).
                    val byPkg = apps.associateBy { it.packageName }
                    val sample = (settings.dockItems.filter { it.startsWith("a:") }.mapNotNull { byPkg[it.drop(2)] } +
                        apps.filter { it.icon != null }).distinctBy { it.packageName }.take(5)
                    if (sample.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceAround,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                        ) {
                            sample.forEach { AppIcon(it, pal, 40.dp, CircleShape) }
                        }
                    }
                    OptionRow("Ícones dos apps", IconStyle.entries, settings.iconStyle, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(iconStyle = v) }
                    }
                    if (settings.iconStyle == IconStyle.PACOTE) {
                        val linha = LocalContext.current.applicationContext as dev.javaijafoi.linha.LinhaApp
                        val packs by produceState<List<dev.javaijafoi.linha.data.IconPackInfo>?>(null) {
                            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { linha.iconPacks.installedPacks() }
                        }
                        val list = packs
                        if (list != null && list.isEmpty()) {
                            Text(
                                text = "Nenhum pacote de ícones instalado. Os gratuitos Arcticons (linha fina) e Lawnicons estão na Play Store e no F-Droid; depois de instalar, volte aqui.",
                                color = pal.muted,
                                fontFamily = pal.primaryFont,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else if (list != null) {
                            val selected = list.firstOrNull { it.packageName == settings.iconPack }
                            OptionRow("Pacote", list, selected ?: list.first(), pal, label = { it.label }) { v ->
                                actions.onUpdate { it.copy(iconPack = v.packageName) }
                            }
                            if (selected == null) {
                                LaunchedEffect(list) { actions.onUpdate { it.copy(iconPack = list.first().packageName) } }
                            }
                        }
                    }
                    OptionRow("Cor do ícone", IconColor.entries, settings.iconColor, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(iconColor = v) }
                    }
                    OptionRow("Fundo do ícone", IconBg.entries, settings.iconBg, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(iconBg = v) }
                    }
                    OptionRow("App sem versão de uma cor", IconFallback.entries, settings.iconFallback, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(iconFallback = v) }
                    }
                    val withMono = apps.count { it.mono != null }
                    Text(
                        text = if (settings.iconStyle == IconStyle.PACOTE) "Cor e fundo valem para pacotes de uma cor (como Arcticons e Lawnicons). App que o pacote não cobre usa a versão de uma cor, um desenho parecido ou a letra. Para escolher o ícone de um app, segure o app na gaveta > Trocar ícone." else "$withMono de ${apps.size} apps trazem versão de uma cor; os outros ganham um desenho parecido ou a letra. Para escolher o ícone de um app (desenhos do Linha ou de um pacote), segure o app na gaveta > Trocar ícone.",
                        color = pal.dim,
                        fontFamily = pal.primaryFont,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                    )
                    if (settings.iconOverrides.isNotEmpty()) {
                        val n = settings.iconOverrides.size
                        Text(
                            text = "Voltar ${if (n == 1) "1 ícone trocado" else "$n ícones trocados"} à mão para o estilo geral",
                            color = pal.accent,
                            fontFamily = pal.primaryFont,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { actions.onUpdate { it.copy(iconOverrides = emptyMap()) } }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            }

            item {
                SettingGroup("Letras", cardUi, lineUi, pal, number = 2) {
                    OptionRow("Horários da lista", TimeFont.entries, settings.timeFont, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(timeFont = v) }
                    }
                }
            }

            item {
                SettingGroup("Relógio", cardUi, lineUi, pal, number = 3) {
                    OptionRow("Posição", ClockPos.entries, settings.clockPos, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(clockPos = v) }
                    }
                }
            }

            item {
                SettingGroup("Agenda e faixa do topo", cardUi, lineUi, pal, number = 4) {
                    OptionRow("Faixa no topo", TopStripMode.entries, settings.topStripMode, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(topStripMode = v) }
                    }
                    OptionRow("Ao tocar um dia", DayTapMode.entries, settings.dayTapMode, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(dayTapMode = v) }
                    }
                    OptionRow("Recolher mês ao escolher dia", listOf(true, false), settings.autoCollapseMonth, pal, label = { if (it) "Sim" else "Não" }) { v ->
                        actions.onUpdate { it.copy(autoCollapseMonth = v) }
                    }
                }
            }

            item {
                SettingGroup("Linha do tempo", cardUi, lineUi, pal, number = 5) {
                    OptionRow("Estilo", TlStyle.entries, settings.tlStyle, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(tlStyle = v) }
                    }
                    OptionRow("Espaçamento", Density.entries, settings.density, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(density = v) }
                    }
                    OptionRow("Notificações anteriores", listOf(1, 3, 6), settings.pastHours, pal, label = { "${it}h" }) { v ->
                        actions.onUpdate { it.copy(pastHours = v) }
                    }
                    OptionRow("Agrupar notificações", listOf(true, false), settings.groupNotifs, pal, label = { if (it) "Por pessoa/app" else "Uma por uma" }) { v ->
                        actions.onUpdate { it.copy(groupNotifs = v) }
                    }
                    OptionRow("Deslizar notificação", listOf(true, false), settings.swipeRightDeletes, pal, label = { if (it) "→ apaga · ← arquiva" else "← apaga · → arquiva" }) { v ->
                        actions.onUpdate { it.copy(swipeRightDeletes = v) }
                    }
                    Text("Arquivar tira só do Linha; a notificação continua na barra do celular.", color = pal.dim, fontSize = 11.5.sp)
                    OptionRow("Notificações fixas do sistema", listOf(true, false), settings.hideOngoingNotifs, pal, label = { if (it) "Esconder" else "Mostrar" }) { v ->
                        actions.onUpdate { it.copy(hideOngoingNotifs = v) }
                    }
                    OptionRow("Mostrar amanhã", TomorrowMode.entries, settings.tomorrowMode, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(tomorrowMode = v) }
                    }
                }
            }

            item {
                SettingGroup("Clima", cardUi, lineUi, pal, number = 6) {
                    OptionRow("Como aparece", WeatherMode.entries, settings.weatherMode, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(weatherMode = v) }
                    }
                }
            }

            item {
                SettingGroup("Gaveta de apps", cardUi, lineUi, pal, number = 7) {
                    OptionRow("Formato", DrawerFormat.entries, settings.drawerFormat, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(drawerFormat = v) }
                    }
                    OptionRow("Ao abrir", listOf(true, false), settings.openKeyboardOnDrawer, pal, label = { if (it) "Teclado aberto" else "Sem teclado" }) { v ->
                        actions.onUpdate { it.copy(openKeyboardOnDrawer = v) }
                    }
                }
            }

            item {
                SettingGroup("Gestos na Home", cardUi, lineUi, pal, number = 8) {
                    OptionRow("Botão do Discover no topo", listOf(true, false), settings.discoverButton, pal, label = { if (it) "Mostrar" else "Esconder" }) { v ->
                        actions.onUpdate { it.copy(discoverButton = v) }
                    }
                    Text(
                        "Para o gesto de deslizar não abrir o Discover, escolha \"Nada\" no lado que estiver com \"Google (Discover)\".",
                        color = pal.dim,
                        fontSize = 11.5.sp
                    )
                    OptionRow("Direita → Esquerda", HomeGestureAction.available, settings.homeSwipeLeft, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(homeSwipeLeft = v) }
                    }
                    OptionRow("Esquerda → Direita", HomeGestureAction.available, settings.homeSwipeRight, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(homeSwipeRight = v) }
                    }
                    OptionRow("Para cima (rodapé/tela)", HomeGestureAction.available, settings.homeSwipeUp, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(homeSwipeUp = v) }
                    }
                    OptionRow("Para baixo (topo/tela)", HomeGestureAction.available, settings.homeSwipeDown, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(homeSwipeDown = v) }
                    }
                    OptionRow("Toque duplo", HomeGestureAction.available, settings.homeDoubleTap, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(homeDoubleTap = v, doubleTapLock = v == HomeGestureAction.TRAVAR) }
                    }
                    if (settings.homeSwipeLeft == HomeGestureAction.NOTICIAS || settings.homeSwipeRight == HomeGestureAction.NOTICIAS) {
                        Text("Fontes de notícias", color = pal.muted, fontSize = 12.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ALL_NEWS_SOURCES.forEach { src ->
                                val on = src.id in settings.enabledNewsSources
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (on) pal.ink else Color.Transparent)
                                        .border(1.dp, if (on) pal.ink else lineUi, RoundedCornerShape(8.dp))
                                        .clickable {
                                            actions.onUpdate { cur ->
                                                val next = if (on) cur.enabledNewsSources - src.id else cur.enabledNewsSources + src.id
                                                cur.copy(enabledNewsSources = next)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(src.name, color = if (on) Color.Black else pal.ink, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingGroup("Gestos na Gaveta", cardUi, lineUi, pal, number = 9) {
                    OptionRow(
                        "Arrastar de lado troca de aba",
                        listOf(true, false),
                        settings.drawerSwipeSwitchesTabs,
                        pal,
                        label = { if (it) "Troca de aba" else "Executa gesto" }
                    ) { v ->
                        actions.onUpdate { it.copy(drawerSwipeSwitchesTabs = v) }
                    }
                    OptionRow("Para baixo (na barra de busca)", DrawerGestureAction.entries, settings.drawerSwipeDown, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(drawerSwipeDown = v) }
                    }
                    OptionRow("Direita → Esquerda", DrawerGestureAction.entries, settings.drawerSwipeLeft, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(drawerSwipeLeft = v) }
                    }
                    OptionRow("Esquerda → Direita", DrawerGestureAction.entries, settings.drawerSwipeRight, pal, label = { it.label }) { v ->
                        actions.onUpdate { it.copy(drawerSwipeRight = v) }
                    }
                }
            }

            item {
                SettingGroup("Agenda Microsoft / link ICS", cardUi, lineUi, pal, number = 10) {
                    MicrosoftCalendarSection(
                        feeds = settings.icsFeeds,
                        pal = pal,
                        onOpenOutlook = actions.onOpenOutlook,
                        onAddFeed = actions.onAddIcsFeed,
                        onRemoveFeed = actions.onRemoveIcsFeed
                    )
                }
            }

            item {
                SettingGroup("Sensação tátil e animações", cardUi, lineUi, pal, number = 11) {
                    OptionRow("Vibração sutil (hápticos)", listOf(true, false), settings.hapticsEnabled, pal, label = { if (it) "Ativa" else "Desativada" }) { v ->
                        actions.onUpdate { it.copy(hapticsEnabled = v) }
                    }
                    OptionRow("Ponto vivo no \"agora\"", listOf(true, false), settings.agoraPulse, pal, label = { if (it) "Pulsando" else "Fixo" }) { v ->
                        actions.onUpdate { it.copy(agoraPulse = v) }
                    }
                    OptionRow("Fade suave nas bordas da lista", listOf(true, false), settings.timelineEdgeFade, pal, label = { if (it) "Sim" else "Não" }) { v ->
                        actions.onUpdate { it.copy(timelineEdgeFade = v) }
                    }
                }
            }

            item {
                SettingGroup("Modo fim de semana", cardUi, lineUi, pal, number = 12) {
                    WeekendSettings(settings, nowMs, pal, actions.onUpdate, advancedPart = true)
                }
            }

            if (settings.mutedNotifPackages.isNotEmpty()) {
                item {
                    val labelByPkg = apps.associate { it.packageName to it.label }
                    SettingGroup("Apps silenciados", cardUi, lineUi, pal, number = 13) {
                        settings.mutedNotifPackages.forEach { pkg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(labelByPkg[pkg] ?: pkg, color = pal.ink, fontSize = 13.5.sp)
                                Text(
                                    text = "Reativar",
                                    color = pal.accent,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier
                                        .clickable {
                                            actions.onUpdate { it.copy(mutedNotifPackages = it.mutedNotifPackages - pkg) }
                                        }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, lineUi, RoundedCornerShape(12.dp))
                        .clickable { actions.onResetVisual() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Voltar às sugestões visuais", color = pal.muted, fontSize = 13.5.sp)
                }
                Spacer(Modifier.height(24.dp))
            }
            }
        }
    }
}

/**
 * Miniatura da home que muda na hora com cada ajuste: cores, letras, relógio, clima,
 * faixa do topo, estilo e espaçamento da lista, rodapé e busca.
 */
@Composable
private fun LivePreviewCard(
    settings: LauncherSettings,
    pal: Pal,
    modifier: Modifier = Modifier
) {
    val lineCol = Color(0xFF2E2E34)
    val showWx = settings.weatherMode != WeatherMode.AVISOS
    val pad = (settings.density.padDp / 2f).dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, lineCol, RoundedCornerShape(16.dp))
            .background(pal.backgroundBrush)
            .animateContentSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column {
            // Relógio + data/clima
            val clock = @Composable {
                Text(
                    text = "15:52",
                    color = pal.ink,
                    fontFamily = pal.primaryFont,
                    fontSize = (settings.clockSize.sp * 0.55f).sp,
                    fontWeight = if (settings.clockSize == ClockSize.G) FontWeight.Light else FontWeight.Medium
                )
            }
            val info = "ter, 1 dez ▾" + if (showWx) "\n21° poucas nuvens" else ""
            if (settings.clockPos == ClockPos.CENTRO || settings.clockSize == ClockSize.G) {
                Column(
                    horizontalAlignment = if (settings.clockPos == ClockPos.CENTRO) Alignment.CenterHorizontally else Alignment.Start,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    clock()
                    Text(info, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 10.sp, lineHeight = 13.sp,
                        textAlign = if (settings.clockPos == ClockPos.CENTRO) TextAlign.Center else TextAlign.Start)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    clock()
                    Text(info, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 10.sp, lineHeight = 13.sp, textAlign = TextAlign.End)
                }
            }

            // Faixa do topo
            when (settings.topStripMode) {
                TopStripMode.DIAS -> {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        val temps = listOf("27°", "30°☂", "22°", "20°", "22°", "21°", "28°")
                        listOf("TER 1", "QUA 2", "QUI 3", "SEX 4", "SAB 5", "DOM 6", "SEG 7").forEachIndexed { idx, label ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (idx == 0) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                    .padding(vertical = 3.dp)
                            ) {
                                Text(label, color = if (idx == 0) pal.accent else pal.dim, fontFamily = pal.timeFont, fontSize = 8.sp)
                                if (showWx) Text(temps[idx], color = pal.dim, fontFamily = pal.timeFont, fontSize = 7.5.sp)
                            }
                        }
                    }
                    if (showWx) {
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf("15h 27°", "18h 24°", "21h 21°").forEach {
                                Text(it, color = pal.muted, fontFamily = pal.timeFont, fontSize = 8.5.sp)
                            }
                        }
                    }
                }
                TopStripMode.CLIMA -> if (showWx) {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("16h 27°", "17h 26°", "18h 22°", "19h 21°", "20h 21°").forEach { item ->
                            Text(item, color = pal.muted, fontFamily = pal.timeFont, fontSize = 9.sp)
                        }
                    }
                }
                TopStripMode.NENHUMA -> {}
            }

            // Lista
            Spacer(Modifier.height(6.dp))
            PreviewEntry(settings, pal, pad, "15:46", "Ana", "WhatsApp", isNow = false)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (settings.agoraPulse) pal.accent else pal.accent.copy(alpha = 0.5f)))
                Spacer(Modifier.width(5.dp))
                Text("agora", color = pal.accent, fontFamily = pal.timeFont, fontSize = 10.sp)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f).height(1.dp).background(pal.accent.copy(alpha = 0.45f)))
            }
            PreviewEntry(settings, pal, pad, "16:30", "Reunião", "Teams", isNow = true)
            if (settings.weatherMode != WeatherMode.LINHA) {
                PreviewEntry(settings, pal, pad, "17:00", "Chuva provável (70%)", "leve um guarda-chuva", isNow = false, rain = true)
            }

            // Rodapé
            if (settings.favMode != FavMode.NENHUM) {
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    val n = if (settings.favMode == FavMode.NOMES) 3 else 5
                    repeat(n) { i ->
                        if (settings.favMode == FavMode.NOMES) {
                            Text(listOf("WhatsApp", "Maps", "Spotify")[i], color = pal.ink, fontFamily = pal.primaryFont, fontSize = 10.sp)
                        } else {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(if (i < settings.dockItems.size) pal.muted else pal.line))
                        }
                    }
                }
            }
            if (settings.searchBarMode == SearchBarMode.BARRA) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Buscar app ou abrir gaveta", color = pal.dim, fontFamily = pal.primaryFont, fontSize = 9.5.sp)
                }
            }
        }
    }
}

@Composable
private fun PreviewEntry(
    settings: LauncherSettings,
    pal: Pal,
    pad: androidx.compose.ui.unit.Dp,
    time: String,
    title: String,
    sub: String,
    isNow: Boolean,
    rain: Boolean = false
) {
    val titleColor = if (rain) pal.rain else pal.ink
    when (settings.tlStyle) {
        TlStyle.CARTOES -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(pal.cardBg)
                .border(1.dp, if (isNow) pal.accent.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = pad + 2.dp)
        ) {
            Text(time, color = if (isNow) pal.accent else pal.muted, fontFamily = pal.timeFont, fontSize = 9.sp)
            Text(title, color = titleColor, fontFamily = pal.primaryFont, fontSize = 11.5.sp)
        }
        TlStyle.LIMPO -> Row(modifier = Modifier.fillMaxWidth().padding(vertical = pad)) {
            Text(time, color = if (isNow) pal.accent else pal.muted, fontFamily = pal.timeFont, fontSize = 9.5.sp, modifier = Modifier.width(38.dp))
            Text("$title · $sub", color = titleColor, fontFamily = pal.primaryFont, fontSize = 11.5.sp, maxLines = 1)
        }
        TlStyle.LINHA -> Row(modifier = Modifier.fillMaxWidth().padding(vertical = pad), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(6.dp).clip(CircleShape)
                    .background(if (isNow) pal.accent else Color.Transparent)
                    .border(1.dp, if (isNow) pal.accent else pal.dim, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(time, color = if (isNow) pal.accent else pal.muted, fontFamily = pal.timeFont, fontSize = 9.5.sp)
            Spacer(Modifier.width(6.dp))
            Text("$title · $sub", color = titleColor, fontFamily = pal.primaryFont, fontSize = 11.5.sp, maxLines = 1)
        }
    }
}

@Composable
private fun SettingGroup(
    title: String,
    cardBg: Color,
    borderColor: Color,
    pal: Pal,
    collapsible: Boolean = false,
    summary: String? = null,
    number: Int? = null,
    content: @Composable () -> Unit
) {
    // Só grupos marcados como "collapsible" (a lista de agendas) começam recolhidos.
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(!collapsible) }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .animateContentSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (collapsible) Modifier.clickable { open = !open } else Modifier)
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = if (open) 0.dp else 14.dp)
        ) {
            if (number != null) {
                NumberBadge(number, pal)
                Spacer(Modifier.width(10.dp))
            }
            Text(title, color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (collapsible) {
                if (!open && summary != null) {
                    Text(summary, color = pal.dim, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (open) "▴" else "▾", color = pal.dim, fontSize = 12.sp)
            }
        }
        if (open) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp)
            ) {
                content()
            }
        }
    }
}

/** Cartõezinhos com a cara de cada tema: fundo, relógio na fonte dele e a cor de destaque. */
@Composable
private fun TemaPicker(settings: LauncherSettings, pal: Pal, onPick: (dev.javaijafoi.linha.data.Tema) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tema", color = pal.muted, fontSize = 12.5.sp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            dev.javaijafoi.linha.data.Tema.entries.forEach { t ->
                val tp = paletteFor(settings.copy(tema = t))
                val sel = settings.tema == t
                Column(
                    modifier = Modifier
                        .width(108.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(if (sel) 2.dp else 1.dp, if (sel) pal.ink else Color(0xFF33333A), RoundedCornerShape(12.dp))
                        .clickable { onPick(t) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(70.dp)
                            .background(tp.backgroundBrush)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "21:24",
                            color = tp.ink,
                            fontFamily = tp.primaryFont,
                            fontSize = 22.sp,
                            fontWeight = when (t) {
                                dev.javaijafoi.linha.data.Tema.GRADE -> FontWeight.Black
                                dev.javaijafoi.linha.data.Tema.RECREIO -> FontWeight.Bold
                                else -> FontWeight.Medium
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .width(if (t == dev.javaijafoi.linha.data.Tema.RECREIO) 60.dp else 80.dp)
                                .height(if (t == dev.javaijafoi.linha.data.Tema.RECREIO) 12.dp else 3.dp)
                                .clip(RoundedCornerShape(tp.corner))
                                .background(tp.accent)
                        )
                    }
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(t.label, color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(t.autor, color = pal.dim, fontSize = 10.5.sp, lineHeight = 13.sp, maxLines = 2)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> OptionRow(
    title: String,
    options: List<T>,
    selected: T,
    pal: Pal,
    dotHex: ((T) -> Color)? = null,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = pal.muted, fontSize = 12.5.sp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt == selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) pal.ink else Color.Transparent)
                        .border(1.dp, if (isSelected) pal.ink else Color(0xFF33333A), RoundedCornerShape(9.dp))
                        .clickable { onSelect(opt) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    if (dotHex != null) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotHex(opt))
                                .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = label(opt),
                        color = if (isSelected) Color.Black else pal.ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    button: String,
    pal: Pal,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = pal.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = pal.muted, fontSize = 11.5.sp)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) Color(0xFF26262C) else pal.ink)
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = button,
                color = if (active) pal.accent else Color.Black,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}


/** Tenta abrir a tela de navegação do sistema (HyperOS/MIUI, depois AOSP); senão, as Configurações. */
private fun openSystemNavigationSettings(context: android.content.Context) {
    val candidates = listOf(
        android.content.Intent().setClassName("com.android.settings", "com.android.settings.Settings\$FullScreenDisplaySettingsActivity"),
        android.content.Intent().setClassName("com.android.settings", "com.android.settings.Settings\$NavigationBarSettingsActivity"),
        android.content.Intent().setClassName("com.android.settings", "com.android.settings.Settings\$SystemNavigationGestureSettingsActivity"),
        android.content.Intent("android.settings.DISPLAY_SETTINGS"),
        android.content.Intent(android.provider.Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        try {
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Throwable) {
        }
    }
}


/** Lista do rodapé com ↑ ↓ ✕ para ordenar e tirar. */
@Composable
private fun DockEditor(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    contacts: List<dev.javaijafoi.linha.data.ContactEntry>,
    pal: Pal,
    onChange: (List<String>) -> Unit
) {
    val items = settings.dockItems
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Itens do rodapé (${items.size}/5), na ordem da tela", color = pal.muted, fontSize = 12.5.sp)
        if (items.isEmpty()) {
            Text("Vazio.", color = pal.dim, fontSize = 12.sp)
        }
        items.forEachIndexed { idx, key ->
            val name = when {
                key.startsWith("a:") -> apps.firstOrNull { it.packageName == key.drop(2) }?.label ?: key.drop(2)
                key.startsWith("c:") -> contacts.firstOrNull { it.favKey == key.drop(2) }?.name ?: "Pessoa"
                else -> key
            }
            val kind = if (key.startsWith("c:")) "pessoa" else "app"
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${idx + 1}.", color = pal.dim, fontFamily = pal.timeFont, fontSize = 12.sp, modifier = Modifier.width(22.dp))
                Text(name, color = pal.ink, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                Text(kind, color = pal.dim, fontSize = 11.sp)
                Spacer(Modifier.width(8.dp))
                listOf(
                    "↑" to (idx > 0),
                    "↓" to (idx < items.lastIndex),
                    "✕" to true
                ).forEach { (sym, ok) ->
                    Text(
                        text = sym,
                        color = if (ok) pal.ink else pal.dim.copy(alpha = 0.3f),
                        fontSize = 16.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = ok) {
                                val m = items.toMutableList()
                                when (sym) {
                                    "↑" -> { m[idx] = m[idx - 1].also { m[idx - 1] = m[idx] } }
                                    "↓" -> { m[idx] = m[idx + 1].also { m[idx + 1] = m[idx] } }
                                    else -> m.removeAt(idx)
                                }
                                onChange(m)
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Text(
            "Para adicionar: na gaveta, segure um app > Fixar no rodapé. Para pessoas, busque o nome, segure > Pôr no rodapé da home.",
            color = pal.dim,
            fontSize = 11.5.sp
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekendSettings(
    settings: LauncherSettings,
    nowMs: Long,
    pal: Pal,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    // false = página básica (só "Ligar agora"); true = Opções avançadas (agendamento e rodapé no modo).
    advancedPart: Boolean = false
) {
    val context = LocalContext.current
    val active = dev.javaijafoi.linha.data.Weekend.isActive(nowMs, settings)
    val until = dev.javaijafoi.linha.data.Weekend.activeUntil(nowMs, settings)
    val next = dev.javaijafoi.linha.data.Weekend.nextWindow(nowMs, settings)
    val subtitle = when {
        active -> weekendUntilText(nowMs, until).replaceFirst("de boa", "ligado")
        next != null -> "próxima vez: " + java.text.SimpleDateFormat("EEEE, HH:mm", java.util.Locale("pt", "BR")).format(java.util.Date(next.startMs))
        else -> "relógio e 5 jogos no lugar da agenda; a gaveta continua"
    }
    if (!advancedPart) Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                val t = System.currentTimeMillis()
                onUpdate { dev.javaijafoi.linha.data.Weekend.setManual(!active, t, it) }
            }
            .padding(vertical = 4.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text("Ligar agora", color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = pal.muted, fontSize = 12.sp)
        }
        Box(
            contentAlignment = if (active) Alignment.CenterEnd else Alignment.CenterStart,
            modifier = Modifier
                .width(46.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (active) pal.accent else Color(0xFF3A3A40))
                .padding(3.dp)
        ) { Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White)) }
    }

    if (!advancedPart) {
        WeekendBgPicker(settings, pal, onUpdate)
        Text(
            text = "Troca a agenda, o clima e as notificações por um relógio grande e 5 jogos (Bolhas, Palavra, Sudoku, Somar e Cores); o rodapé e a gaveta continuam. O switch do sofá no topo da home liga e desliga o modo. Para ligar sozinho em dias e horários, veja Opções avançadas, item 12.",
            color = pal.dim,
            fontSize = 12.sp
        )
        return
    }

    OptionRow("Liga sozinho", dev.javaijafoi.linha.data.WeekendSchedule.entries, settings.weekendSchedule, pal, label = { it.label }) { v ->
        onUpdate { it.copy(weekendSchedule = v, weekendEndMin = if (v != it.weekendSchedule) v.defaultEndMin else it.weekendEndMin) }
    }

    if (settings.weekendSchedule != dev.javaijafoi.linha.data.WeekendSchedule.MANUAL) {
        val isFds = settings.weekendSchedule == dev.javaijafoi.linha.data.WeekendSchedule.FDS
        fun fmt(min: Int) = "%02d:%02d".format(min / 60, min % 60)
        fun pick(current: Int, set: (Int) -> Unit) {
            android.app.TimePickerDialog(context, { _, h, m -> set(h * 60 + m) }, current / 60, current % 60, true).show()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(
                Triple("Começa", (if (isFds) "sexta " else "") + fmt(settings.weekendStartMin), true),
                Triple("Termina", (if (isFds) "domingo " else "") + fmt(settings.weekendEndMin), false)
            ).forEach { (title, value, isStart) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFF33333A), RoundedCornerShape(10.dp))
                        .clickable {
                            if (isStart) pick(settings.weekendStartMin) { v -> onUpdate { it.copy(weekendStartMin = v) } }
                            else pick(settings.weekendEndMin) { v -> onUpdate { it.copy(weekendEndMin = v) } }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(title, color = pal.muted, fontSize = 11.5.sp)
                    Text(value, color = pal.ink, fontFamily = pal.timeFont, fontSize = 15.sp)
                }
            }
        }
        if (settings.weekendSchedule == dev.javaijafoi.linha.data.WeekendSchedule.LIVRE) {
            val days = listOf(
                java.util.Calendar.MONDAY to "Seg", java.util.Calendar.TUESDAY to "Ter", java.util.Calendar.WEDNESDAY to "Qua",
                java.util.Calendar.THURSDAY to "Qui", java.util.Calendar.FRIDAY to "Sex", java.util.Calendar.SATURDAY to "Sáb",
                java.util.Calendar.SUNDAY to "Dom"
            )
            Text("Dias em que começa", color = pal.muted, fontSize = 12.5.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEach { (d, l) ->
                    val on = d in settings.weekendDays
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (on) pal.ink else Color.Transparent)
                            .border(1.dp, if (on) pal.ink else Color(0xFF33333A), RoundedCornerShape(9.dp))
                            .clickable { onUpdate { it.copy(weekendDays = if (on) it.weekendDays - d else it.weekendDays + d) } }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) { Text(l, color = if (on) Color.Black else pal.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }
    }

    OptionRow("Rodapé no modo", dev.javaijafoi.linha.data.WeekendFooter.entries, settings.weekendFooter, pal, label = { it.label }) { v ->
        onUpdate { it.copy(weekendFooter = v) }
    }

    Text(
        text = "Em \"Só ícones no canto\", a barra de busca some e os ícones do rodapé ficam pequenos no canto; deslizar para cima abre a gaveta. Segurar o relógio só sai até a tela apagar; para desligar de verdade, use o switch do sofá no topo da home ou \"Ligar agora\" nos Ajustes (item 6). As notificações somem só do Linha: o Android continua avisando como sempre (para silenciar tudo, use o Não perturbe do sistema). Os jogos funcionam sem internet e o placar fica só neste aparelho.",
        color = pal.dim,
        fontSize = 12.sp
    )
}


/** Imagem de fundo da tela do sofá: qualquer foto da galeria ou uma sugestão, com telinha de ajuste. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekendBgPicker(
    settings: LauncherSettings,
    pal: Pal,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var failed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Telinha de ajuste: null = fechada; "novo" = imagem recém-escolhida; "atual" = reenquadrar a que já está.
    var editing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var editKey by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0L) }
    var packDone by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1) }
    var packReady by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(dev.javaijafoi.linha.data.WeekendBg.packReady(context)) }
    var packFailed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    fun openNew(ok: Boolean) {
        busy = false
        if (ok) { editKey = System.currentTimeMillis(); editing = "novo" } else failed = true
    }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        failed = false
        scope.launch { openNew(dev.javaijafoi.linha.data.WeekendBg.preparePending(context, uri)) }
    }
    val pick = {
        picker.launch(
            androidx.activity.result.PickVisualMediaRequest(
                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
            )
        )
    }
    val has = settings.weekendBgStamp != 0L
    val thumb = rememberImageFile(if (has) dev.javaijafoi.linha.data.WeekendBg.file(context) else null, settings.weekendBgStamp, 400)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(44.dp)
                .height(78.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1A1B1E))
                .border(1.dp, Color(0xFF33333A), RoundedCornerShape(8.dp))
                .clickable { if (busy) Unit else if (has) { editKey = System.currentTimeMillis(); editing = "atual" } else pick() }
        ) {
            if (thumb != null) {
                androidx.compose.foundation.Image(
                    bitmap = thumb,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("+", color = pal.muted, fontSize = 20.sp)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Imagem de fundo", color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                text = when {
                    busy -> "preparando a imagem…"
                    failed -> "não deu para abrir essa imagem; tente outra"
                    has -> "aparece atrás do relógio, com um véu do tema para ler bem"
                    else -> "nenhuma: escolha qualquer foto da galeria ou uma sugestão"
                },
                color = pal.muted,
                fontSize = 12.sp
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BgChip(if (has) "Trocar pela galeria" else "Escolher da galeria", pal, accent = true) { if (!busy) pick() }
        if (has) {
            BgChip("Ajustar", pal) { editKey = System.currentTimeMillis(); editing = "atual" }
            BgChip("Tirar", pal) {
                dev.javaijafoi.linha.data.WeekendBg.clear(context)
                onUpdate { it.copy(weekendBgStamp = 0L, weekendBgX = 0.5f, weekendBgY = 0.5f, weekendBgZoom = 1f) }
            }
        }
    }

    // Sugestões: 5 imagens de domínio público, baixadas só se a pessoa quiser (não vêm no APK).
    if (packReady) {
        Text("Sugestões", color = pal.muted, fontSize = 12.5.sp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            dev.javaijafoi.linha.data.WeekendBg.SUGGESTIONS.forEach { s ->
                val img = rememberImageFile(dev.javaijafoi.linha.data.WeekendBg.suggestionFile(context, s), "sug", 360)
                Column(
                    modifier = Modifier
                        .width(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (busy) return@clickable
                            busy = true
                            failed = false
                            scope.launch { openNew(dev.javaijafoi.linha.data.WeekendBg.preparePending(context, s)) }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(112.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1A1B1E))
                    ) {
                        if (img != null) androidx.compose.foundation.Image(
                            bitmap = img,
                            contentDescription = s.title,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(s.title, color = pal.muted, fontSize = 10.5.sp, maxLines = 2, lineHeight = 12.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Text(
            text = "Domínio público: " + dev.javaijafoi.linha.data.WeekendBg.SUGGESTIONS.joinToString(" · ") { it.credit } + ".",
            color = pal.dim,
            fontSize = 11.sp
        )
    } else {
        BgChip(
            when {
                packDone >= 0 -> "Baixando sugestões… $packDone de 5"
                packFailed -> "Sem conexão; tocar para tentar de novo"
                else -> "Baixar 5 sugestões (fantasia e espaço, ~3 MB)"
            },
            pal
        ) {
            if (packDone >= 0) return@BgChip
            packDone = 0
            packFailed = false
            scope.launch {
                val ok = dev.javaijafoi.linha.data.WeekendBg.downloadPack(context) { packDone = it }
                packDone = -1
                packReady = dev.javaijafoi.linha.data.WeekendBg.packReady(context)
                packFailed = !ok
            }
        }
    }

    val mode = editing
    if (mode != null) {
        val file = if (mode == "novo") dev.javaijafoi.linha.data.WeekendBg.pendingFile(context) else dev.javaijafoi.linha.data.WeekendBg.file(context)
        val img = rememberImageFile(file, editKey)
        if (img != null) {
            WeekendBgEditor(
                image = img,
                pal = paletteFor(settings),
                initial = if (mode == "novo") BgFrame() else BgFrame(settings.weekendBgX, settings.weekendBgY, settings.weekendBgZoom),
                onCancel = {
                    if (mode == "novo") dev.javaijafoi.linha.data.WeekendBg.clearPending(context)
                    editing = null
                },
                onSave = { f ->
                    editing = null
                    scope.launch {
                        val stamp = if (mode == "novo") dev.javaijafoi.linha.data.WeekendBg.commitPending(context) else settings.weekendBgStamp
                        if (stamp != null) onUpdate { it.copy(weekendBgStamp = stamp, weekendBgX = f.x, weekendBgY = f.y, weekendBgZoom = f.zoom) }
                        else failed = true
                    }
                }
            )
        }
    }
}

@Composable
private fun BgChip(label: String, pal: Pal, accent: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, if (accent) pal.accent else Color(0xFF33333A), RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) { Text(label, color = if (accent) pal.accent else pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
}

/** Número do grupo nos Ajustes, para a pessoa saber onde está ("3. Rodapé da home"). */
@Composable
private fun NumberBadge(number: Int, pal: Pal) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .border(1.dp, pal.accent, CircleShape)
    ) {
        Text("$number", color = pal.accent, fontFamily = pal.timeFont, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Último cartão da página básica: abre a página de opções avançadas. */
@Composable
private fun AdvancedEntry(number: Int, pal: Pal, borderColor: Color, cardBg: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        NumberBadge(number, pal)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Opções avançadas", color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("Ícones a fundo, linha do tempo, clima, gestos, horários do modo fim de semana e mais", color = pal.dim, fontSize = 12.sp)
        }
        Text("›", color = pal.dim, fontSize = 22.sp)
    }
}
