package dev.javaijafoi.linha.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.DisplayMetrics
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPackInfo(val packageName: String, val label: String)

/** Desenho de um pacote. [mono] = desenho de uma cor só (ex.: Arcticons), que o Linha pode pintar. */
class PackIcon(val bitmap: ImageBitmap, val mono: Boolean)

/**
 * Pacotes de ícones no padrão ADW/Nova (Arcticons, Lawnicons, Delta e milhares de outros).
 * Lê o appfilter.xml do pacote: "ComponentInfo{app/atividade}" -> nome do desenho.
 */
class IconPackRepo(private val context: Context) {
    private val pm = context.packageManager

    private class Pack(
        val res: Resources,
        val byComponent: Map<String, String>,
        val byPackage: Map<String, String>,
        val drawables: List<String>
    )

    private val packs = mutableMapOf<String, Pack?>()
    private val bitmaps = object : LruCache<String, PackIcon>(400) {}

    fun installedPacks(): List<IconPackInfo> {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME"
        )
        return actions.flatMap { action ->
            try {
                pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
            } catch (_: Throwable) {
                emptyList()
            }
        }
            .map { it.activityInfo.packageName to (it.loadLabel(pm)?.toString() ?: it.activityInfo.packageName) }
            .distinctBy { it.first }
            .filter { it.first != context.packageName }
            .map { IconPackInfo(it.first, it.second) }
            .sortedBy { it.label.lowercase() }
    }

    private fun pack(packPkg: String): Pack? = synchronized(packs) {
        if (packs.containsKey(packPkg)) return packs[packPkg]
        val loaded = try {
            loadPack(packPkg)
        } catch (_: Throwable) {
            null
        }
        packs[packPkg] = loaded
        loaded
    }

    private fun openXml(res: Resources, packPkg: String, name: String): XmlPullParser? {
        val id = res.getIdentifier(name, "xml", packPkg)
        if (id != 0) return res.getXml(id)
        return try {
            val stream = res.assets.open("$name.xml")
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadPack(packPkg: String): Pack? {
        val res = pm.getResourcesForApplication(packPkg)
        val byComponent = HashMap<String, String>()
        val byPackage = HashMap<String, String>()
        openXml(res, packPkg, "appfilter")?.let { p ->
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name == "item") {
                    val comp = p.getAttributeValue(null, "component")
                    val drawable = p.getAttributeValue(null, "drawable")
                    if (comp != null && !drawable.isNullOrBlank()) {
                        val inner = comp.substringAfter("ComponentInfo{", "").substringBefore("}")
                        if (inner.contains('/')) {
                            val pkg = inner.substringBefore('/')
                            var cls = inner.substringAfter('/')
                            if (cls.startsWith(".")) cls = pkg + cls
                            byComponent.putIfAbsent("$pkg/$cls", drawable)
                            byPackage.putIfAbsent(pkg, drawable)
                        }
                    }
                }
                ev = p.next()
            }
        }
        // Lista completa para a galeria (drawable.xml), senão os do appfilter.
        val all = LinkedHashSet<String>()
        openXml(res, packPkg, "drawable")?.let { p ->
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name == "item") {
                    p.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let { all.add(it) }
                }
                ev = p.next()
            }
        }
        if (all.isEmpty()) all.addAll(byComponent.values)
        if (byComponent.isEmpty() && all.isEmpty()) return null
        return Pack(res, byComponent, byPackage, all.toList())
    }

    /** Nome do desenho do pacote para este app, ou null se o pacote não cobre o app. */
    fun drawableFor(packPkg: String, entry: AppEntry): String? {
        val p = pack(packPkg) ?: return null
        return p.byComponent["${entry.packageName}/${entry.activityName}"] ?: p.byPackage[entry.packageName]
    }

    fun drawables(packPkg: String): List<String> = pack(packPkg)?.drawables.orEmpty()

    fun cached(packPkg: String, name: String): PackIcon? = bitmaps.get("$packPkg|$name")

    /** Carrega o desenho (fora da thread principal). */
    suspend fun bitmap(packPkg: String, name: String): PackIcon? = withContext(Dispatchers.IO) {
        val key = "$packPkg|$name"
        bitmaps.get(key)?.let { return@withContext it }
        val p = pack(packPkg) ?: return@withContext null
        try {
            val id = p.res.getIdentifier(name, "drawable", packPkg)
            if (id == 0) return@withContext null
            val d = p.res.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXHIGH, null) ?: return@withContext null
            val size = 144
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, size, size)
            d.draw(Canvas(bmp))
            PackIcon(bmp.asImageBitmap(), isOneColor(bmp)).also { bitmaps.put(key, it) }
        } catch (_: Throwable) {
            null
        }
    }

    /** Quase todos os pixels visíveis sem cor (cinza/branco)? */
    private fun isOneColor(bmp: Bitmap): Boolean {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        var opaque = 0
        var colored = 0
        for (c in px) {
            if ((c ushr 24) < 60) continue
            opaque++
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            if (maxOf(r, g, b) - minOf(r, g, b) > 40) colored++
        }
        return opaque > 0 && colored * 100 < opaque * 3
    }

    fun forget(packPkg: String) {
        synchronized(packs) { packs.remove(packPkg) }
    }
}
