package com.maritime.app.position

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.maritime.app.map.formatOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OperationalTimeStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    // One file per value: on Windows, DataStore cannot replace a file that an earlier instance read.
    private fun open(job: Job, name: String = "settings") = DataStoreOperationalTime(
        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { folder.root.resolve("$name.preferences_pb") },
    )

    @Test
    fun everyKindSurvivesRestart() = runBlocking {
        val values = listOf(OperationalTime.NotSet, OperationalTime.Zone("Asia/Dubai"), OperationalTime.FixedOffset(19800), OperationalTime.FixedOffset(-34200))
        for ((index, value) in values.withIndex()) {
            val first = Job()
            open(first, "v$index").set(value)
            first.cancelAndJoin()
            val second = Job()
            assertEquals(value, open(second, "v$index").value.first())
            second.cancelAndJoin()
        }
    }

    @Test
    fun emptyStore_isNotSet() = runBlocking {
        val job = Job()
        assertEquals(OperationalTime.NotSet, open(job).value.first())
        job.cancelAndJoin()
    }

    @Test
    fun fixedOffsetLabels() {
        assertEquals("UTC+5:30", formatOffset(19800))
        assertEquals("UTC−9:30", formatOffset(-34200))
    }

    @Test
    fun copiedCoordinatesAreDecimalDegrees() {
        assertEquals("10.31570, 123.88540", decimalDegrees(10.3157, 123.8854))
        assertEquals("-33.85000, -170.00000", decimalDegrees(-33.85, 190.0))
    }
}
