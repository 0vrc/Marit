package com.maritime.app.onboarding

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {
    private class FakeStore(seen: Boolean, private val broken: Boolean = false) : WelcomeStore {
        override val seen = MutableStateFlow(seen)
        override suspend fun markSeen() {
            if (broken) throw IOException("disk full")
            seen.value = true
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun firstStart_showsTheWelcomeOnce() {
        val store = FakeStore(seen = false)
        val model = WelcomeViewModel(store)
        assertEquals(true, model.showWelcome.value)
        model.start()
        assertEquals(false, model.showWelcome.value)
        assertEquals(false, WelcomeViewModel(store).showWelcome.value)
    }

    @Test
    fun startStillOpensTheApp_whenItCannotBeRemembered() {
        val model = WelcomeViewModel(FakeStore(seen = false, broken = true))
        model.start()
        assertEquals(false, model.showWelcome.value)
    }
}
