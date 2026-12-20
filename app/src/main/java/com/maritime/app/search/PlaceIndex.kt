package com.maritime.app.search

import android.content.Context
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.maritime.app.regions.AreaNamer
import com.maritime.app.regions.RegionBounds
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.util.Locale

enum class PlaceKind { Country, Settlement, Port }

/** [country] is an ISO 3166 code. [region] is empty when the source has none. */
data class IndexedPlace(
    val kind: PlaceKind,
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
)

fun interface PlaceIndex {
    /** Blocking. Best match first, or null when the bundled data cannot be read. */
    fun find(query: String): List<IndexedPlace>?
}

/** Reads `assets/search/places.db`, which `tools/search/build_index.py` builds. */
class SqlitePlaceIndex(private val context: Context) : PlaceIndex, AreaNamer {
    private val database by lazy {
        SQLiteDatabase.openDatabase(install().path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
    }

    override fun find(query: String): List<IndexedPlace>? {
        val folded = foldForSearch(query)
        if (folded.isEmpty()) return emptyList()
        val match = folded.split(' ').joinToString(" ") { "$it*" }
        return try {
            database.rawQuery(FIND, arrayOf(match, folded)).use { row ->
                buildList {
                    while (row.moveToNext()) {
                        add(
                            IndexedPlace(
                                PlaceKind.entries[row.getInt(0)], row.getString(1), row.getString(2), row.getString(3),
                                row.getDouble(4), row.getDouble(5),
                            ),
                        )
                    }
                }
            }
        } catch (e: SQLException) {
            failed(e)
        } catch (e: IOException) {
            failed(e)
        }
    }

    override fun largestPlaceIn(bounds: RegionBounds): String? {
        val (south, west, north, east) = bounds
        val eastOfWest = "longitude >= CAST(?3 AS REAL)"
        val westOfEast = "longitude <= CAST(?4 AS REAL)"
        return try {
            // Reads every row, which is fine once for each download.
            database.rawQuery(
                """SELECT name FROM place WHERE kind != ${PlaceKind.Country.ordinal}
                    AND latitude BETWEEN CAST(?1 AS REAL) AND CAST(?2 AS REAL)
                    AND ($eastOfWest ${if (west > east) "OR" else "AND"} $westOfEast)
                    ORDER BY score DESC LIMIT 1""",
                arrayOf(south.toString(), north.toString(), west.toString(), east.toString()),
            ).use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (e: SQLException) {
            failed(e)
            null
        } catch (e: IOException) {
            failed(e)
            null
        }
    }

    private fun failed(e: Exception): List<IndexedPlace>? {
        Log.e("MariTime", "place index unreadable: ${e.javaClass.simpleName}")
        return null
    }

    /** SQLite needs a real file, so the asset is copied once for each install or update of the app. */
    private fun install(): File {
        val folder = File(context.noBackupFilesDir, "search")
        val installedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val file = File(folder, "places-$installedAt.db")
        if (file.exists()) return file
        folder.deleteRecursively()
        folder.mkdirs()
        // The rename comes last, so a copy that was cut short is never opened.
        val partial = File(folder, "partial")
        context.assets.open("search/places.db").use { asset -> partial.outputStream().use { asset.copyTo(it) } }
        if (!partial.renameTo(file)) throw IOException("rename failed")
        return file
    }

    private companion object {
        // An exact name beats a name that starts with the query, which beats any other match. Size decides the rest.
        const val FIND = """
            SELECT kind, name, region, country, latitude, longitude FROM place
            WHERE id IN (SELECT docid FROM place_terms WHERE terms MATCH ?1)
            ORDER BY score * CASE
                WHEN folded_name = ?2 THEN 100
                WHEN substr(folded_name, 1, length(?2)) = ?2 THEN 10
                ELSE 1 END DESC, id
            LIMIT 30"""
    }
}

private val REPLACED = mapOf(
    'ø' to "o", 'ł' to "l", 'đ' to "d", 'ð' to "d", 'þ' to "th", 'ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'ı' to "i",
    'ħ' to "h", 'ς' to "σ",
) + ".'’‘ʻʼ`´".associateWith { "" }

/** Lower case, no accents, words split by one space. `fold` in `build_index.py` must give the same result. */
fun foldForSearch(text: String): String {
    val plain = buildString { text.lowercase(Locale.ROOT).forEach { append(REPLACED[it] ?: it) } }
    val kept = buildString {
        Normalizer.normalize(plain, Normalizer.Form.NFKD).codePoints().forEach { c ->
            when {
                Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> Unit
                Character.isLetter(c) || Character.getType(c) in KEPT_TYPES -> appendCodePoint(c)
                else -> append(' ')
            }
        }
    }
    return kept.split(' ').filter { it.isNotEmpty() }.joinToString(" ")
}

private val KEPT_TYPES = setOf(
    Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER, Character.COMBINING_SPACING_MARK,
).map { it.toInt() }.toSet()
