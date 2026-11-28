package ru.college.simpsonslife.data.model

// Символы игрового автомата и множитель выигрыша за три одинаковых
enum class SlotSymbol(val emoji: String, val tripleMultiplier: Int) {
    DONUT("🍩", 3),
    TV("📺", 5),
    STAR("⭐", 8),
    ATOM("☢️", 15),
    DIAMOND("💎", 30)
}

// Допустимые ставки (внутриигровые деньги семьи)
val CASINO_BETS = listOf(10, 50, 100)

// Чем закончилась прокрутка
enum class SpinOutcome {
    JACKPOT,          // три одинаковых: ставка × множитель символа
    PAIR,             // два одинаковых: ставка возвращается
    LOSS,             // всё разное: ставка проиграна
    NO_ACCESS,        // админ не подтвердил доступ к казино
    NOT_ENOUGH_MONEY, // в семейном бюджете меньше ставки
    INVALID_BET       // ставка не из списка
}

data class SpinResult(
    val outcome: SpinOutcome,
    val reels: List<SlotSymbol> = emptyList(),
    val payout: Int = 0 // сколько вернулось игроку (0 при проигрыше)
)

// Подсчёт выигрыша по трём барабанам.
// При равновероятных символах: тройка 4%, пара 48% — средний возврат ≈ 97% ставки.
fun payoutFor(reels: List<SlotSymbol>, bet: Int): Pair<SpinOutcome, Int> {
    val distinct = reels.distinct().size
    return when (distinct) {
        1 -> SpinOutcome.JACKPOT to bet * reels.first().tripleMultiplier
        2 -> SpinOutcome.PAIR to bet
        else -> SpinOutcome.LOSS to 0
    }
}
