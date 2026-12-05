package dev.javaijafoi.linha.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import dev.javaijafoi.linha.data.normalizeSearchText

/** Um desenho da galeria do Linha: chave salva nos Ajustes, nome para busca e palavras que o identificam. */
class Glyph(val key: String, val name: String, val icon: ImageVector, val words: List<String>)

private fun g(key: String, name: String, icon: ImageVector, vararg words: String) =
    Glyph(key, name, icon, words.map { normalizeSearchText(it) })

/** Galeria de desenhos (Material Symbols, Apache 2.0), todos de uma cor. */
val GLYPHS: List<Glyph> = listOf(
    g("camera", "Câmera", Icons.Outlined.PhotoCamera, "camera", "câmera", "cam", "snap"),
    g("phone", "Telefone", Icons.Outlined.Call, "telefone", "phone", "discador", "dialer", "ligar", "chamada"),
    g("sms", "Mensagens", Icons.Outlined.Sms, "mensagens", "messages", "sms", "mms"),
    g("chat", "Conversa", Icons.Outlined.Chat, "whatsapp", "chat", "conversa", "signal"),
    g("forum", "Grupo", Icons.Outlined.Forum, "discord", "slack", "teams", "forum"),
    g("send", "Enviar", Icons.Outlined.Send, "telegram", "enviar"),
    g("mail", "E-mail", Icons.Outlined.Email, "gmail", "email", "e-mail", "mail", "outlook", "correio"),
    g("globe", "Navegador", Icons.Outlined.Language, "chrome", "navegador", "browser", "firefox", "edge", "opera", "brave", "internet", "samsung internet"),
    g("search", "Busca", Icons.Outlined.Search, "google", "busca", "pesquisa", "search"),
    g("map", "Mapa", Icons.Outlined.Map, "maps", "mapa", "mapas"),
    g("nav", "Navegação", Icons.Outlined.Navigation, "waze", "gps", "navegacao"),
    g("place", "Local", Icons.Outlined.Place, "local", "localizacao", "places"),
    g("car", "Carro", Icons.Outlined.DirectionsCar, "uber", "99", "carro", "car", "cabify", "indrive"),
    g("bus", "Ônibus", Icons.Outlined.DirectionsBus, "onibus", "bus", "moovit", "sptrans", "transporte"),
    g("flight", "Avião", Icons.Outlined.Flight, "latam", "gol", "azul", "voo", "flight", "airbnb", "booking", "viagem"),
    g("music", "Música", Icons.Outlined.MusicNote, "spotify", "music", "musica", "deezer", "youtube music", "tidal", "amazon music"),
    g("headphones", "Fones", Icons.Outlined.Headphones, "fone", "buds", "earbuds", "headphones", "audio"),
    g("podcast", "Podcast", Icons.Outlined.Podcasts, "podcast", "podcasts", "pocket casts"),
    g("radio", "Rádio", Icons.Outlined.Radio, "radio", "fm"),
    g("mic", "Gravador", Icons.Outlined.Mic, "gravador", "recorder", "voz", "voice"),
    g("play", "Vídeo", Icons.Outlined.PlayCircle, "youtube", "video", "videos", "netflix", "prime video", "disney", "max", "globoplay", "twitch", "player"),
    g("tv", "TV", Icons.Outlined.Tv, "tv", "televisao", "smartthings", "chromecast"),
    g("movie", "Filme", Icons.Outlined.Movie, "filme", "cinema", "ingresso"),
    g("photo", "Fotos", Icons.Outlined.Image, "galeria", "gallery", "fotos", "photos", "imagens"),
    g("calendar", "Agenda", Icons.Outlined.CalendarMonth, "agenda", "calendar", "calendario"),
    g("alarm", "Relógio", Icons.Outlined.Alarm, "relogio", "clock", "alarme", "despertador"),
    g("timer", "Timer", Icons.Outlined.Timer, "timer", "cronometro", "pomodoro"),
    g("settings", "Ajustes", Icons.Outlined.Settings, "configuracoes", "settings", "ajustes", "config"),
    g("folder", "Arquivos", Icons.Outlined.Folder, "arquivos", "files", "gerenciador", "file manager"),
    g("cloud", "Nuvem", Icons.Outlined.Cloud, "drive", "nuvem", "cloud", "onedrive", "dropbox", "icloud"),
    g("download", "Download", Icons.Outlined.Download, "download", "downloads", "baixar"),
    g("note", "Notas", Icons.Outlined.StickyNote2, "notas", "notes", "keep", "bloco", "anotacoes", "notion", "obsidian"),
    g("doc", "Documento", Icons.Outlined.Description, "docs", "documentos", "word", "pdf", "acrobat"),
    g("table", "Planilha", Icons.Outlined.TableChart, "sheets", "planilha", "excel"),
    g("slides", "Apresentação", Icons.Outlined.Slideshow, "slides", "powerpoint", "apresentacao"),
    g("checklist", "Tarefas", Icons.Outlined.Checklist, "tarefas", "tasks", "todo", "to do", "lista", "trello"),
    g("calc", "Calculadora", Icons.Outlined.Calculate, "calculadora", "calculator"),
    g("contacts", "Contatos", Icons.Outlined.Contacts, "contatos", "contacts", "pessoas"),
    g("person", "Pessoa", Icons.Outlined.Person, "perfil", "conta", "account", "linkedin"),
    g("bank", "Banco", Icons.Outlined.AccountBalance, "nubank", "banco", "itau", "bradesco", "inter", "caixa", "santander", "bb", "c6", "sicoob", "sicredi", "next", "pan"),
    g("card", "Cartão", Icons.Outlined.CreditCard, "cartao", "card", "credito", "wallet", "carteira"),
    g("pay", "Pagamento", Icons.Outlined.Payments, "picpay", "mercado pago", "pix", "pagamento", "paypal"),
    g("savings", "Poupança", Icons.Outlined.Savings, "poupanca", "investimento", "rico", "xp", "btg", "corretora"),
    g("bag", "Compras", Icons.Outlined.ShoppingBag, "mercado livre", "amazon", "shopee", "shein", "magalu", "aliexpress", "compras", "shopping", "americanas", "temu"),
    g("cart", "Mercado", Icons.Outlined.ShoppingCart, "mercado", "supermercado", "carrinho"),
    g("store", "Loja", Icons.Outlined.Storefront, "play store", "loja", "store", "galaxy store", "app store"),
    g("food", "Comida", Icons.Outlined.Fastfood, "ifood", "rappi", "comida", "delivery", "mcdonalds", "burger"),
    g("restaurant", "Restaurante", Icons.Outlined.Restaurant, "restaurante", "receitas", "tudo gostoso"),
    g("coffee", "Café", Icons.Outlined.LocalCafe, "cafe", "starbucks", "coffee"),
    g("shipping", "Entrega", Icons.Outlined.LocalShipping, "correios", "rastreio", "entrega", "loggi"),
    g("receipt", "Nota fiscal", Icons.Outlined.ReceiptLong, "nota fiscal", "recibo", "boleto"),
    g("news", "Notícias", Icons.Outlined.Newspaper, "noticias", "news", "g1", "folha", "jornal", "estadao", "uol"),
    g("book", "Livro", Icons.Outlined.MenuBook, "kindle", "livro", "livros", "books", "leitura", "biblia"),
    g("school", "Estudo", Icons.Outlined.School, "escola", "estudo", "duolingo", "curso", "alura", "classroom", "faculdade"),
    g("translate", "Tradutor", Icons.Outlined.Translate, "tradutor", "translate", "traducao"),
    g("work", "Trabalho", Icons.Outlined.Work, "trabalho", "work", "empresa"),
    g("video_call", "Videochamada", Icons.Outlined.VideoCall, "meet", "zoom", "duo", "videochamada", "facetime"),
    g("camera_alt", "Instagram", Icons.Outlined.CameraAlt, "instagram", "threads"),
    g("people", "Social", Icons.Outlined.Group, "facebook", "social", "comunidade"),
    g("tag", "Hashtag", Icons.Outlined.Tag, "x", "twitter", "bluesky", "mastodon"),
    g("heart", "Favorito", Icons.Outlined.FavoriteBorder, "tinder", "bumble", "favorito", "amor"),
    g("star", "Estrela", Icons.Outlined.StarBorder, "estrela", "star", "favoritos"),
    g("games", "Jogos", Icons.Outlined.SportsEsports, "jogo", "jogos", "game", "games", "steam", "xbox", "playstation"),
    g("extension", "Extra", Icons.Outlined.Extension, "puzzle", "extensao", "plugin"),
    g("fitness", "Academia", Icons.Outlined.FitnessCenter, "academia", "gym", "treino", "smartfit"),
    g("run", "Corrida", Icons.Outlined.DirectionsRun, "strava", "corrida", "run", "passos", "fit"),
    g("heart_monitor", "Saúde", Icons.Outlined.MonitorHeart, "saude", "health", "samsung health", "mi fitness", "zepp", "fitbit"),
    g("medication", "Remédio", Icons.Outlined.Medication, "remedio", "farmacia", "drogasil", "medicamento"),
    g("hospital", "Hospital", Icons.Outlined.LocalHospital, "hospital", "plano de saude", "unimed", "sus", "medico"),
    g("spa", "Meditação", Icons.Outlined.SelfImprovement, "meditacao", "calm", "headspace", "yoga"),
    g("pets", "Pets", Icons.Outlined.Pets, "pet", "pets", "petz", "cachorro", "gato"),
    g("sun", "Clima", Icons.Outlined.WbSunny, "clima", "tempo", "weather", "previsao"),
    g("flash", "Lanterna", Icons.Outlined.FlashlightOn, "lanterna", "flashlight", "torch"),
    g("qr", "QR code", Icons.Outlined.QrCodeScanner, "qr", "scanner", "leitor", "lens"),
    g("lock", "Senhas", Icons.Outlined.Lock, "senha", "senhas", "password", "bitwarden", "1password", "autenticador", "authenticator"),
    g("shield", "Segurança", Icons.Outlined.Shield, "seguranca", "security", "antivirus", "vpn"),
    g("wifi", "Wi-Fi", Icons.Outlined.Wifi, "wifi", "rede", "roteador"),
    g("bluetooth", "Bluetooth", Icons.Outlined.Bluetooth, "bluetooth"),
    g("watch", "Relógio inteligente", Icons.Outlined.Watch, "watch", "wear", "smartwatch", "band"),
    g("smartphone", "Celular", Icons.Outlined.Smartphone, "celular", "telefone", "meu celular", "operadora", "tim", "vivo", "claro", "oi"),
    g("home", "Casa", Icons.Outlined.Home, "casa", "home", "alexa", "smart home"),
    g("bulb", "Ideia", Icons.Outlined.Lightbulb, "ideia", "lampada", "dicas"),
    g("brush", "Desenho", Icons.Outlined.Brush, "desenho", "pintura", "canva", "editor"),
    g("palette", "Temas", Icons.Outlined.Palette, "temas", "themes", "papel de parede", "wallpaper"),
    g("code", "Código", Icons.Outlined.Code, "codigo", "code", "github", "dev"),
    g("terminal", "Terminal", Icons.Outlined.Terminal, "terminal", "termux", "shell"),
    g("explore", "Descobrir", Icons.Outlined.Explore, "discover", "descobrir", "explorar"),
    g("event", "Evento", Icons.Outlined.Event, "evento", "eventos", "sympla"),
    g("bookmark", "Salvos", Icons.Outlined.BookmarkBorder, "salvos", "bookmark", "pocket"),
    g("print", "Impressora", Icons.Outlined.Print, "impressora", "print", "hp"),
    g("share", "Compartilhar", Icons.Outlined.Share, "compartilhar", "share", "nearby"),
    g("science", "Ciência", Icons.Outlined.Science, "ciencia", "laboratorio"),
    g("eco", "Natureza", Icons.Outlined.Eco, "natureza", "planta", "eco"),
    g("android", "Android", Icons.Outlined.Android, "android", "sistema"),
    g("apps", "Apps", Icons.Outlined.Apps, "apps", "aplicativos"),
    g("rocket", "Foguete", Icons.Outlined.RocketLaunch, "foguete", "rocket", "boost"),
)

private val GLYPH_BY_KEY = GLYPHS.associateBy { it.key }

fun glyphByKey(key: String): Glyph? = GLYPH_BY_KEY[key]

/** Tenta adivinhar um desenho pelo nome do app ("Câmera" -> câmera). */
fun guessGlyph(label: String): Glyph? {
    val l = normalizeSearchText(label)
    if (l.isEmpty()) return null
    val tokens = l.split(' ', '-', '.', ':').filter { it.isNotEmpty() }.toSet()
    // 1) palavra inteira do nome; 2) nome começa com a palavra (ex.: "nubank" em "nubank empresas").
    GLYPHS.firstOrNull { gl -> gl.words.any { w -> w == l } }?.let { return it }
    GLYPHS.firstOrNull { gl -> gl.words.any { w -> (' ' in w && l.contains(w)) || w in tokens } }?.let { return it }
    return GLYPHS.firstOrNull { gl -> gl.words.any { w -> w.length >= 5 && l.startsWith(w) } }
}

fun searchGlyphs(query: String): List<Glyph> {
    val q = normalizeSearchText(query)
    if (q.isEmpty()) return GLYPHS
    return GLYPHS.filter { gl -> normalizeSearchText(gl.name).contains(q) || gl.words.any { it.contains(q) } }
}
