package com.roadconquest.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RoadGroupingSharedReferenceTest {
    private fun road(reference: String) = RoadGrouping.Road(
        segmentId = reference,
        name = "Example Road",
        reference = reference,
        geometryJson = "[]",
        minLatitude = 0.0,
        maxLatitude = 0.0,
        minLongitude = 0.0,
        maxLongitude = 0.0
    )

    @Test fun sharedRoutesMatchAcrossMultiplexedReferences() {
        assertEquals(true, RoadGrouping.sharedReference(road("US-322;NJ-55"), road("NJ-55;US-322")))
        assertEquals(true, RoadGrouping.sharedReference(road("US-1;US-9"), road("US-9;I-295")))
        assertEquals(false, RoadGrouping.sharedReference(road("I-295"), road("I-95")))
        assertEquals(false, RoadGrouping.sharedReference(road(""), road("")))
    }
}
