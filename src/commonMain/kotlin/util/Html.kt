package util

// Экранирование пользовательского текста для parse_mode=HTML (Telegram требует &, <, >)
fun String.escapeHtml(): String =
    replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
