package com.maritime.app.search

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {
    private val cebu = SearchPick("Cebu", 10.3, 123.9)
    private val fiji = SearchPick("Fiji", -17.8, 177.9, isCountry = true)
    private val point = SearchPick(null, 1.5, -2.5)

    @Test
    fun newestFirst_andAPickedPlaceMovesToTheTop() {
        assertEquals(listOf(fiji, cebu), addRecent(listOf(cebu), fiji))
        assertEquals(listOf(cebu, fiji), addRecent(listOf(fiji, cebu), cebu))
    }

    @Test
    fun keepsTwenty() {
        val full = (1..20).map { SearchPick("P$it", it.toDouble(), 0.0) }
        val result = addRecent(full, cebu)
        assertEquals(20, result.size)
        assertEquals(listOf(cebu, full[0]), result.take(2))
        assertEquals(full[18], result.last())
    }

    @Test
    fun encodingKeepsAnyName() {
        val odd = SearchPick("Port |\nA%b\u00e9 \u5317", 0.0, 0.0)
        val list = listOf(odd, point, fiji, SearchPick("", 3.0, 4.0))
        assertEquals(list, decodeRecent(encodeRecent(list)))
    }

    @Test
    fun damagedValueGivesWhatCanBeRead() {
        assertEquals(emptyList<SearchPick>(), decodeRecent(null))
        assertEquals(emptyList<SearchPick>(), decodeRecent("garbage\n|||\nA|x|1|false\nA|91|1|false\nA|1|1|maybe"))
        assertEquals(listOf(cebu), decodeRecent("junk\n" + encodeRecent(listOf(cebu))))
    }
}
