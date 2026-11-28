package util

const val MAX_NAME_LENGTH = 64

private val whitespace = Regex("\\s+")

// Название комплектации/города, введённое пользователем: без лишних пробелов.
// null — пустое или длиннее MAX_NAME_LENGTH.
fun normalizeName(input: String?): String? =
    input?.trim()?.replace(whitespace, " ")?.takeIf { it.isNotEmpty() && it.length <= MAX_NAME_LENGTH }

// Поиск по названию: сначала точное совпадение, затем без учёта регистра.
// Сравниваем в Kotlin: LOWER() в SQLite не работает с кириллицей.
fun <T> List<T>.findByNameIgnoreCase(name: String, nameOf: (T) -> String): T? =
    find { nameOf(it) == name } ?: find { nameOf(it).equals(name, ignoreCase = true) }
