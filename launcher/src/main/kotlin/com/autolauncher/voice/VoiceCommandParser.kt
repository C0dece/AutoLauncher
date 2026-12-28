package com.autolauncher.voice

/**
 * Разобранная голосовая команда на русском языке.
 */
sealed class VoiceCommand {
    data class Navigate(val navApp: NavApp, val query: String) : VoiceCommand()
    data class Call(val target: String) : VoiceCommand()
    data object MediaPlayPause : VoiceCommand()
    data object MediaNext : VoiceCommand()
    data object MediaPrev : VoiceCommand()
    data object VolumeUp : VoiceCommand()
    data object VolumeDown : VoiceCommand()
    data object MuteToggle : VoiceCommand()
    data object GoHome : VoiceCommand()
    data class Unknown(val rawText: String) : VoiceCommand()
}

enum class NavApp(val label: String) {
    YANDEX("Яндекс Навигатор"),
    TWO_GIS("2ГИС"),
    GOOGLE("Google Maps"),
    DEFAULT("По умолчанию"),
}

/**
 * Лёгкий офлайн-парсер голосовых команд без внешних API.
 */
object VoiceCommandParser {

    private val navPrefixes = listOf(
        "поехали до ",
        "поехали в ",
        "поехали на ",
        "поехали ",
        "маршрут до ",
        "маршрут в ",
        "маршрут на ",
        "маршрут ",
        "проложи маршрут до ",
        "проложи маршрут в ",
        "проложи маршрут на ",
        "открой дорогу до ",
        "найди на карте ",
        "едем до ",
        "едем в ",
        "едем на ",
    )

    private val yandexKeywords = listOf("через яндекс навигатор", "через яндекс", "в яндекс навигаторе", "в яндексе", "яндекс навигатор", "яндекс")
    private val twoGisKeywords = listOf("через два гис", "через тугис", "через дубльгис", "через 2гис", "в два гис", "в тугис", "в 2гис", "два гис", "тугис", "дубльгис", "дубль гис", "2гис")
    private val googleKeywords = listOf("через гугл карты", "через гугл", "через google", "в гугл картах", "в гугле", "гугл карты", "гугл", "google maps", "google")

    fun parse(rawInput: String): VoiceCommand {
        val text = rawInput.lowercase()
            .replace(Regex("[^a-zа-яё0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (text.isEmpty()) return VoiceCommand.Unknown(rawInput)

        // Системные и медиа-команды
        when {
            text.contains("следующ") || text.contains("дальше трек") -> return VoiceCommand.MediaNext
            text.contains("предыдущ") || text.contains("назад трек") -> return VoiceCommand.MediaPrev
            text.contains("выключи звук") || text.contains("без звука") || text == "мут" -> return VoiceCommand.MuteToggle
            text.contains("громче") || text.contains("прибавь звук") -> return VoiceCommand.VolumeUp
            text.contains("тише") || text.contains("убавь звук") -> return VoiceCommand.VolumeDown
            text.contains("пауза") || text.contains("останови музыку") || text.contains("стоп музыка") -> return VoiceCommand.MediaPlayPause
            text.contains("включи музыку") || text.contains("продолжи музыку") || text == "играй" -> return VoiceCommand.MediaPlayPause
            text == "домой" || text.contains("на главный экран") -> return VoiceCommand.GoHome
        }

        // Команда звонка ("позвони ...", "набери ...")
        for (prefix in listOf("позвони ", "позвонить ", "набери ", "вызов ")) {
            if (text.startsWith(prefix)) {
                val target = text.removePrefix(prefix).trim()
                if (target.isNotBlank()) return VoiceCommand.Call(target)
            }
        }

        // Определение навигатора
        val (navApp, cleanedAfterNav) = extractNavApp(text)

        // Удаляем префикс маршрута
        var query = cleanedAfterNav.trim()
        for (prefix in navPrefixes) {
            if (query.startsWith(prefix)) {
                query = query.removePrefix(prefix).trim()
                break
            }
        }
        // Повторно подчистим хвост вроде "через ..." или предлоги
        query = query
            .removePrefix("до ")
            .removePrefix("в ")
            .removePrefix("на ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val looksLikeNav = navApp != NavApp.DEFAULT || navPrefixes.any { text.startsWith(it) }
        return if (looksLikeNav && query.isNotBlank()) {
            VoiceCommand.Navigate(navApp = navApp, query = query)
        } else {
            VoiceCommand.Unknown(rawInput)
        }
    }

    private fun extractNavApp(text: String): Pair<NavApp, String> {
        for (kw in yandexKeywords) {
            if (text.contains(kw)) {
                return NavApp.YANDEX to text.replace(kw, " ").replace(Regex("\\s+"), " ").trim()
            }
        }
        for (kw in twoGisKeywords) {
            if (text.contains(kw)) {
                return NavApp.TWO_GIS to text.replace(kw, " ").replace(Regex("\\s+"), " ").trim()
            }
        }
        for (kw in googleKeywords) {
            if (text.contains(kw)) {
                return NavApp.GOOGLE to text.replace(kw, " ").replace(Regex("\\s+"), " ").trim()
            }
        }
        return NavApp.DEFAULT to text
    }
}
