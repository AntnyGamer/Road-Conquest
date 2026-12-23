package com.roadconquest.app.map

import org.junit.Assert.*
import org.junit.Test

class LiveLocationTest {
    @Test fun cachedFixExpiresAtItsOriginalAgeAndCannotBeRefreshedByReadingIt() {
        val live = LiveLocation()
        assertTrue(live.update(40.0, -74.0, 90.0, 1_000L, 55_000L))
        assertEquals(6_000L, live.current(1_000L)!!.expiresAt)
        assertNotNull(live.current(5_999L))
        assertNull(live.current(6_000L))
        assertNull(live.current(10_000L))
    }

    @Test fun freshFixExtendsExpiryButInvalidOrStaleUpdatesDoNot() {
        val live = LiveLocation()
        assertTrue(live.update(40.0, -74.0, 0.0, 0L, 0L))
        assertFalse(live.update(Double.NaN, -74.0, 0.0, 10_000L, 0L))
        assertFalse(live.update(40.0, -74.0, 0.0, 10_000L, 60_000L))
        assertFalse(live.update(40.0, -74.0, 0.0, 10_000L, -1L))
        assertEquals(60_000L, live.current(10_000L)!!.expiresAt)
        assertTrue(live.update(40.001, -74.0, 0.0, 10_000L, 0L))
        assertNotNull(live.current(69_999L))
        assertNull(live.current(70_000L))
    }

    @Test fun disablingLocationImmediatelyRemovesTheFix() {
        val live = LiveLocation()
        live.update(40.0, -74.0, 0.0, 0L, 0L)
        live.clear()
        assertNull(live.current(1L))
    }

    @Test fun stationaryFreshFixesKeepTheCarAliveAndInvalidHeadingCannotHideIt() {
        val live = LiveLocation()
        for (time in 0L..180_000L step 5_000L) {
            assertTrue(live.update(40.0, -74.0, Double.NaN, time, 0L))
            assertNotNull(live.current(time + 4_999L))
            val fix = requireNotNull(live.current(time))
            assertEquals(0.0, fix.bearing, 0.0)
            assertEquals(40.0, fix.latitude, 0.0)
            assertEquals(-74.0, fix.longitude, 0.0)
        }
        live.update(40.0, -74.0, -90.0, 185_000L, 0L)
        assertEquals(270.0, live.current(185_000L)!!.bearing, 0.0)
    }

    @Test fun olderCachedFixCannotReplaceANewerLiveFix() {
        val live = LiveLocation()
        assertTrue(live.update(40.0, -74.0, 90.0, 100_000L, 0L))
        assertFalse(live.update(39.0, -75.0, 180.0, 101_000L, 50_000L))
        val current = requireNotNull(live.current(101_000L))
        assertEquals(40.0, current.latitude, 0.0)
        assertEquals(-74.0, current.longitude, 0.0)

        // Once the original fix has actually expired, a newer still-valid cached fix can replace it.
        assertTrue(live.update(39.0, -75.0, 180.0, 161_000L, 55_000L))
        assertEquals(39.0, requireNotNull(live.current(161_000L)).latitude, 0.0)
    }

    @Test fun invalidCoordinatesCannotReachTheMapOrCamera() {
        val live = LiveLocation()
        assertFalse(live.update(Double.NaN, -74.0, 0.0, 0L, 0L))
        assertFalse(live.update(40.0, Double.POSITIVE_INFINITY, 0.0, 0L, 0L))
        assertFalse(live.update(91.0, -74.0, 0.0, 0L, 0L))
        assertFalse(live.update(40.0, -181.0, 0.0, 0L, 0L))
        assertNull(live.current(0L))
    }

    @Test fun headingIsNormalizedWithoutChangingCoordinates() {
        val live = LiveLocation()
        assertTrue(live.update(40.0, -74.0, -10.0, 0L, 0L))
        val fix = requireNotNull(live.current(0L))
        assertEquals(350.0, fix.bearing, 0.0)
        assertEquals(-74.0, fix.longitude, 0.0)
        assertEquals(40.0, fix.latitude, 0.0)
    }
}
