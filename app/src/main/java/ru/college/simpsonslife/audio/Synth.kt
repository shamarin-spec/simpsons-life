package ru.college.simpsonslife.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// Простейший синтезатор: вся музыка и звуки игры генерируются кодом (своё, без чужих записей).
// Звук — массив 16-битных отсчётов, моно, SAMPLE_RATE Гц.

const val SAMPLE_RATE = 22_050

enum class Wave { SQUARE, TRIANGLE, SINE, SAW, NOISE }

// Частота ноты: «A4» = 440 Гц, «C#5», «Bb3»
fun noteFreq(note: String): Double {
    val names = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
    var semitone = names.getValue(note[0])
    var i = 1
    when (note.getOrNull(1)) {
        '#' -> { semitone++; i++ }
        'b' -> { semitone--; i++ }
    }
    val octave = note.substring(i).toInt()
    val midi = 12 * (octave + 1) + semitone
    return 440.0 * 2.0.pow((midi - 69) / 12.0)
}

class Track(val length: Int) {
    val data = FloatArray(length)

    // Тон с плавной атакой и затуханием; freqTo — скольжение частоты (для «вжух» и «уа-уа»)
    fun tone(
        startSample: Int, samples: Int, freq: Double, wave: Wave, volume: Float,
        freqTo: Double = freq, decay: Double = 3.0, vibrato: Double = 0.0
    ) {
        var phase = 0.0
        val attack = (SAMPLE_RATE * 0.005).toInt()
        val noise = Random(freq.toInt())
        for (n in 0 until samples) {
            val idx = startSample + n
            if (idx !in 0 until length) break
            val t = n.toDouble() / samples
            val f = freq + (freqTo - freq) * t + vibrato * sin(2 * PI * 6 * n / SAMPLE_RATE)
            phase += f / SAMPLE_RATE
            val p = phase - phase.toInt()
            val s = when (wave) {
                Wave.SQUARE -> if (p < 0.5) 1.0 else -1.0
                Wave.TRIANGLE -> 4 * abs(p - 0.5) - 1
                Wave.SINE -> sin(2 * PI * p)
                Wave.SAW -> 2 * p - 1
                Wave.NOISE -> noise.nextDouble() * 2 - 1
            }
            val env = (if (n < attack) n.toDouble() / attack else 1.0) * exp(-decay * t) *
                (if (samples - n < attack) (samples - n).toDouble() / attack else 1.0)
            data[idx] += (s * env * volume).toFloat()
        }
    }

    // Мелодия из строки нот: «C5 E5 - G5 . A5» — «-» тянет предыдущую ноту, «.» — пауза
    fun melody(notes: String, stepMs: Int, wave: Wave, volume: Float, decay: Double = 2.5, offsetSteps: Int = 0, vibrato: Double = 0.0) {
        val steps = notes.trim().split(Regex("\\s+"))
        val stepSamples = SAMPLE_RATE * stepMs / 1000
        var i = 0
        while (i < steps.size) {
            val token = steps[i]
            var len = 1
            while (i + len < steps.size && steps[i + len] == "-") len++
            if (token != "." && token != "-") {
                tone((offsetSteps + i) * stepSamples, len * stepSamples - stepSamples / 8, noteFreq(token), wave, volume, decay = decay, vibrato = vibrato)
            }
            i += len
        }
    }

    fun toPcm(): ShortArray {
        val peak = data.maxOfOrNull { abs(it) }?.coerceAtLeast(1f) ?: 1f
        return ShortArray(length) { (data[it] / peak * 0.9f * Short.MAX_VALUE).toInt().toShort() }
    }

    companion object {
        fun ms(ms: Int) = Track(SAMPLE_RATE * ms / 1000)
        fun steps(count: Int, stepMs: Int) = Track(SAMPLE_RATE * stepMs / 1000 * count)
    }
}
