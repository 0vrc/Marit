package com.maritime.app.licences

import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LicenceBookTest {
    private val file = "MariTime third-party licences v1\n" +
        "@lib\tjiff\t1.1.1\tUnlicense OR MIT\tCopyright (c) 2015 Andrew Gallant\taaaa1111,bbbb2222\n" +
        "@lib\tnone\t1\tMIT\tx\t\n" +
        "@@text\taaaa1111\tMIT\nFirst line\n\nSecond line\n@@end\n" +
        "@@text\tbbbb2222\tUnlicense\nFree\n@@end\n"

    private fun parse(text: String) = LicenceBook.parse(StringReader(text).buffered())

    @Test
    fun parsesLibrariesAndTheirTexts() {
        val book = parse(file)
        assertEquals(listOf("jiff", "none"), book.libraries.map { it.name })
        assertEquals(listOf("aaaa1111", "bbbb2222"), book.libraries[0].textIds)
        assertEquals(emptyList<String>(), book.libraries[1].textIds)
        assertEquals(
            listOf(LicenceText("MIT", "First line\n\nSecond line"), LicenceText("Unlicense", "Free")),
            book.textsOf(book.libraries[0]),
        )
    }

    @Test
    fun refusesAFileWithoutTheHeader() {
        assertThrows(IllegalArgumentException::class.java) { parse("nonsense\n") }
    }

    @Test
    fun refusesATextThatNeverEnds() {
        assertThrows(IllegalStateException::class.java) { parse("MariTime third-party licences v1\n@@text\ta\tMIT\nbody\n") }
    }

    @Test
    fun paragraphs_joinWrappedProseAndKeepLists() {
        val body = "Permission is hereby\ngranted, free of charge.\n\n\n  indented\n  block\n\n* one\n* two\n"
        assertEquals(
            listOf("Permission is hereby granted, free of charge.", "  indented\n  block", "* one\n* two"),
            licenceParagraphs(body),
        )
    }
}
