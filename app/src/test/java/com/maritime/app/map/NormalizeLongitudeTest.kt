package com.maritime.app.map

import org.junit.Assert.assertEquals
import org.junit.Test

class NormalizeLongitudeTest {
    @Test
    fun insideTheRange_isUnchanged() = assertEquals(123.5, normalizeLongitude(123.5), 0.0)

    @Test
    fun pastTheAntimeridianEast_wrapsToTheWesternHemisphere() = assertEquals(-170.0, normalizeLongitude(190.0), 1e-9)

    @Test
    fun pastTheAntimeridianWest_wrapsToTheEasternHemisphere() = assertEquals(170.0, normalizeLongitude(-190.0), 1e-9)

    @Test
    fun exactly180_becomesMinus180() = assertEquals(-180.0, normalizeLongitude(180.0), 0.0)

    @Test
    fun minus540_becomesMinus180() = assertEquals(-180.0, normalizeLongitude(-540.0), 0.0)

    @Test
    fun plus540_becomesMinus180() = assertEquals(-180.0, normalizeLongitude(540.0), 0.0)

    @Test
    fun zero_staysZero() = assertEquals(0.0, normalizeLongitude(0.0), 0.0)
}
