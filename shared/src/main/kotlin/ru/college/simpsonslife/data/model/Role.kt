package ru.college.simpsonslife.data.model

// Роль жителя в семье. Эмодзи служит аватаром; подпись (строковый ресурс) задаётся в приложении.
enum class Role(val emoji: String) {
    FATHER("👨"),
    MOTHER("👩"),
    SON("👦"),
    DAUGHTER("👧"),
    BABY("👶"),
    GRANDPA("👴"),
    OTHER("🙂");

    companion object {
        // Безопасное преобразование строки обратно в перечисление
        fun fromName(name: String): Role = entries.firstOrNull { it.name == name } ?: OTHER
    }
}
