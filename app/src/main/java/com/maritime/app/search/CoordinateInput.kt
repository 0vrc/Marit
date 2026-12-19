package com.maritime.app.search

import java.util.Locale
import kotlin.math.abs

sealed interface CoordinateInput {
    /** A name to search for. */
    data object NotCoordinates : CoordinateInput

    /** Digits that do not make one clear position, such as half of a pair or 75 minutes. */
    data object Unclear : CoordinateInput

    data class Point(val latitude: Double, val longitude: Double) : CoordinateInput
}

private const val MARKS = "°º'′’\"″”"
private const val NUMBER = """\d+(?:\.\d+)?"""
private val COORDINATE_LIKE = Regex("""[NSEW]?\s*[+-]?\s*\d[\d\s.,;:NSEW+\-$MARKS]*""")
private val SIGNED_NUMBER = Regex("[+-]?$NUMBER")
private val DECIMAL_COMMA = Regex("""(?<=\d),(?=\d)""")
private val DASH_BETWEEN_PARTS = Regex("""(?<=[\d$MARKS])-(?=\d)""")
private val HALF = Regex(
    """([NSEW])?\s*([+-])?($NUMBER)(?:\s*[°º]\s*|\s+|$|(?=[NSEW]))""" +
        """(?:($NUMBER)(?:\s*['′’](?!['′’])\s*|\s+|$|(?=[NSEW]))(?:($NUMBER)\s*(?:["″”]|''|′′|’’)?\s*)?)?([NSEW])?""",
)

private class Half(val degrees: Double, val parts: Int, val letter: Char?)

/**
 * Reads decimal degrees, degrees and decimal minutes, or degrees, minutes and seconds, with signs or N, S, E, W.
 * Without letters the latitude comes first. Anything that could be read two ways is [CoordinateInput.Unclear],
 * because a wrong position is worse than none.
 */
fun parseCoordinates(text: String): CoordinateInput {
    val clean = text.trim().uppercase(Locale.ROOT).replace('−', '-').replace('–', '-')
    if (!COORDINATE_LIKE.matches(clean)) return CoordinateInput.NotCoordinates
    return readPair(clean.replace(':', ' ')) ?: CoordinateInput.Unclear
}

private fun readPair(text: String): CoordinateInput.Point? {
    val letters = text.count { it in "NSEW" }
    if (letters != 0 && letters != 2) return null
    val halves = split(text, hasLetters = letters == 2) ?: return null
    val first = readHalf(halves.first) ?: return null
    val second = readHalf(halves.second) ?: return null

    val (latitude, longitude) = when {
        letters == 0 -> if (first.parts == second.parts) first to second else return null
        first.letter in NORTH_SOUTH && second.letter in EAST_WEST -> first to second
        first.letter in EAST_WEST && second.letter in NORTH_SOUTH -> second to first
        else -> return null
    }
    if (abs(latitude.degrees) > 90 || abs(longitude.degrees) > 180) return null
    return CoordinateInput.Point(latitude.degrees, longitude.degrees)
}

private val NORTH_SOUTH = setOf('N', 'S')
private val EAST_WEST = setOf('E', 'W')

private fun split(text: String, hasLetters: Boolean): Pair<String, String>? {
    val commas = text.count { it == ',' }
    val tight = DECIMAL_COMMA.findAll(text).count()
    // "10,5 123,9" uses decimal commas. A single comma between digits, as in "10.5,123.9", separates the pair.
    val commasAreDecimal = hasLetters || ';' in text || (tight == 2 && commas in 2..3)
    val plain = (if (commasAreDecimal) text.replace(DECIMAL_COMMA, ".") else text)
        .let { if (hasLetters) it.replace(DASH_BETWEEN_PARTS, " ") else it }

    val pieces = plain.split(',', ';')
    if (pieces.size == 2) return pieces[0] to pieces[1]
    if (pieces.size > 2) return null
    val at = if (hasLetters) {
        val firstLetter = plain.indexOfFirst { it in "NSEW" }
        if (firstLetter == 0) plain.indexOfLast { it in "NSEW" } else firstLetter + 1
    } else {
        val numbers = SIGNED_NUMBER.findAll(plain).toList()
        if (numbers.size !in setOf(2, 4, 6)) return null
        numbers[numbers.size / 2].range.first
    }
    return plain.substring(0, at) to plain.substring(at)
}

private fun readHalf(text: String): Half? {
    val (lead, sign, degrees, minutes, seconds, trail) = HALF.matchEntire(text.trim())?.destructured ?: return null
    val letter = lead + trail
    if (letter.length > 1 || (letter.isNotEmpty() && sign.isNotEmpty())) return null
    // Only the last part may have a fraction.
    if (minutes.isNotEmpty() && '.' in degrees || seconds.isNotEmpty() && '.' in minutes) return null
    val m = minutes.toDoubleOrNull() ?: 0.0
    val s = seconds.toDoubleOrNull() ?: 0.0
    if (m >= 60 || s >= 60) return null
    val value = degrees.toDouble() + m / 60 + s / 3600
    val parts = listOf(degrees, minutes, seconds).count { it.isNotEmpty() }
    val negative = sign == "-" || letter == "S" || letter == "W"
    return Half(if (negative && value != 0.0) -value else value, parts, letter.firstOrNull())
}
