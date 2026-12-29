package com.adbcontroller.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionToolsTest {
    @Test fun batchActionsStayInTheSelectedDirectory() {
        val entry = FileEntry("my notes.txt", "/sdcard/my notes.txt", false)
        assertEquals(true, validSelection("/sdcard", listOf(entry)))
        assertEquals(false, validSelection("/system", listOf(entry)))
        assertEquals(false, validSelection("/sdcard", listOf(entry.copy(name = "..", path = "/sdcard/.."))))
        assertEquals(false, validSelection("/sdcard", listOf(entry.copy(name = "a/b", path = "/sdcard/a/b"))))
        assertEquals(true, validSelection("/", listOf(FileEntry("data", "/data", true))))
    }

    @Test fun reconnectIsBoundedAndSkipsAuthorizationFailures() {
        assertEquals(listOf(0L), connectionDelays(false, false))
        assertEquals(3, connectionDelays(true, false).size)
        assertEquals(true, connectionDelays(false, true).all { it > 0 })
        assertEquals(true, shouldRetry(java.net.ConnectException(), false))
        assertEquals(true, shouldRetry(java.net.SocketTimeoutException(), false))
        assertEquals(false, shouldRetry(java.net.SocketTimeoutException(), true))
        assertEquals(false, shouldRetry(IllegalStateException(), false))
    }

    @Test fun batteryUsesServiceWhenSysfsIsRestricted() {
        val dump = "Current Battery Service state:\r\n  level: 45\r\n  scale: 100\r\n  status: 2\r\n  temperature: 301"
        assertEquals(BatteryReading(45, "Charging", 301), parseBattery(dump, "Permission denied", "", ""))
    }

    @Test fun batteryHandlesDifferentScalesAndFallbacks() {
        assertEquals(75, parseBattery("level: 150\nscale: 200", "", "", "").percent)
        assertEquals(BatteryReading(60, "Full", 240), parseBattery("scale: 0\nlevel: 0", "60", "Full", "240"))
        assertEquals(BatteryReading(null, "", null), parseBattery("", "101", "Permission denied", "error"))
        assertEquals(0, parseBattery("level: 0", "42", "", "").percent)
    }

    @Test fun historyKeepsLastFiftyDistinctCommandsNewestFirst() {
        val history = (0..60).fold(emptyList<String>()) { acc, i -> recentCommands(acc, "cmd $i") }
        val next = recentCommands(history, "cmd 34")
        assertEquals(50, next.distinct().size)
        assertEquals("cmd 34", next.first())
        assertEquals("cmd 11", next.last())
        assertEquals(next, recentCommands(next, "  "))
    }

    @Test fun toggleDoesNotMutateSavedSelection() {
        val old = setOf("files")
        assertEquals(setOf("shell"), old.toggled("shell").toggled("files"))
        assertEquals(setOf("files"), old)
    }
}
