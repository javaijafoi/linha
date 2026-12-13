package dev.javaijafoi.linha.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Imagem de fundo da tela do sofá (modo fim de semana).
 * A pessoa escolhe qualquer foto da galeria pelo seletor do Android (sem pedir permissão)
 * ou uma das sugestões, que são BAIXADAS à parte (nada vem embutido: o launcher continua leve).
 * Guardamos uma cópia reduzida dentro do app; o enquadramento (centro e zoom) fica nos Ajustes.
 */
object WeekendBg {
    private const val NAME = "fds_fundo.jpg"
    private const val PENDING = "fds_fundo_novo.jpg"
    /** Lado maior da cópia guardada: sobra para uma tela 1080x2400 e um pouco de zoom. */
    private const val MAX_SIDE = 2400

    /** Pacote de sugestões (domínio público), num release só de imagens do GitHub. */
    private const val PACK_BASE = "https://github.com/javaijafoi/linha/releases/download/fundos-1/"

    data class Suggestion(val id: String, val title: String, val credit: String)

    val SUGGESTIONS = listOf(
        Suggestion("bardo", "O Bardo", "John Martin, 1817"),
        Suggestion("juventude", "Viagem da Vida: Juventude", "Thomas Cole, 1842"),
        Suggestion("nascer-da-terra", "Nascer da Terra", "Apollo 8, NASA, 1968"),
        Suggestion("pilares", "Pilares da Criação", "Telescópio James Webb, NASA, 2022"),
        Suggestion("colonia", "Colônia espacial", "Rick Guidice, NASA Ames, 1975")
    )

    fun file(context: Context): File = File(context.filesDir, NAME)
    fun pendingFile(context: Context): File = File(context.filesDir, PENDING)
    private fun packDir(context: Context) = File(context.filesDir, "fundos").apply { mkdirs() }
    fun suggestionFile(context: Context, s: Suggestion) = File(packDir(context), s.id + ".jpg")
    fun packReady(context: Context) = SUGGESTIONS.all { suggestionFile(context, it).length() > 0L }

    /** Prepara a imagem escolhida (galeria) para a telinha de ajuste. true = deu certo. */
    suspend fun preparePending(context: Context, uri: Uri): Boolean =
        writeReduced(ImageDecoder.createSource(context.contentResolver, uri), pendingFile(context))

    /** Prepara uma sugestão já baixada para a telinha de ajuste. */
    suspend fun preparePending(context: Context, s: Suggestion): Boolean = withContext(Dispatchers.IO) {
        runCatching { suggestionFile(context, s).copyTo(pendingFile(context), overwrite = true); true }.getOrDefault(false)
    }

    /** A imagem da telinha de ajuste vira o fundo. Devolve o carimbo novo (para recarregar). */
    suspend fun commitPending(context: Context): Long? = withContext(Dispatchers.IO) {
        val p = pendingFile(context)
        if (!p.exists()) return@withContext null
        if (!p.renameTo(file(context))) {
            p.copyTo(file(context), overwrite = true)
            p.delete()
        }
        System.currentTimeMillis()
    }

    fun clearPending(context: Context) {
        pendingFile(context).delete()
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    private suspend fun writeReduced(src: ImageDecoder.Source, out: File): Boolean = withContext(Dispatchers.IO) {
        try {
            val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val big = maxOf(w, h)
                if (big > MAX_SIDE) {
                    val k = MAX_SIDE.toFloat() / big
                    decoder.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                }
            }
            val tmp = File(out.parentFile, out.name + ".tmp")
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bmp.recycle()
            if (!tmp.renameTo(out)) {
                tmp.copyTo(out, overwrite = true)
                tmp.delete()
            }
            true
        } catch (t: Throwable) {
            false
        }
    }

    /** Lê uma imagem guardada, já perto do tamanho da tela. */
    suspend fun load(f: File, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (!f.exists()) return@withContext null
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { decoder, info, _ ->
                val big = maxOf(info.size.width, info.size.height)
                if (big > maxSide && maxSide > 0) {
                    val k = maxSide.toFloat() / big
                    decoder.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
                }
            }
        } catch (t: Throwable) {
            null
        }
    }

    /** Baixa as sugestões que ainda faltam. onProgress recebe quantas já estão prontas. */
    suspend fun downloadPack(context: Context, onProgress: (Int) -> Unit): Boolean = withContext(Dispatchers.IO) {
        var ok = true
        SUGGESTIONS.forEachIndexed { i, s ->
            val f = suggestionFile(context, s)
            if (f.length() == 0L && !download(PACK_BASE + s.id + ".jpg", f)) ok = false
            withContext(Dispatchers.Main) { onProgress(i + 1) }
        }
        ok
    }

    private fun download(url: String, out: File): Boolean {
        var conn: HttpURLConnection? = null
        val tmp = File(out.parentFile, out.name + ".tmp")
        try {
            var current = url
            var redirects = 0
            while (true) {
                conn?.disconnect()
                conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12_000
                    readTimeout = 20_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "LinhaLauncher")
                }
                val code = conn.responseCode
                if (code in 301..308 && code != 304 && redirects < 6) {
                    val loc = conn.getHeaderField("Location") ?: return false
                    current = URL(URL(current), loc).toString()
                    redirects++
                    continue
                }
                break
            }
            val c = conn ?: return false
            if (c.responseCode !in 200..299) return false
            c.inputStream.use { input -> FileOutputStream(tmp).use { input.copyTo(it) } }
            if (tmp.length() == 0L) return false
            if (!tmp.renameTo(out)) {
                tmp.copyTo(out, overwrite = true)
                tmp.delete()
            }
            return true
        } catch (t: Throwable) {
            tmp.delete()
            return false
        } finally {
            conn?.disconnect()
        }
    }
}
