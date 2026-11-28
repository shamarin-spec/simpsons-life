package ru.college.simpsonslife.data.model

// Условия Банка Спрингфилда. Проценты начисляются раз в игровой день (в полночь).
const val DEPOSIT_RATE_PERCENT = 5   // доходность вклада за день
const val LOAN_RATE_PERCENT = 10     // процент по кредиту за день
const val LOAN_LIMIT = 1_000         // максимальный долг семьи
const val MAX_OPERATION = 1_000_000  // верхняя граница суммы одной операции (и выдачи админом)
const val MAX_BALANCE = 1_000_000_000 // потолок наличных/вклада/долга — защита от переполнения Int

// Быстрые суммы на экране банка и в диалоге выдачи денег
val QUICK_AMOUNTS = listOf(50, 100, 500)

// Проценты по вкладу за день — округление вниз (банк не доплачивает копейки)
fun depositInterest(deposit: Int): Int = deposit * DEPOSIT_RATE_PERCENT / 100

// Проценты по кредиту за день — округление вверх (любой долг растёт хотя бы на 1 $)
fun loanInterest(loan: Int): Int = (loan * LOAN_RATE_PERCENT + 99) / 100

// Сколько ещё можно занять при текущем долге
fun availableCredit(loan: Int): Int = (LOAN_LIMIT - loan).coerceAtLeast(0)

fun isValidAmount(amount: Int): Boolean = amount in 1..MAX_OPERATION

enum class BankOperation { INVEST, WITHDRAW, BORROW, REPAY }

enum class BankResult {
    SUCCESS,
    INVALID_AMOUNT,     // сумма не число или вне диапазона
    NOT_ENOUGH_MONEY,   // не хватает наличных (вклад / погашение)
    NOT_ENOUGH_DEPOSIT, // на вкладе меньше запрошенного
    LOAN_LIMIT,         // превышен лимит кредита
    NO_LOAN,            // нечего погашать
    NOT_FOUND           // у пользователя нет семьи
}
