package com.maritime.app.licences

import java.io.BufferedReader

data class LicenceLibrary(
    val name: String,
    val version: String,
    val licence: String,
    val copyright: String,
    val textIds: List<String>,
)

data class LicenceText(val title: String, val body: String)

/** The file written by `tools/licences/build_licences.py`. */
class LicenceBook(val libraries: List<LicenceLibrary>, private val texts: Map<String, LicenceText>) {
    fun textsOf(library: LicenceLibrary): List<LicenceText> = library.textIds.mapNotNull(texts::get)

    companion object {
        private const val HEADER = "MariTime third-party licences v1"

        fun parse(reader: BufferedReader): LicenceBook {
            require(reader.readLine() == HEADER) { "Not a licence file" }
            val libraries = mutableListOf<LicenceLibrary>()
            val texts = mutableMapOf<String, LicenceText>()
            while (true) {
                val line = reader.readLine() ?: break
                val fields = line.split('\t')
                when (fields[0]) {
                    "@lib" -> libraries += LicenceLibrary(
                        fields[1], fields[2], fields[3], fields[4],
                        fields[5].split(',').filter { it.isNotEmpty() },
                    )
                    "@@text" -> {
                        val body = StringBuilder()
                        while (true) {
                            val next = reader.readLine() ?: error("Text ${fields[1]} has no end")
                            if (next == "@@end") break
                            if (body.isNotEmpty()) body.append('\n')
                            body.append(next)
                        }
                        texts[fields[1]] = LicenceText(fields[2], body.toString())
                    }
                    else -> error("Unexpected line: ${line.take(40)}")
                }
            }
            return LicenceBook(libraries, texts)
        }
    }
}

/**
 * Splits a licence text into blocks for a lazy list. Hard-wrapped prose is joined into one line so it wraps to
 * the screen; blocks with indents, bullets or numbers keep their line breaks.
 */
fun licenceParagraphs(body: String): List<String> =
    body.split(Regex("\n\\s*\n")).map { it.trimEnd() }.filter { it.isNotBlank() }.map { block ->
        val lines = block.split('\n')
        val structured = lines.any { it.startsWith(" ") || it.startsWith("\t") || it.matches(Regex("^([*\\-#|]|\\d+[.)]|\\([a-z0-9]+\\)).*")) }
        if (structured) block else lines.joinToString(" ") { it.trim() }
    }
