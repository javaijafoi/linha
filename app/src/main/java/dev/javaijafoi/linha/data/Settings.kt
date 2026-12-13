package dev.javaijafoi.linha.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class Accent(val key: String, val label: String, val hex: Long) {
    LARANJA("laranja", "Laranja", 0xFFFF8A3D),
    LIMAO("limao", "Limão", 0xFFD8FF5C),
    AZUL("azul", "Azul", 0xFF6CB6FF),
    ROSA("rosa", "Rosa", 0xFFFF7AB6),
    BRANCO("branco", "Branco", 0xFFFFFFFF);

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: LARANJA
    }
}

/**
 * Temas completos: cada um foi pensado como se feito por uma pessoa diferente
 * (cor, fonte, forma e jeito de arrumar a tela). CLASSICO = o Linha de sempre,
 * que respeita Destaque/Fundo/Fonte escolhidos à mão.
 */
enum class Tema(val key: String, val label: String, val autor: String) {
    CLASSICO("classico", "Linha", "O de sempre, com as suas cores"),
    PAPEL("papel", "Papel", "Marta, diagramadora de jornal"),
    CABINE("cabine", "Cabine", "Kenji, painel de avião"),
    RECREIO("recreio", "Recreio", "Bia, ilustradora infantil"),
    GRADE("grade", "Grade", "Ingrid, cartaz suíço");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: CLASSICO
    }
}

enum class Bg(val key: String, val label: String) {
    PRETO("preto", "Preto puro"),
    GRAFITE("grafite", "Grafite"),
    NOITE("noite", "Azul-noite");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: PRETO
    }
}

enum class FontChoice(val key: String, val label: String) {
    INTER("Inter", "Inter"),
    GROTESK("Space Grotesk", "Grotesk"),
    MONO("JetBrains Mono", "Mono"),
    SERIFA("Newsreader", "Serifa");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: INTER
    }
}

enum class TimeFont(val key: String, val label: String) {
    MONO("mono", "Monoespaçados"),
    IGUAL("igual", "Mesma fonte");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: MONO
    }
}

enum class ClockSize(val key: String, val label: String, val sp: Int) {
    P("P", "Pequeno", 34),
    M("M", "Médio", 46),
    G("G", "Grande", 74);

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: M
    }
}

enum class ClockPos(val key: String, val label: String) {
    ESQUERDA("esquerda", "Esquerda"),
    CENTRO("centro", "Centro");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: ESQUERDA
    }
}

enum class WeatherMode(val key: String, val label: String) {
    FAIXA("faixa", "Completo (topo, dias e avisos)"),
    LINHA("linha", "Topo e dias, sem avisos na lista"),
    AVISOS("avisos", "Só avisos de chuva/calor na lista");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: FAIXA
    }
}

enum class TopStripMode(val key: String, val label: String) {
    DIAS("dias", "Faixa de 7 dias"),
    CLIMA("clima", "Faixa de clima"),
    NENHUMA("nenhuma", "Nenhuma (só scroll)");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: DIAS
    }
}

enum class DayTapMode(val key: String, val label: String) {
    PULAR("pular", "Pular no scroll"),
    FILTRAR("filtrar", "Filtrar só o dia");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: PULAR
    }
}

enum class TlStyle(val key: String, val label: String) {
    LINHA("linha", "Linha e pontos"),
    LIMPO("limpo", "Só horários"),
    CARTOES("cartoes", "Cartões");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: LINHA
    }
}

enum class Density(val key: String, val label: String, val padDp: Int) {
    COMPACTA("compacta", "Compacto", 4),
    NORMAL("normal", "Normal", 7),
    FOLGADA("folgada", "Folgado", 11);

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: NORMAL
    }
}

enum class TomorrowMode(val key: String, val label: String) {
    NOITE("noite", "Só à noite"),
    SEMPRE("sempre", "Sempre");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: NOITE
    }
}

enum class FavMode(val key: String, val label: String) {
    NENHUM("nenhum", "Sem ícones"),
    NOMES("nomes", "3 nomes"),
    ICONES("icones", "5 ícones");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: NENHUM
    }
}

enum class SearchBarMode(val key: String, val label: String) {
    BARRA("barra", "Barra visível"),
    GESTO("gesto", "Só gesto");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: BARRA
    }
}

enum class DrawerFormat(val key: String, val label: String) {
    LISTA("lista", "Só nomes, sem ícones"),
    LISTA_ICONES("listaic", "Lista com ícones"),
    GRADE("grade", "Grade de ícones");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: LISTA
    }
}

enum class DrawerTab(val key: String, val label: String) {
    FAV("fav", "Favoritos"),
    TOP("top", "Mais abertos"),
    NEW("new", "Novos"),
    ALL("all", "Todos");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: FAV
    }
}

enum class LeftPanel(val key: String, val label: String) {
    DISCOVER("discover", "App do Google (Discover)"),
    NOTICIAS("noticias", "Nosso painel de notícias"),
    NADA("nada", "Nada");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: DISCOVER
    }
}

enum class HomeGestureAction(val key: String, val label: String) {
    NADA("nada", "Nada"),
    GAVETA("gaveta", "Gaveta de apps"),
    DISCOVER("discover", "Google (Discover)"),
    NOTICIAS("noticias", "Notícias"),
    NOTIFICACOES("notificacoes", "Notificações"),
    AJUSTES("ajustes", "Ajustes"),
    TRAVAR("travar", "Apagar tela"),
    CAMERA("camera", "Câmera");

    companion object {
        /** Opções mostradas nos Ajustes (serviço de acessibilidade removido para compatibilidade com Play Protect/HyperOS). */
        val available: List<HomeGestureAction>
            get() = entries.filter { it != TRAVAR }

        fun fromKey(k: String?, fallback: HomeGestureAction = NADA): HomeGestureAction {
            val found = entries.firstOrNull { it.key == k } ?: return fallback
            return if (found == TRAVAR) fallback else found
        }
    }
}

enum class DrawerGestureAction(val key: String, val label: String) {
    NADA("nada", "Nada"),
    FECHAR("fechar", "Voltar à home"),
    BUSCA("busca", "Focar busca"),
    DISCOVER("discover", "Google (Discover)"),
    NOTICIAS("noticias", "Notícias"),
    AJUSTES("ajustes", "Ajustes");

    companion object {
        fun fromKey(k: String?, fallback: DrawerGestureAction = NADA) =
            entries.firstOrNull { it.key == k } ?: fallback
    }
}

enum class IconStyle(val key: String, val label: String) {
    ORIGINAL("original", "Originais"),
    MONO("mono", "Monocromáticos"),
    PACOTE("pacote", "Pacote de ícones");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: ORIGINAL
    }
}

enum class IconColor(val key: String, val label: String) {
    BRANCO("branco", "Branco"),
    DESTAQUE("destaque", "Cor de destaque");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: BRANCO
    }
}

enum class IconBg(val key: String, val label: String) {
    NENHUM("nenhum", "Sem fundo"),
    CIRCULO("circulo", "Círculo");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: NENHUM
    }
}

enum class IconFallback(val key: String, val label: String) {
    LETRA("letra", "Desenho parecido ou letra"),
    CINZA("cinza", "Original em cinza");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: LETRA
    }
}

/** Ícone escolhido à mão para um app (segurar o app > Trocar ícone). */
enum class IconOverride(val key: String, val label: String) {
    ORIGINAL("original", "Original"),
    MONO("mono", "Monocromático"),
    LETRA("letra", "Letra inicial");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k }
    }
}

data class IcsFeed(
    val id: Long,
    val name: String,
    val url: String,
    val color: Int = 0xFF0078D4.toInt(),
    val enabled: Boolean = true
)

data class LauncherSettings(
    val tema: Tema = Tema.CLASSICO,
    /** Como a home estava antes de escolher um tema ("linha|densidade|relógio|posição"); volta ao escolher Linha. */
    val preTema: String = "",
    val accent: Accent = Accent.LARANJA,
    val bg: Bg = Bg.PRETO,
    val font: FontChoice = FontChoice.INTER,
    val timeFont: TimeFont = TimeFont.MONO,
    val clockSize: ClockSize = ClockSize.M,
    val clockPos: ClockPos = ClockPos.ESQUERDA,
    val weatherMode: WeatherMode = WeatherMode.FAIXA,
    val topStripMode: TopStripMode = TopStripMode.DIAS,
    val dayTapMode: DayTapMode = DayTapMode.PULAR,
    val autoCollapseMonth: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val agoraPulse: Boolean = true,
    val timelineEdgeFade: Boolean = true,
    val tlStyle: TlStyle = TlStyle.LINHA,
    val density: Density = Density.NORMAL,
    val pastHours: Int = 3,
    val groupNotifs: Boolean = true,
    val tomorrowMode: TomorrowMode = TomorrowMode.NOITE,
    val favMode: FavMode = FavMode.ICONES,
    val searchBarMode: SearchBarMode = SearchBarMode.BARRA,
    val drawerFormat: DrawerFormat = DrawerFormat.LISTA,
    val defaultDrawerTab: DrawerTab = DrawerTab.FAV,
    val openKeyboardOnDrawer: Boolean = false,
    val leftPanel: LeftPanel = LeftPanel.DISCOVER,
    val doubleTapLock: Boolean = false,
    val homeSwipeLeft: HomeGestureAction = HomeGestureAction.DISCOVER,
    val homeSwipeRight: HomeGestureAction = HomeGestureAction.NOTICIAS,
    val homeSwipeUp: HomeGestureAction = HomeGestureAction.GAVETA,
    val homeSwipeDown: HomeGestureAction = HomeGestureAction.NOTIFICACOES,
    /** "Apagar tela" (TRAVAR) saiu com o serviço de acessibilidade; o padrão agora é Nada. */
    val homeDoubleTap: HomeGestureAction = HomeGestureAction.NADA,
    val drawerSwipeDown: DrawerGestureAction = DrawerGestureAction.FECHAR,
    val drawerSwipeLeft: DrawerGestureAction = DrawerGestureAction.DISCOVER,
    val drawerSwipeRight: DrawerGestureAction = DrawerGestureAction.FECHAR,
    val drawerSwipeSwitchesTabs: Boolean = true,
    /** Botãozinho no topo da home que abre o Google Discover. */
    val discoverButton: Boolean = true,
    /** Notificações fixas (serviços do sistema, "em execução") ficam fora da linha do tempo. */
    val hideOngoingNotifs: Boolean = true,
    /** Deslizar notificação para a direita apaga (e para a esquerda arquiva). false = invertido. */
    val swipeRightDeletes: Boolean = true,
    /** Contatos favoritos (chave estável "contactId:últimos8dígitos"), na aba Favoritos. */
    val favoriteContacts: List<String> = emptyList(),
    /**
     * Rodapé da home, na ordem escolhida (máx. 5): "a:<pacote>" para app, "c:<id do contato>" para pessoa.
     * Independente dos favoritos da gaveta.
     */
    val dockItems: List<String> = emptyList(),
    val wizardDone: Boolean = false,
    val favoritePackages: List<String> = emptyList(),
    val selectedCalendarIds: Set<Long> = emptySet(),
    val calendarFilterConfigured: Boolean = false,
    val mutedNotifPackages: Set<String> = emptySet(),
    val enabledNewsSources: Set<String> = DEFAULT_NEWS_SOURCES,
    val icsFeeds: List<IcsFeed> = emptyList(),
    /** Personalização dos ícones dos apps. */
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    val iconColor: IconColor = IconColor.BRANCO,
    val iconBg: IconBg = IconBg.NENHUM,
    val iconFallback: IconFallback = IconFallback.LETRA,
    /** Pacote de ícones instalado usado no estilo PACOTE (nome do pacote do app de ícones). */
    val iconPack: String = "",
    /**
     * pacote -> ícone escolhido à mão; vale mais que o estilo geral.
     * Valores: "original", "mono", "letra", "g:<desenho>" ou "p:<pacote de ícones>|<drawable>".
     */
    val iconOverrides: Map<String, String> = emptyMap(),
    /** Modo fim de semana: relógio + 4 jogos no lugar da agenda e das notificações. */
    val weekendSchedule: WeekendSchedule = WeekendSchedule.MANUAL,
    val weekendStartMin: Int = 18 * 60,
    val weekendEndMin: Int = 22 * 60,
    /** Dias (Calendar.DAY_OF_WEEK) em que o modo começa, no agendamento "Do meu jeito". */
    val weekendDays: Set<Int> = setOf(java.util.Calendar.FRIDAY, java.util.Calendar.SATURDAY),
    val weekendForce: WeekendForce = WeekendForce.NONE,
    val weekendForceUntil: Long = 0L,
    /** Telefone e Câmera continuam à mão no modo fim de semana. */
    val weekendKeepEssentials: Boolean = true,
    /** Rodapé no modo fim de semana: igual à home ou só os ícones pequenos no canto. */
    val weekendFooter: WeekendFooter = WeekendFooter.CANTO,
    /** Imagem de fundo do sofá: 0 = sem imagem; senão, quando foi escolhida (recarrega ao trocar). */
    val weekendBgStamp: Long = 0L,
    /** Enquadramento da imagem: centro (0..1 na imagem) e zoom (1 = cobre a tela). */
    val weekendBgX: Float = 0.5f,
    val weekendBgY: Float = 0.5f,
    val weekendBgZoom: Float = 1f
) {
    companion object {
        val DEFAULT_NEWS_SOURCES = setOf("g1", "tecnoblog", "folha")
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("linha_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<LauncherSettings> = _state.asStateFlow()

    private fun load(): LauncherSettings {
        val favRaw = prefs.getString("favorite_packages", "") ?: ""
        val favs = favRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val calIds = (prefs.getStringSet("selected_calendar_ids", emptySet()) ?: emptySet())
            .mapNotNull { it.toLongOrNull() }
            .toSet()
        val muted = prefs.getStringSet("muted_notif_packages", emptySet()) ?: emptySet()
        val news = prefs.getStringSet("enabled_news_sources", LauncherSettings.DEFAULT_NEWS_SOURCES)
            ?: LauncherSettings.DEFAULT_NEWS_SOURCES
        val feeds = decodeIcsFeeds(prefs.getString("ics_feeds_json", null))

        return LauncherSettings(
            tema = Tema.fromKey(prefs.getString("tema", null)),
            preTema = prefs.getString("pre_tema", "") ?: "",
            accent = Accent.fromKey(prefs.getString("accent", null)),
            bg = Bg.fromKey(prefs.getString("bg", null)),
            font = FontChoice.fromKey(prefs.getString("font", null)),
            timeFont = TimeFont.fromKey(prefs.getString("time_font", null)),
            clockSize = ClockSize.fromKey(prefs.getString("clock_size", null)),
            clockPos = ClockPos.fromKey(prefs.getString("clock_pos", null)),
            weatherMode = WeatherMode.fromKey(prefs.getString("weather_mode", null)),
            topStripMode = TopStripMode.fromKey(prefs.getString("top_strip_mode", null)),
            dayTapMode = DayTapMode.fromKey(prefs.getString("day_tap_mode", null)),
            autoCollapseMonth = prefs.getBoolean("auto_collapse_month", true),
            hapticsEnabled = prefs.getBoolean("haptics_enabled", true),
            agoraPulse = prefs.getBoolean("agora_pulse", true),
            timelineEdgeFade = prefs.getBoolean("timeline_edge_fade", true),
            tlStyle = TlStyle.fromKey(prefs.getString("tl_style", null)),
            density = Density.fromKey(prefs.getString("density", null)),
            pastHours = prefs.getInt("past_hours", 3).coerceIn(1, 12),
            groupNotifs = prefs.getBoolean("group_notifs", true),
            tomorrowMode = TomorrowMode.fromKey(prefs.getString("tomorrow_mode", null)),
            favMode = FavMode.fromKey(prefs.getString("fav_mode", FavMode.ICONES.key)),
            searchBarMode = SearchBarMode.fromKey(prefs.getString("search_bar_mode", null)),
            drawerFormat = DrawerFormat.fromKey(prefs.getString("drawer_format", null)).let { f ->
                // 0.12.0 trocava a gaveta para "Lista A-Z" (sem ícones) ao escolher Papel, Cabine ou Grade.
                // Na 0.12.1 o tema não mexe mais na gaveta; quem caiu nisso volta a ter ícones.
                val tema = prefs.getString("tema", null)
                // Vale uma vez só: quem depois escolher "Só nomes" de propósito não é desfeito.
                if (prefs.getBoolean("fix_0121_gaveta", false)) f
                else {
                    val conserta = tema != null && tema != "classico" && f == DrawerFormat.LISTA
                    prefs.edit().putBoolean("fix_0121_gaveta", true)
                        .apply { if (conserta) putString("drawer_format", DrawerFormat.LISTA_ICONES.key) }.apply()
                    if (conserta) DrawerFormat.LISTA_ICONES else f
                }
            },
            defaultDrawerTab = DrawerTab.fromKey(prefs.getString("default_drawer_tab", null)),
            openKeyboardOnDrawer = prefs.getBoolean("open_keyboard_drawer", false),
            leftPanel = LeftPanel.fromKey(prefs.getString("left_panel", null)),
            doubleTapLock = false,
            homeSwipeLeft = HomeGestureAction.fromKey(prefs.getString("home_swipe_left", null), HomeGestureAction.DISCOVER),
            homeSwipeRight = HomeGestureAction.fromKey(prefs.getString("home_swipe_right", null), HomeGestureAction.NOTICIAS),
            homeSwipeUp = HomeGestureAction.fromKey(prefs.getString("home_swipe_up", null), HomeGestureAction.GAVETA),
            homeSwipeDown = HomeGestureAction.fromKey(prefs.getString("home_swipe_down", null), HomeGestureAction.NOTIFICACOES),
            homeDoubleTap = HomeGestureAction.fromKey(prefs.getString("home_double_tap", null), HomeGestureAction.NADA),
            drawerSwipeDown = DrawerGestureAction.fromKey(prefs.getString("drawer_swipe_down", null), DrawerGestureAction.FECHAR),
            drawerSwipeLeft = DrawerGestureAction.fromKey(prefs.getString("drawer_swipe_left", null), DrawerGestureAction.DISCOVER),
            drawerSwipeRight = DrawerGestureAction.fromKey(prefs.getString("drawer_swipe_right", null), DrawerGestureAction.FECHAR),
            drawerSwipeSwitchesTabs = prefs.getBoolean("drawer_swipe_switches_tabs", true),
            discoverButton = prefs.getBoolean("discover_button", true),
            hideOngoingNotifs = prefs.getBoolean("hide_ongoing_notifs", true),
            swipeRightDeletes = prefs.getBoolean("swipe_right_deletes", true),
            dockItems = loadDockItems(favs),
            favoriteContacts = (prefs.getString("favorite_contacts", "") ?: "")
                .split(',').map { it.trim().substringBefore(':') }.filter { it.isNotEmpty() }.distinct(),
            wizardDone = prefs.getBoolean("wizard_done", false),
            favoritePackages = favs,
            selectedCalendarIds = calIds,
            calendarFilterConfigured = prefs.getBoolean("calendar_filter_configured", false),
            mutedNotifPackages = muted.toSet(),
            enabledNewsSources = news.toSet(),
            icsFeeds = feeds,
            iconStyle = IconStyle.fromKey(prefs.getString("icon_style", null)),
            iconColor = IconColor.fromKey(prefs.getString("icon_color", null)),
            iconBg = IconBg.fromKey(prefs.getString("icon_bg", null)),
            iconFallback = IconFallback.fromKey(prefs.getString("icon_fallback", null)),
            iconOverrides = (prefs.getString("icon_overrides", "") ?: "").split(',')
                .mapNotNull { pair ->
                    val pkg = pair.substringBefore('=').trim()
                    val ov = pair.substringAfter('=', "").trim()
                    if (pkg.isEmpty() || ov.isEmpty()) null else pkg to ov
                }.toMap(),
            iconPack = prefs.getString("icon_pack", "") ?: "",
            weekendSchedule = WeekendSchedule.fromKey(prefs.getString("weekend_schedule", null)),
            weekendStartMin = prefs.getInt("weekend_start_min", 18 * 60).coerceIn(0, 1439),
            weekendEndMin = prefs.getInt("weekend_end_min", 22 * 60).coerceIn(0, 1439),
            weekendDays = (prefs.getStringSet("weekend_days", null)
                ?: setOf(java.util.Calendar.FRIDAY, java.util.Calendar.SATURDAY).map { it.toString() }.toSet())
                .mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet(),
            weekendForce = WeekendForce.entries.getOrElse(prefs.getInt("weekend_force", 0)) { WeekendForce.NONE },
            weekendForceUntil = prefs.getLong("weekend_force_until", 0L),
            weekendKeepEssentials = prefs.getBoolean("weekend_keep_essentials", true),
            weekendFooter = WeekendFooter.fromKey(prefs.getString("weekend_footer", null)),
            weekendBgStamp = prefs.getLong("weekend_bg_stamp", 0L),
            weekendBgX = prefs.getFloat("weekend_bg_x", 0.5f),
            weekendBgY = prefs.getFloat("weekend_bg_y", 0.5f),
            weekendBgZoom = prefs.getFloat("weekend_bg_zoom", 1f)
        )
    }

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val next = transform(_state.value)
        _state.value = next
        save(next)
    }

    /**
     * "Voltar às sugestões visuais": só a aparência volta ao padrão. Rodapé, gestos,
     * notificações, agendas e modo fim de semana ficam como a pessoa deixou.
     */
    fun resetVisualDefaults() {
        val d = LauncherSettings()
        update { cur ->
            cur.copy(
                tema = d.tema,
                accent = d.accent,
                bg = d.bg,
                font = d.font,
                timeFont = d.timeFont,
                clockSize = d.clockSize,
                clockPos = d.clockPos,
                weatherMode = d.weatherMode,
                topStripMode = d.topStripMode,
                tlStyle = d.tlStyle,
                density = d.density,
                agoraPulse = d.agoraPulse,
                timelineEdgeFade = d.timelineEdgeFade,
                drawerFormat = d.drawerFormat,
                iconStyle = d.iconStyle,
                iconColor = d.iconColor,
                iconBg = d.iconBg,
                iconFallback = d.iconFallback
            )
        }
    }

    private fun save(s: LauncherSettings) {
        prefs.edit()
            .putString("tema", s.tema.key)
            .putString("pre_tema", s.preTema)
            .putString("accent", s.accent.key)
            .putString("bg", s.bg.key)
            .putString("font", s.font.key)
            .putString("time_font", s.timeFont.key)
            .putString("clock_size", s.clockSize.key)
            .putString("clock_pos", s.clockPos.key)
            .putString("weather_mode", s.weatherMode.key)
            .putString("top_strip_mode", s.topStripMode.key)
            .putString("day_tap_mode", s.dayTapMode.key)
            .putBoolean("auto_collapse_month", s.autoCollapseMonth)
            .putBoolean("haptics_enabled", s.hapticsEnabled)
            .putBoolean("agora_pulse", s.agoraPulse)
            .putBoolean("timeline_edge_fade", s.timelineEdgeFade)
            .putString("tl_style", s.tlStyle.key)
            .putString("density", s.density.key)
            .putInt("past_hours", s.pastHours)
            .putBoolean("group_notifs", s.groupNotifs)
            .putString("tomorrow_mode", s.tomorrowMode.key)
            .putString("fav_mode", s.favMode.key)
            .putString("search_bar_mode", s.searchBarMode.key)
            .putString("drawer_format", s.drawerFormat.key)
            .putString("default_drawer_tab", s.defaultDrawerTab.key)
            .putBoolean("open_keyboard_drawer", s.openKeyboardOnDrawer)
            .putString("left_panel", s.leftPanel.key)
            .putBoolean("double_tap_lock", s.homeDoubleTap == HomeGestureAction.TRAVAR)
            .putString("home_swipe_left", s.homeSwipeLeft.key)
            .putString("home_swipe_right", s.homeSwipeRight.key)
            .putString("home_swipe_up", s.homeSwipeUp.key)
            .putString("home_swipe_down", s.homeSwipeDown.key)
            .putString("home_double_tap", s.homeDoubleTap.key)
            .putString("drawer_swipe_down", s.drawerSwipeDown.key)
            .putString("drawer_swipe_left", s.drawerSwipeLeft.key)
            .putString("drawer_swipe_right", s.drawerSwipeRight.key)
            .putBoolean("drawer_swipe_switches_tabs", s.drawerSwipeSwitchesTabs)
            .putBoolean("discover_button", s.discoverButton)
            .putBoolean("hide_ongoing_notifs", s.hideOngoingNotifs)
            .putBoolean("swipe_right_deletes", s.swipeRightDeletes)
            .putString("favorite_contacts", s.favoriteContacts.joinToString(","))
            .putString("dock_items", s.dockItems.joinToString(","))
            .putBoolean("wizard_done", s.wizardDone)
            .putString("favorite_packages", s.favoritePackages.joinToString(","))
            .putStringSet("selected_calendar_ids", s.selectedCalendarIds.map { it.toString() }.toSet())
            .putBoolean("calendar_filter_configured", s.calendarFilterConfigured)
            .putStringSet("muted_notif_packages", s.mutedNotifPackages)
            .putStringSet("enabled_news_sources", s.enabledNewsSources)
            .putString("ics_feeds_json", encodeIcsFeeds(s.icsFeeds))
            .putString("icon_style", s.iconStyle.key)
            .putString("icon_color", s.iconColor.key)
            .putString("icon_bg", s.iconBg.key)
            .putString("icon_fallback", s.iconFallback.key)
            .putString("icon_pack", s.iconPack)
            .putString("icon_overrides", s.iconOverrides.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putString("weekend_schedule", s.weekendSchedule.key)
            .putInt("weekend_start_min", s.weekendStartMin)
            .putInt("weekend_end_min", s.weekendEndMin)
            .putStringSet("weekend_days", s.weekendDays.map { it.toString() }.toSet())
            .putInt("weekend_force", s.weekendForce.ordinal)
            .putLong("weekend_force_until", s.weekendForceUntil)
            .putBoolean("weekend_keep_essentials", s.weekendKeepEssentials)
            .putString("weekend_footer", s.weekendFooter.key)
            .putLong("weekend_bg_stamp", s.weekendBgStamp)
            .putFloat("weekend_bg_x", s.weekendBgX)
            .putFloat("weekend_bg_y", s.weekendBgY)
            .putFloat("weekend_bg_zoom", s.weekendBgZoom)
            .apply()
    }

    /** Primeira vez: monta o rodapé com o que já aparecia (pessoas da v0.7.3 + primeiros favoritos). */
    private fun loadDockItems(favs: List<String>): List<String> {
        val raw = prefs.getString("dock_items", null)
        if (raw != null) return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(5)
        val people = (prefs.getString("dock_contacts", "") ?: "").split(',')
            .map { it.trim() }.filter { it.isNotEmpty() }.map { "c:$it" }
        return (people + favs.map { "a:$it" }).distinct().take(5)
    }

    private fun decodeIcsFeeds(raw: String?): List<IcsFeed> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    val name = obj.optString("name", "").trim()
                    val url = obj.optString("url", "").trim()
                    if (id == 0L || name.isEmpty() || url.isEmpty()) continue
                    add(
                        IcsFeed(
                            id = id,
                            name = name,
                            url = url,
                            color = obj.optInt("color", 0xFF0078D4.toInt()),
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun encodeIcsFeeds(feeds: List<IcsFeed>): String {
        val arr = JSONArray()
        for (f in feeds) {
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("url", f.url)
                    .put("color", f.color)
                    .put("enabled", f.enabled)
            )
        }
        return arr.toString()
    }
}

/**
 * Escolher um tema também arruma a home do jeito de quem o desenhou.
 * A gaveta (ícones, lista ou grade) e os ícones ficam como a pessoa deixou.
 */
fun LauncherSettings.withTema(t: Tema): LauncherSettings {
    // Tocar de novo no tema que já está não desfaz o que a pessoa ajustou nele.
    if (t == tema) return this
    // Guarda como a pessoa tinha deixado a home (só na primeira troca saindo do Linha).
    val snap = if (tema == Tema.CLASSICO) listOf(tlStyle.key, density.key, clockSize.key, clockPos.key).joinToString("|") else preTema
    return when (t) {
        Tema.CLASSICO -> {
            val p = preTema.split("|")
            if (p.size == 4) copy(
                tema = t, preTema = "",
                tlStyle = TlStyle.fromKey(p[0]), density = Density.fromKey(p[1]),
                clockSize = ClockSize.fromKey(p[2]), clockPos = ClockPos.fromKey(p[3])
            ) else copy(tema = t)
        }
        Tema.PAPEL -> copy(tema = t, preTema = snap, tlStyle = TlStyle.LIMPO, density = Density.NORMAL, clockSize = ClockSize.G, clockPos = ClockPos.ESQUERDA)
        Tema.CABINE -> copy(tema = t, preTema = snap, tlStyle = TlStyle.CARTOES, density = Density.COMPACTA, clockSize = ClockSize.M, clockPos = ClockPos.ESQUERDA)
        Tema.RECREIO -> copy(tema = t, preTema = snap, tlStyle = TlStyle.CARTOES, density = Density.FOLGADA, clockSize = ClockSize.G, clockPos = ClockPos.ESQUERDA)
        Tema.GRADE -> copy(tema = t, preTema = snap, tlStyle = TlStyle.LIMPO, density = Density.FOLGADA, clockSize = ClockSize.G, clockPos = ClockPos.ESQUERDA)
    }
}
