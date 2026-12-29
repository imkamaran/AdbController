package com.adbcontroller.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryListingTest {

    private val entries = listOf(
        FileEntry("Photos", "/Photos", true, 4096),
        FileEntry("a.JPG", "/a.JPG", false, 25),
        FileEntry("b.jpg", "/b.jpg", false, 25),
        FileEntry("notes.txt", "/notes.txt", false, 100)
    )

    @Test
    fun searchMatchesNamesIgnoringCaseAndOuterWhitespace() {
        fun search(query: String) = DirectoryListing.visibleEntries(entries, query, DirectoryListing.Sort.NAME)
        assertEquals(entries, search("  "))
        assertEquals(entries.subList(1, 3), search(" .jpg "))
        assertEquals(entries.take(1), search("photo"))
        assertTrue(search("/").isEmpty())
    }

    @Test
    fun sortingKeepsFoldersFirstAndBreaksSizeTiesByName() {
        val largest = DirectoryListing.visibleEntries(entries, "", DirectoryListing.Sort.LARGEST)
        assertEquals(listOf("Photos", "notes.txt", "a.JPG", "b.jpg"), largest.map { it.name })
        val smallest = DirectoryListing.visibleEntries(entries, ".", DirectoryListing.Sort.SMALLEST)
        assertEquals(entries.drop(1), smallest)
    }

    @Test
    fun statListingKeepsSpacesInNames() {
        val output = """
            @@ADBC_STAT
            drwxrwx--x/3488/1757260680/.
            drwxrwx--x/3488/1757260680/..
            drwxrwx--x/3488/1757260680/System Volume Information
            -rw-rw----/1024/1757260680/my notes.txt
            lrwxrwxrwx/21/1757260680/link to dir
            lrwxrwxrwx/9/1757260680/link to file
            @@ADBC_LINKDIRS
            link to dir
        """.trimIndent()

        val result = DirectoryListing.parse(output, "/sdcard")

        assertNull(result.error)
        val byName = result.entries.associateBy { it.name }
        assertEquals(setOf("System Volume Information", "my notes.txt", "link to dir", "link to file"), byName.keys)

        val folder = byName.getValue("System Volume Information")
        assertTrue(folder.isDirectory)
        assertEquals("/sdcard/System Volume Information", folder.path)

        assertEquals(1024L, byName.getValue("my notes.txt").size)
        assertTrue(byName.getValue("link to dir").isDirectory)
        assertFalse(byName.getValue("link to file").isDirectory)
    }

    @Test
    fun foldersAreListedFirst() {
        val output = "@@ADBC_STAT\n-rw-r--r--/1/0/a.txt\ndrwxr-xr-x/0/0/z dir\n@@ADBC_LINKDIRS\n"
        val names = DirectoryListing.parse(output, "/sdcard").entries.map { it.name }
        assertEquals(listOf("z dir", "a.txt"), names)
    }

    @Test
    fun emptyFolderIsNotAnError() {
        val result = DirectoryListing.parse("@@ADBC_STAT\n@@ADBC_LINKDIRS\n", "/sdcard/empty")
        assertTrue(result.entries.isEmpty())
        assertNull(result.error)
    }

    @Test
    fun lsFallbackUnescapesNames() {
        // Android 9's toybox ls escapes spaces in its output.
        val output = """
            @@ADBC_LS
            total 8
            drwxrwx--x 2 root sdcard_rw 3488 2026-09-07 16:58 System\ Volume\ Information
        """.trimIndent()

        val entry = DirectoryListing.parse(output, "/storage/usb").entries.single()

        assertEquals("System Volume Information", entry.name)
        assertEquals("/storage/usb/System Volume Information", entry.path)
        assertTrue(entry.isDirectory)
    }

    @Test
    fun unescapeHandlesOctalUtf8AndBackslashes() {
        assertEquals("café", DirectoryListing.unescape("caf\\303\\251"))
        assertEquals("a\\b", DirectoryListing.unescape("a\\\\b"))
        assertEquals("plain", DirectoryListing.unescape("plain"))
    }

    @Test
    fun missingFolderReportsAnError() {
        val output = "/system/bin/sh: cd: /sdcard/System\\ Volume\\ Information: No such file or directory"
        val result = DirectoryListing.parse(output, "/sdcard/System\\ Volume\\ Information")
        assertTrue(result.entries.isEmpty())
        assertEquals("This folder doesn't exist", result.error)
    }

    @Test
    fun permissionDeniedReportsAnError() {
        val result = DirectoryListing.parse("/system/bin/sh: cd: /data: Permission denied", "/data")
        assertEquals("Permission denied", result.error)
    }
}
