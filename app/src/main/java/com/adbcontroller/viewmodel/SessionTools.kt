package com.adbcontroller.viewmodel

import kotlin.math.roundToInt

internal data class BatteryReading(val percent: Int?, val status: String, val tenths: Int?)

internal fun parseBattery(dump: String, capacity: String, status: String, temperature: String): BatteryReading {
    val fields = dump.lineSequence().map { it.trim() }.associate {
        it.substringBefore(':').trim().lowercase() to it.substringAfter(':', "").trim()
    }
    val level = fields["level"]?.toIntOrNull()
    val scale = fields["scale"]?.toIntOrNull() ?: 100
    val percent = if (level != null && scale > 0 && level in 0..scale) {
        (level * 100.0 / scale).roundToInt()
    } else capacity.toIntOrNull()?.takeIf { it in 0..100 }
    val state = when (fields["status"]) {
        "2" -> "Charging"
        "3" -> "Discharging"
        "4" -> "Not charging"
        "5" -> "Full"
        else -> status.takeIf { it.lowercase() in setOf("charging", "discharging", "not charging", "full") }.orEmpty()
    }
    return BatteryReading(percent, state, fields["temperature"]?.toIntOrNull() ?: temperature.toIntOrNull())
}

internal fun connectionDelays(reconnect: Boolean, afterPairing: Boolean): List<Long> = when {
    reconnect -> listOf(1000L, 3000L, 6000L)
    afterPairing -> listOf(600L, 1200L, 2200L, 3500L)
    else -> listOf(0L)
}

internal fun shouldRetry(error: Exception, awaitingApproval: Boolean): Boolean =
    !awaitingApproval && (error is java.net.SocketException ||
        error is java.net.SocketTimeoutException || error is java.io.EOFException)

internal fun validSelection(folder: String, entries: List<FileEntry>): Boolean =
    folder.startsWith('/') && entries.all { entry ->
        entry.name.isNotBlank() && entry.name != "." && entry.name != ".." &&
            '/' !in entry.name && '\u0000' !in entry.name &&
            entry.path == folder.trimEnd('/') + "/" + entry.name
    }

internal fun recentCommands(previous: List<String>, command: String): List<String> =
    if (command.isBlank()) previous else (listOf(command) + (previous - command)).take(50)

internal fun Set<String>.toggled(item: String): Set<String> =
    if (item in this) this - item else this + item
