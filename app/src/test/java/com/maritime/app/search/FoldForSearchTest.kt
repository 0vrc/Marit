package com.maritime.app.search

import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Test

class FoldForSearchTest {
    /** `test_build_index.py` has the same pairs. Both sides must agree or a name cannot be found. */
    @Test
    fun foldsLikeTheIndexScript() {
        mapOf(
            "São Paulo" to "sao paulo",
            "Łódź" to "lodz",
            "Aix-en-Provence" to "aix en provence",
            "N’Djaména" to "ndjamena",
            "St. John's" to "st johns",
            "Straße, Ærø" to "strasse aero",
            "İzmir" to "izmir",
            "Αθήνας" to "αθηνασ",
            "Йошкар-Ола" to "иошкар ола",
            "दिल्ली" to "दिलली",
            "서울" to Normalizer.normalize("서울", Normalizer.Form.NFKD),
            "東京" to "東京",
            "  " to "",
        ).forEach { (text, folded) -> assertEquals(text, folded, foldForSearch(text)) }
    }
}
