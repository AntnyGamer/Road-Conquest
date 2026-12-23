package com.roadconquest.app.util

/** Wrap a longitude to [-180, 180), including values outside a single revolution. */
internal fun wrapLongitude(longitude: Double): Double =
    ((longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
