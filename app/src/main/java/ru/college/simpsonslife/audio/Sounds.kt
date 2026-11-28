package ru.college.simpsonslife.audio

// Музыка и звуки игры (собственные мелодии, собраны синтезатором из Synth.kt)

enum class Music { MAIN, PLANT, CASINO }

enum class Sfx { POP, EAT, COIN, ALARM, COOL, MISS, WIN, FAIL, SPIN, JACKPOT }

object SoundBank {

    fun music(music: Music): ShortArray = when (music) {
        // Весёлая тема Спрингфилда (до мажор)
        Music.MAIN -> Track.steps(64, 150).apply {
            melody(
                "C5 E5 G5 E5 A5 G5 E5 C5  D5 F5 A5 F5 G5 - - .  C5 E5 G5 C6 B5 G5 E5 D5  C5 D5 E5 G5 C5 - - . " +
                    "F5 A5 C6 A5 G5 E5 C5 E5  D5 F5 A5 G5 E5 - D5 .  E5 G5 C6 G5 F5 D5 B4 D5  C5 - E5 - C5 - - .",
                150, Wave.SQUARE, 0.30f
            )
            melody(
                "C3 - G2 - C3 - G2 -  D3 - A2 - G2 - G2 -  C3 - G2 - E3 - G2 -  C3 - G2 - C3 - . . " +
                    "F2 - C3 - F2 - C3 -  D3 - A2 - G2 - D3 -  E3 - C3 - G2 - B2 -  C3 - G2 - C3 - . .",
                150, Wave.TRIANGLE, 0.55f, decay = 1.5
            )
            drums(64, 150)
        }.toPcm()

        // Тревожная тема реактора (ля минор, быстрее)
        Music.PLANT -> Track.steps(32, 115).apply {
            melody(
                "A4 . A4 C5 A4 . E5 D5  A4 . A4 C5 G4 . F4 E4  A4 . A4 C5 A4 . E5 G5  F5 . E5 D5 C5 . B4 G#4",
                115, Wave.SQUARE, 0.25f, decay = 4.0
            )
            melody(
                "A2 A2 A2 A2 A2 A2 A2 A2  F2 F2 F2 F2 E2 E2 E2 E2  A2 A2 A2 A2 A2 A2 A2 A2  D2 D2 D2 D2 E2 E2 E2 E2",
                115, Wave.SAW, 0.30f, decay = 5.0
            )
            drums(32, 115)
        }.toPcm()

        // Неспешный «лаунж» казино (фа мажор)
        Music.CASINO -> Track.steps(32, 170).apply {
            melody(
                "F4 A4 C5 E5 D5 - C5 .  Bb4 D5 F5 A5 G5 - . .  A4 C5 E5 G5 F5 - D5 .  C5 A4 G4 E4 F4 - - .",
                170, Wave.SINE, 0.45f, decay = 1.5, vibrato = 4.0
            )
            melody(
                "F2 - C3 - Bb2 - C3 -  Bb2 - F3 - C3 - G2 -  A2 - C3 - D3 - A2 -  Bb2 - C3 - F2 - . .",
                170, Wave.TRIANGLE, 0.5f, decay = 1.2
            )
            drums(32, 170, soft = true)
        }.toPcm()
    }

    fun sfx(sfx: Sfx): ShortArray = when (sfx) {
        Sfx.POP -> Track.ms(90).apply { tone(0, length, 520.0, Wave.SINE, 1f, freqTo = 980.0) }
        Sfx.EAT -> Track.ms(420).apply {
            // «ням-ням-ням»
            repeat(3) { i ->
                val start = i * length / 3
                tone(start, length / 5, 180.0, Wave.SQUARE, 0.6f, freqTo = 120.0, decay = 6.0)
                tone(start, length / 6, 900.0, Wave.NOISE, 0.4f, decay = 8.0)
            }
        }
        Sfx.COIN -> Track.ms(330).apply {
            tone(0, length / 4, noteFreq("B5"), Wave.SQUARE, 0.7f, decay = 1.0)
            tone(length / 4, length * 3 / 4, noteFreq("E6"), Wave.SQUARE, 0.7f, decay = 4.0)
        }
        Sfx.ALARM -> Track.ms(140).apply { tone(0, length, 940.0, Wave.SQUARE, 0.5f, freqTo = 700.0, decay = 1.5) }
        Sfx.COOL -> Track.ms(220).apply {
            tone(0, length, 1100.0, Wave.SINE, 0.8f, freqTo = 2200.0, decay = 3.0)
            tone(0, length, 3000.0, Wave.NOISE, 0.15f, decay = 6.0)
        }
        Sfx.MISS -> Track.ms(260).apply { tone(0, length, 120.0, Wave.SAW, 0.8f, freqTo = 90.0, decay = 2.0) }
        Sfx.WIN -> Track.steps(8, 95).apply {
            melody("C5 E5 G5 C6 - - - .", 95, Wave.SQUARE, 0.6f, decay = 1.5)
            melody("C4 G4 C5 E5 - - - .", 95, Wave.TRIANGLE, 0.5f, decay = 1.5)
        }
        Sfx.FAIL -> Track.ms(1600).apply {
            // «уа-уа-уа-уаааа»
            val notes = listOf("G4" to "F#4", "F#4" to "F4", "F4" to "E4", "E4" to "D#4")
            notes.forEachIndexed { i, (from, to) ->
                val last = i == notes.lastIndex
                val len = if (last) length * 2 / 5 else length / 5
                tone(i * length / 5, len, noteFreq(from), Wave.TRIANGLE, 0.8f, freqTo = noteFreq(to), decay = 0.8, vibrato = if (last) 6.0 else 0.0)
            }
        }
        Sfx.SPIN -> Track.ms(1000).apply {
            var t = 0
            var gap = SAMPLE_RATE / 30
            while (t < length) {
                tone(t, SAMPLE_RATE / 120, 2500.0, Wave.NOISE, 0.6f, decay = 4.0)
                tone(t, SAMPLE_RATE / 100, 1400.0, Wave.SQUARE, 0.2f, decay = 6.0)
                t += gap
                gap += SAMPLE_RATE / 400 // барабаны замедляются
            }
        }
        Sfx.JACKPOT -> Track.steps(16, 70).apply {
            melody("C5 E5 G5 C6 E5 G5 C6 E6 G5 C6 E6 G6 - - - .", 70, Wave.SQUARE, 0.5f, decay = 2.0)
            melody("C4 - - - E4 - - - G4 - - - C5 - - .", 70, Wave.TRIANGLE, 0.5f, decay = 1.0)
        }
    }.toPcm()

    // Ударные: «бочка» на сильные доли, «тарелочка» на каждую восьмую
    private fun Track.drums(steps: Int, stepMs: Int, soft: Boolean = false) {
        val step = SAMPLE_RATE * stepMs / 1000
        for (i in 0 until steps) {
            if (i % 4 == 0) tone(i * step, step, 150.0, Wave.SINE, if (soft) 0.35f else 0.6f, freqTo = 45.0, decay = 6.0)
            tone(i * step, step / 3, 6000.0, Wave.NOISE, if (soft) 0.04f else 0.08f, decay = 10.0)
        }
    }
}
