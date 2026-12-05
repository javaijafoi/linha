package dev.javaijafoi.linha.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sons dos jogos do modo fim de semana, gerados no próprio app (nada de arquivo de áudio
 * embutido: o launcher continua leve). Gera WAVs curtos no cache e toca com SoundPool.
 */
class WeekendSound(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    // Pentatônica: qualquer sequência de toques soa bem.
    private val noteHz = listOf(392.0, 440.0, 523.25, 587.33, 659.25, 783.99, 880.0)
    private val notes: List<Int>
    private val pops: List<Int>
    private val thud: Int
    private val tumble: Int
    private val sandIds: List<Int>
    private val plip: Int

    init {
        val dir = File(context.cacheDir, "fds-sons").apply { mkdirs() }
        fun load(name: String, make: () -> FloatArray): Int {
            val f = File(dir, "$name.wav")
            if (!f.exists() || f.length() < 100) writeWav(f, make())
            return pool.load(f.path, 1)
        }
        notes = noteHz.mapIndexed { i, hz -> load("nota$i", { bell(hz) }) }
        pops = (0..2).map { i -> load("plec$i", { pop(1800.0 + i * 500.0, i) }) }
        thud = load("toc", { knock(170.0, 0.12) })
        tumble = load("tombo", { knock(110.0, 0.35) })
        sandIds = (0..2).map { i -> load("areia$i", { sandNoise(i) }) }
        plip = load("plip", { bell(330.0).copyOf((RATE * 0.5).toInt()) })
    }

    fun note(index: Int, volume: Float = 0.6f) {
        pool.play(notes[Math.floorMod(index, notes.size)], volume, volume, 1, 0, 1f)
    }

    fun pop() {
        pool.play(pops.random(), 0.7f, 0.7f, 1, 0, 0.9f + Random.nextFloat() * 0.25f)
    }

    fun knock() = pool.play(thud, 0.8f, 0.8f, 1, 0, 0.9f + Random.nextFloat() * 0.2f)
    fun tumble() = pool.play(tumble, 0.8f, 0.8f, 1, 0, 1f)

    /** Chiado curto de areia; [volume] acompanha a velocidade do dedo. */
    fun sand(volume: Float) {
        val v = volume.coerceIn(0.05f, 0.5f)
        pool.play(sandIds.random(), v, v, 0, 0, 0.85f + Random.nextFloat() * 0.3f)
    }

    /** Toque numa pedra do lago. */
    fun plip() = pool.play(plip, 0.6f, 0.6f, 1, 0, 0.95f + Random.nextFloat() * 0.1f)

    fun release() = pool.release()

    private companion object {
        const val RATE = 22050

        fun bell(hz: Double): FloatArray {
            val n = (RATE * 1.6).toInt()
            return FloatArray(n) { i ->
                val t = i.toDouble() / RATE
                val env = minOf(1.0, t / 0.012) * exp(-t * 2.6)
                (env * (0.75 * sin(2 * PI * hz * t) + 0.18 * sin(2 * PI * hz * 2 * t) + 0.05 * sin(2 * PI * hz * 3.01 * t))).toFloat() * 0.5f
            }
        }

        fun pop(hz: Double, seed: Int): FloatArray {
            val rnd = Random(seed)
            val n = (RATE * 0.07).toInt()
            var low = 0.0
            return FloatArray(n) { i ->
                val t = i.toDouble() / RATE
                val noise = rnd.nextDouble(-1.0, 1.0)
                low += (noise - low) * 0.35
                val env = exp(-t * 70)
                (env * (0.6 * low + 0.4 * sin(2 * PI * hz * t * (1 - t * 4)))).toFloat() * 0.8f
            }
        }

        fun knock(hz: Double, len: Double): FloatArray {
            val n = (RATE * len).toInt()
            return FloatArray(n) { i ->
                val t = i.toDouble() / RATE
                val env = exp(-t * (14 / len))
                (env * sin(2 * PI * hz * t * (1 - t * 0.8))).toFloat() * 0.7f
            }
        }

        fun sandNoise(seed: Int): FloatArray {
            val rnd = Random(100 + seed)
            val n = (RATE * 0.22).toInt()
            var low = 0.0
            var band = 0.0
            return FloatArray(n) { i ->
                val t = i.toDouble() / RATE
                val noise = rnd.nextDouble(-1.0, 1.0)
                low += (noise - low) * 0.5
                band += (low - band) * 0.08
                val env = sin(PI * t / 0.22)
                (env * (low - band) * 0.9).toFloat()
            }
        }

        fun writeWav(f: File, samples: FloatArray) {
            val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            samples.forEach { data.putShort((it.coerceIn(-1f, 1f) * 32767).toInt().toShort()) }
            val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()).putInt(36 + data.capacity()).put("WAVE".toByteArray())
            h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
            h.put("data".toByteArray()).putInt(data.capacity())
            FileOutputStream(f).use { it.write(h.array()); it.write(data.array()) }
        }
    }
}
