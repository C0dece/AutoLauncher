package com.autolauncher.telemetry

/**
 * Общий протокол ELM327 для USB и Bluetooth реализаций.
 * Инициализация: ATZ -> ATE0 -> ATSP0.
 * Опрос PID: RPM (010C), Coolant (0105), Speed (010D), Voltage (ATRV), MAF (0110), Throttle (0111).
 */
object Elm327Parser {
    val INIT_COMMANDS = listOf("ATZ", "ATE0", "ATSP0")

    fun cleanResponse(raw: String): String =
        raw.replace("\r", " ")
            .replace("\n", " ")
            .replace(">", "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .uppercase()

    fun parseRpm(raw: String): Int? {
        val bytes = extractPidBytes(raw, "41", "0C", count = 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 4
    }

    fun parseCoolantTempC(raw: String): Int? {
        val bytes = extractPidBytes(raw, "41", "05", count = 1) ?: return null
        return bytes[0] - 40
    }

    fun parseSpeedKmh(raw: String): Int? {
        val bytes = extractPidBytes(raw, "41", "0D", count = 1) ?: return null
        return bytes[0]
    }

    fun parseThrottlePercent(raw: String): Float? {
        val bytes = extractPidBytes(raw, "41", "11", count = 1) ?: return null
        return (bytes[0] * 100f) / 255f
    }

    fun parseMafGps(raw: String): Float? {
        val bytes = extractPidBytes(raw, "41", "10", count = 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 100f
    }

    fun parseVoltageV(raw: String): Float? {
        val cleaned = cleanResponse(raw)
        val match = Regex("(\\d{1,2}\\.\\d{1,2})V?").find(cleaned) ?: return null
        return match.groupValues[1].toFloatOrNull()
    }

    /** Приблизительный мгновенный расход (л/ч) по MAF для бензинового HR15DE (AFR 14.7, плотность 745 г/л). */
    fun estimateFuelRateLph(mafGps: Float?): Float? {
        if (mafGps == null || mafGps < 0f) return null
        return (mafGps * 3600f) / (14.7f * 745f)
    }

    private fun extractPidBytes(raw: String, modeHex: String, pidHex: String, count: Int): List<Int>? {
        val cleaned = cleanResponse(raw)
        if (cleaned.contains("NO DATA") || cleaned.contains("UNABLE") || cleaned.contains("ERROR")) {
            return null
        }
        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        val idx = tokens.indices.firstOrNull { i ->
            i + 1 + count < tokens.size && tokens[i] == modeHex && tokens[i + 1] == pidHex
        } ?: return null

        return (0 until count).mapNotNull { offset ->
            tokens[idx + 2 + offset].toIntOrNull(16)
        }.takeIf { it.size == count }
    }
}
