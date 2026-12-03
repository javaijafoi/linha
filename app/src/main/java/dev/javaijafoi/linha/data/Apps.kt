package dev.javaijafoi.linha.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.util.DisplayMetrics
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val normalizedLabel: String,
    val installTimeMs: Long,
    val openCount: Int,
    val icon: ImageBitmap? = null,
    /** Camada monocromática do ícone (Android 13+), só a forma; a cor vem do Linha. */
    val mono: ImageBitmap? = null
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)
}

fun normalizeSearchText(input: String): String {
    val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
    // Tira acentos, emojis e símbolos ("❤️❤️ Helena" vira "helena").
    val skip = setOf(
        Character.NON_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(),
        Character.SURROGATE.toInt(),
        Character.OTHER_SYMBOL.toInt(),
        Character.FORMAT.toInt(),
        Character.PRIVATE_USE.toInt()
    )
    return buildString(decomposed.length) {
        for (ch in decomposed) {
            if (Character.getType(ch) !in skip) {
                append(ch.lowercaseChar())
            }
        }
    }.trim().replace(Regex("\\s+"), " ")
}

class AppsRepo(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pm = context.packageManager
    private val prefs = context.getSharedPreferences("linha_app_counts", Context.MODE_PRIVATE)
    private val iconCache = mutableMapOf<String, ImageBitmap>()
    private val monoCache = mutableMapOf<String, ImageBitmap?>()

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
    }

    init {
        try {
            launcherApps?.registerCallback(callback)
        } catch (_: Throwable) {
        }
        reload()
    }

    fun reload() {
        scope.launch {
            val list = queryInstalledApps()
            _apps.value = list
            // Load missing icons in background and update once done
            var updated = false
            val withIcons = list.map { app ->
                var icon = iconCache[app.packageName]
                if (icon == null) {
                    icon = loadIcon(app)
                    if (icon != null) {
                        iconCache[app.packageName] = icon
                        updated = true
                    }
                }
                val mono = if (monoCache.containsKey(app.packageName)) {
                    monoCache[app.packageName]
                } else {
                    loadMono(app).also {
                        monoCache[app.packageName] = it
                        if (it != null) updated = true
                    }
                }
                app.copy(icon = icon, mono = mono)
            }
            if (updated) {
                _apps.value = withIcons
            }
        }
    }

    private fun queryInstalledApps(): List<AppEntry> {
        val myPkg = context.packageName
        val user = Process.myUserHandle()
        val activities = try {
            launcherApps?.getActivityList(null, user).orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }

        val entries = activities
            .filter { it.componentName.packageName != myPkg }
            .sortedBy { if (it.componentName.className.contains("VoiceSearch", ignoreCase = true)) 1 else 0 }
            .distinctBy { it.componentName.packageName }
            .map { info ->
                val pkg = info.componentName.packageName
                val label = info.label?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val installTime = try {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).firstInstallTime
                } catch (_: Throwable) {
                    0L
                }
                val count = prefs.getInt(pkg, 0)
                AppEntry(
                    packageName = pkg,
                    activityName = info.componentName.className,
                    label = label,
                    normalizedLabel = normalizeSearchText(label),
                    installTimeMs = installTime,
                    openCount = count,
                    icon = iconCache[pkg],
                    mono = monoCache[pkg]
                )
            }
            .sortedBy { it.normalizedLabel }

        return entries
    }

    private fun loadIcon(entry: AppEntry): ImageBitmap? {
        return try {
            val drawable = pm.getActivityIcon(entry.componentName)
            drawableToBitmap(drawable, 96).asImageBitmap()
        } catch (_: Throwable) {
            try {
                val drawable = pm.getApplicationIcon(entry.packageName)
                drawableToBitmap(drawable, 96).asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }

    /**
     * Lê a camada monocromática direto dos recursos do app (sem passar pelo tema do HyperOS,
     * que entrega ícones já processados). Recorta o centro: é onde o desenho fica.
     */
    private fun loadMono(entry: AppEntry): ImageBitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val candidates = buildList {
            try {
                val res = pm.getResourcesForApplication(entry.packageName)
                val ai = pm.getActivityInfo(entry.componentName, 0)
                val ids = listOf(ai.icon, ai.applicationInfo.icon).filter { it != 0 }.distinct()
                for (id in ids) {
                    try {
                        res.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null)?.let { add(it) }
                    } catch (_: Throwable) {
                    }
                }
            } catch (_: Throwable) {
            }
            try {
                add(pm.getActivityIcon(entry.componentName))
            } catch (_: Throwable) {
            }
        }
        for (d in candidates) {
            val layer = (d as? AdaptiveIconDrawable)?.monochrome ?: continue
            return try {
                val size = 96
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                // A camada tem 108dp; o desenho fica nos 54dp do meio.
                val pad = size / 2
                layer.setBounds(-pad, -pad, size + pad, size + pad)
                layer.draw(c)
                bmp.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
        return null
    }

    fun launch(entry: AppEntry): Boolean {
        return try {
            val next = entry.openCount + 1
            prefs.edit().putInt(entry.packageName, next).apply()
            _apps.value = _apps.value.map {
                if (it.packageName == entry.packageName) it.copy(openCount = next) else it
            }
            if (launcherApps != null) {
                launcherApps.startMainActivity(entry.componentName, Process.myUserHandle(), null, null)
            } else {
                val intent = pm.getLaunchIntentForPackage(entry.packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            }
            true
        } catch (_: Throwable) {
            try {
                val intent = pm.getLaunchIntentForPackage(entry.packageName) ?: return false
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun launchPackage(packageName: String): Boolean {
        val found = _apps.value.firstOrNull { it.packageName == packageName }
        if (found != null) return launch(found)
        return try {
            val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openGoogleDiscover(): Boolean {
        val googlePkg = "com.google.android.googlequicksearchbox"
        try {
            val activities = launcherApps?.getActivityList(googlePkg, Process.myUserHandle()).orEmpty()
            val chosen = activities.firstOrNull {
                val cls = it.componentName.className
                !cls.contains("VoiceSearch", ignoreCase = true) && cls.endsWith(".SearchActivity")
            } ?: activities.firstOrNull { !it.componentName.className.contains("VoiceSearch", ignoreCase = true) }
            if (chosen != null) {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = chosen.componentName
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            }
        } catch (_: Throwable) {
        }
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(googlePkg, "$googlePkg.SearchActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Throwable) {
        }
        val candidates = listOf(
            googlePkg,
            "com.google.android.apps.searchlite"
        )
        for (pkg in candidates) {
            if (launchPackage(pkg)) return true
        }
        return try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openAppInfo(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    fun search(query: String): List<AppEntry> {
        val q = normalizeSearchText(query)
        if (q.isEmpty()) return _apps.value
        val list = _apps.value
        val prefix = list.filter { it.normalizedLabel.startsWith(q) }
        val contains = list.filter { !it.normalizedLabel.startsWith(q) && it.normalizedLabel.contains(q) }
        val pkgMatch = list.filter {
            !it.normalizedLabel.contains(q) && it.packageName.lowercase(Locale.ROOT).contains(q)
        }
        return prefix + contains + pkgMatch
    }

    fun dispose() {
        try {
            launcherApps?.unregisterCallback(callback)
        } catch (_: Throwable) {
        }
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val bmp = drawable.bitmap
        if (bmp.width <= sizePx * 2 && bmp.height <= sizePx * 2) return bmp
    }
    val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(sizePx) ?: sizePx
    val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(sizePx) ?: sizePx
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}
