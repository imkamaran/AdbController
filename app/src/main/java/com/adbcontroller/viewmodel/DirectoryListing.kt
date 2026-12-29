package com.adbcontroller.viewmodel

import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lists a directory on the target device.
 *
 * Names are read from `stat -c '%A/%s/%Y/%n'` rather than from `ls -la`: some `ls` builds (for
 * example Android 9's toybox) escape special characters such as spaces in their output, which
 * would turn "System Volume Information" into "System\ Volume\ Information". `stat` prints names
 * verbatim, and "/" separates the fields because it can never appear in a file name.
 */
object DirectoryListing {

    enum class Sort { NAME, LARGEST, SMALLEST }

    /** Start from the folder-first, alphabetical listing returned by parse. */
    fun visibleEntries(entries: List<FileEntry>, query: String, sort: Sort): List<FileEntry> {
        val term = query.trim()
        val matches = if (term.isEmpty()) entries else entries.filter {
            it.name.contains(term, ignoreCase = true)
        }
        if (sort == Sort.NAME) return matches

        // Stable sorting keeps folders and files of equal size in name order.
        val (folders, files) = matches.partition { it.isDirectory }
        return folders + if (sort == Sort.LARGEST) files.sortedByDescending { it.size }
            else files.sortedBy { it.size }
    }

    data class Result(val entries: List<FileEntry>, val error: String?)

    private const val STAT_MARKER = "@@ADBC_STAT"
    private const val LINK_DIRS_MARKER = "@@ADBC_LINKDIRS"
    private const val LS_MARKER = "@@ADBC_LS"

    private val PERMISSIONS_REGEX = Regex("^[-dlcbps][-rwxsStTl]{9}[.+@]?$")
    private val LS_REGEX =
        Regex("^([-dlcbps][^\\s]{9,})\\s+(?:\\d+\\s+)?\\S+\\s+(\\S+)\\s+([\\d,\\s]*?)\\s*(\\d{4}-\\d{2}-\\d{2})\\s+(\\d{2}:\\d{2})\\s+(.+)$")

    /** Shell command that prints the listing of [dir] in the format [parse] understands. */
    fun command(dir: String): String =
        "cd ${DeviceViewModel.shellQuote(dir)} || exit 1; " +
            "if command -v stat >/dev/null 2>&1; then " +
            "echo $STAT_MARKER; stat -c '%A/%s/%Y/%n' -- .* * 2>/dev/null; " +
            "echo $LINK_DIRS_MARKER; for f in .* *; do [ -L \"\$f\" ] && [ -d \"\$f\" ] && echo \"\$f\"; done; " +
            "else echo $LS_MARKER; ls -la; fi"

    fun parse(output: String, dir: String): Result {
        val lines = output.lines().map { it.trimEnd('\r') }
        val statIndex = lines.indexOf(STAT_MARKER)
        val lsIndex = lines.indexOf(LS_MARKER)

        if (statIndex >= 0) {
            val linkDirsIndex = lines.indexOf(LINK_DIRS_MARKER).let { if (it < 0) lines.size else it }
            val linkDirs = lines.drop(linkDirsIndex + 1).toSet()
            val entries = lines.subList(statIndex + 1, linkDirsIndex).mapNotNull { parseStatLine(it, dir, linkDirs) }
            return Result(sorted(entries), null)
        }
        if (lsIndex >= 0) {
            val entries = lines.drop(lsIndex + 1).mapNotNull { parseLsLine(it, dir) }
            return Result(sorted(entries), null)
        }
        // `cd` failed before any marker was printed: the output is the shell's error message.
        return Result(emptyList(), friendlyError(output))
    }

    private fun parseStatLine(line: String, dir: String, linkDirs: Set<String>): FileEntry? {
        val parts = line.split("/", limit = 4)
        if (parts.size != 4) return null
        val (permissions, size, mtime, name) = parts
        if (!PERMISSIONS_REGEX.matches(permissions) || name.isEmpty() || name == "." || name == "..") return null
        val isLink = permissions.startsWith("l")
        return FileEntry(
            name = name,
            path = DeviceViewModel.joinPath(dir, name),
            isDirectory = permissions.startsWith("d") || (isLink && name in linkDirs),
            size = size.toLongOrNull() ?: 0,
            permissions = permissions,
            date = mtime.toLongOrNull()?.let { formatDate(it) }.orEmpty(),
            isLink = isLink
        )
    }

    /** Fallback for devices without `stat`; undoes the escaping some `ls` builds apply. */
    private fun parseLsLine(line: String, dir: String): FileEntry? {
        val m = LS_REGEX.find(line.trim()) ?: return null
        val permissions = m.groupValues[1]
        val isLink = permissions.startsWith("l")
        var rawName = m.groupValues[6]
        if (isLink) rawName = rawName.substringBefore(" -> ")
        val name = unescape(rawName)
        if (name == "." || name == "..") return null
        return FileEntry(
            name = name,
            path = DeviceViewModel.joinPath(dir, name),
            isDirectory = permissions.startsWith("d") || isLink,
            size = m.groupValues[3].trim().toLongOrNull() ?: 0,
            permissions = permissions,
            date = "${m.groupValues[4]} ${m.groupValues[5]}",
            isLink = isLink
        )
    }

    /** Reverses `ls -b` style escaping: `\ ` → space, `\\` → `\`, `\ooo` → byte. */
    internal fun unescape(name: String): String {
        if (!name.contains('\\')) return name
        val bytes = ByteArrayOutputStream()
        var i = 0
        while (i < name.length) {
            val c = name[i]
            if (c != '\\' || i + 1 >= name.length) {
                bytes.write(c.toString().toByteArray(Charsets.UTF_8))
                i++
                continue
            }
            val next = name[i + 1]
            if (next in '0'..'7') {
                var value = 0
                var j = i + 1
                while (j < name.length && j < i + 4 && name[j] in '0'..'7') {
                    value = value * 8 + (name[j] - '0')
                    j++
                }
                bytes.write(value and 0xFF)
                i = j
                continue
            }
            val replacement = when (next) {
                'n' -> '\n'
                't' -> '\t'
                'r' -> '\r'
                else -> next
            }
            bytes.write(replacement.toString().toByteArray(Charsets.UTF_8))
            i += 2
        }
        return bytes.toString(Charsets.UTF_8.name())
    }

    private fun friendlyError(output: String): String {
        val message = output.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        return when {
            message.contains("Permission denied", ignoreCase = true) -> "Permission denied"
            message.contains("No such file", ignoreCase = true) ||
                message.contains("not found", ignoreCase = true) -> "This folder doesn't exist"
            message.isNotEmpty() -> message
            else -> "Couldn't open this folder"
        }
    }

    private fun sorted(entries: List<FileEntry>) =
        entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })

    private fun formatDate(epochSeconds: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochSeconds * 1000))
}
