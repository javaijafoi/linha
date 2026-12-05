package dev.javaijafoi.linha.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

const val GITHUB_LATEST_RELEASE_URL = "https://api.github.com/repos/javaijafoi/linha/releases/latest"

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val notes: String,
    val apkName: String,
    val apkUrl: String,
    val sizeBytes: Long
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

fun normalizeVersion(tag: String): String =
    tag.trim().removePrefix("v").removePrefix("V")

fun compareSemver(a: String, b: String): Int {
    val pa = normalizeVersion(a).substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val pb = normalizeVersion(b).substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val len = maxOf(pa.size, pb.size)
    for (i in 0 until len) {
        val va = pa.getOrElse(i) { 0 }
        val vb = pb.getOrElse(i) { 0 }
        if (va != vb) return va.compareTo(vb)
    }
    return 0
}

/**
 * Lê o JSON de /releases/latest e escolhe o APK da mesma variante do app instalado
 * (nome do arquivo contém "leve" ou "completo"); se não houver, o primeiro .apk.
 */
fun parseLatestReleaseJson(jsonText: String, flavor: String = ""): ReleaseInfo? {
    return try {
        val root = JSONObject(jsonText)
        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null
        val versionName = normalizeVersion(tagName)
        val notes = root.optString("body", "").trim()
        val assets = root.optJSONArray("assets") ?: return null
        val apks = (0 until assets.length()).mapNotNull { i ->
            val asset = assets.optJSONObject(i) ?: return@mapNotNull null
            val name = asset.optString("name", "").trim()
            val url = asset.optString("browser_download_url", "").trim()
            if (!name.endsWith(".apk", ignoreCase = true) || url.isEmpty()) return@mapNotNull null
            ReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                notes = notes,
                apkName = name,
                apkUrl = url,
                sizeBytes = asset.optLong("size", 0L)
            )
        }
        val wanted = flavor.trim().lowercase()
        (if (wanted.isNotEmpty()) apks.firstOrNull { it.apkName.lowercase().contains(wanted) } else null)
            ?: apks.firstOrNull()
    } catch (_: Throwable) {
        null
    }
}

suspend fun checkLatestRelease(currentVersion: String, flavor: String = ""): UpdateState = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(GITHUB_LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "LinhaLauncher/$currentVersion")
        }
        val code = conn.responseCode
        if (code == 404) {
            return@withContext UpdateState.UpToDate
        }
        if (code !in 200..299) {
            return@withContext UpdateState.Error("Erro ao verificar atualização (HTTP $code).")
        }
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val release = parseLatestReleaseJson(body, flavor)
            ?: return@withContext UpdateState.UpToDate

        if (compareSemver(release.versionName, currentVersion) > 0) {
            UpdateState.Available(release)
        } else {
            UpdateState.UpToDate
        }
    } catch (_: Throwable) {
        UpdateState.Error("Sem conexão para verificar atualizações.")
    } finally {
        conn?.disconnect()
    }
}

suspend fun downloadReleaseApk(
    context: Context,
    release: ReleaseInfo,
    onProgress: (Float) -> Unit
): File? = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    val finalFile = File(dir, "linha-${release.versionName}.apk")
    val tmpFile = File(dir, "linha-${release.versionName}.apk.tmp")
    // APKs de versões anteriores já instaladas só ocupam espaço.
    dir.listFiles()?.filter { it != finalFile && it != tmpFile }?.forEach { runCatching { it.delete() } }

    var conn: HttpURLConnection? = null
    try {
        var currentUrl = release.apkUrl
        var redirects = 0
        while (redirects < 6) {
            conn?.disconnect()
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "LinhaLauncher")
            }
            val code = conn.responseCode
            if (code in 301..308 && code != 304) {
                val loc = conn.getHeaderField("Location") ?: return@withContext null
                currentUrl = URL(URL(currentUrl), loc).toString()
                redirects++
                continue
            }
            break
        }

        val activeConn = conn ?: return@withContext null
        if (activeConn.responseCode !in 200..299) return@withContext null

        val total = activeConn.contentLengthLong.takeIf { it > 0L } ?: release.sizeBytes
        var downloaded = 0L

        activeConn.inputStream.use { input ->
            FileOutputStream(tmpFile).use { output ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    downloaded += read
                    if (total > 0L) {
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        }
        if (finalFile.exists()) finalFile.delete()
        if (!tmpFile.renameTo(finalFile)) {
            tmpFile.copyTo(finalFile, overwrite = true)
            tmpFile.delete()
        }
        onProgress(1f)
        finalFile
    } catch (_: Throwable) {
        try {
            tmpFile.delete()
        } catch (_: Throwable) {
        }
        null
    } finally {
        conn?.disconnect()
    }
}

fun canInstallPackages(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

fun openUnknownSourcesSettings(context: Context) {
    try {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    } catch (_: Throwable) {
    }
}

fun launchApkInstaller(context: Context, apkFile: File): Boolean {
    return try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Throwable) {
        false
    }
}

/**
 * Atualização pelo próprio app: procura a última versão publicada no GitHub Releases,
 * baixa o APK da mesma variante e abre o instalador do Android por cima da versão atual
 * (funciona porque as versões saem com a mesma chave; desde a 0.10.3 é a chave "Linha",
 * com prova de troca da antiga "Android Debug", então atualiza sem desinstalar).
 */
object UpdateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var lastCheckMs = 0L

    private val currentVersion get() = dev.javaijafoi.linha.BuildConfig.VERSION_NAME
    private val flavor get() = ""

    /** Verifica no máximo a cada 6 h, a não ser que [force]. */
    fun check(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val busy = _state.value is UpdateState.Checking || _state.value is UpdateState.Downloading
        if (busy) return
        if (!force && now - lastCheckMs < 6 * 60 * 60_000L) return
        lastCheckMs = now
        _state.value = UpdateState.Checking
        scope.launch {
            val result = checkLatestRelease(currentVersion, flavor)
            // Sem internet na hora: tenta de novo em ~15 min em vez de esperar 6 h.
            if (result is UpdateState.Error) lastCheckMs = now - 6 * 60 * 60_000L + 15 * 60_000L
            _state.value = result
        }
    }

    /** Baixa e abre o instalador; se faltar a permissão de instalar apps, abre a tela dela. */
    fun downloadAndInstall(context: Context) {
        val ctx = context.applicationContext
        when (val st = _state.value) {
            is UpdateState.ReadyToInstall -> install(ctx, st.apkFile)
            is UpdateState.Available -> {
                val release = st.release
                _state.value = UpdateState.Downloading(release, 0f)
                scope.launch {
                    var lastPct = -1
                    val file = downloadReleaseApk(ctx, release) { p ->
                        val pct = (p * 100).toInt()
                        if (pct != lastPct) {
                            lastPct = pct
                            _state.value = UpdateState.Downloading(release, p)
                        }
                    }
                    _state.value = if (file == null) {
                        UpdateState.Error("Não deu para baixar a versão ${release.versionName}.")
                    } else {
                        UpdateState.ReadyToInstall(release, file).also { install(ctx, file) }
                    }
                }
            }
            is UpdateState.Checking, is UpdateState.Downloading -> {}
            else -> check(force = true)
        }
    }

    private fun install(context: Context, file: File) {
        if (!canInstallPackages(context)) {
            openUnknownSourcesSettings(context)
            return
        }
        if (!launchApkInstaller(context, file)) {
            _state.value = UpdateState.Error("Não deu para abrir o instalador.")
        }
    }
}
