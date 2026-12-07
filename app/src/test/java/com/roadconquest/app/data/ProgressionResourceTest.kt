package com.roadconquest.app.data

import android.location.Location
import java.util.Locale
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 37], manifest = Config.NONE)
class ProgressionResourceTest {
    private val context: android.content.Context get() = RuntimeEnvironment.getApplication()
    private lateinit var repository: ProgressionRepository

    @Before fun reset() {
        AppDatabase::class.java.getDeclaredField("instance").apply {
            isAccessible = true
            set(null, null)
        }
        repository = ProgressionRepository(context)
        repository.clearProgression()
    }

    private fun candidate(): PendingPlaceCandidate {
        assertTrue(repository.recordBaselineCandidate(Location("gps").apply {
            latitude = 43.65; longitude = -79.38; accuracy = 3f; time = 1_000L
        }))
        return repository.pendingPlaceCandidates(nowMillis = Long.MAX_VALUE).single()
    }

    private fun discoveries() = listOf(
        PlaceDiscovery(PlaceKind.COUNTRY, "ca", "Canada", visitedAt = 1_000L, latitude = 43.65, longitude = -79.38),
        PlaceDiscovery(PlaceKind.STATE, "ca|ontario", "Ontario", "Canada", "Canada", 1_000L, 43.65, -79.38),
        PlaceDiscovery(PlaceKind.TOWN, "ca|ontario|toronto", "Toronto", "Ontario", "Canada", 1_000L, 43.65, -79.38)
    )

    @Test fun completeBaselineKeepsZeroPointStart() {
        val candidate = candidate()
        assertEquals(0, repository.resolveCandidate(candidate, discoveries()))
        assertTrue(repository.pendingPlaceCandidates(nowMillis = Long.MAX_VALUE).isEmpty())
        assertEquals(0L, repository.snapshot().balance)
        assertEquals(StartingLocation(43.65, -79.38, 1_000L), repository.startingLocation())
        for (kind in PlaceKind.entries) assertEquals(1, repository.visitedPlaces(kind).size)
        assertFalse(repository.hasMissingStartingTown())
    }

    @Test fun incompleteRetryAndPartialReleasePreserveBaselineState() {
        val candidate = candidate()
        repository.resolveCandidate(candidate, discoveries().take(1))
        assertEquals(1, repository.pendingPlaceCandidates(nowMillis = Long.MAX_VALUE).single().attempts)
        repository.resolveCandidate(candidate.copy(attempts = 2), emptyList())
        assertTrue(repository.pendingPlaceCandidates(nowMillis = Long.MAX_VALUE).isEmpty())
        assertTrue(repository.hasMissingStartingTown())
        assertEquals(0L, repository.snapshot().balance)
    }

    @Test fun ordinaryDiscoveryAwardsPoints() {
        val candidate = candidate()
        repository.resolveCandidate(candidate, discoveries())
        assertEquals(1, repository.resolveCandidate(candidate.copy(cellX = 123, cellY = 456),
            listOf(discoveries().last().copy(key = "ca|ontario|other", displayName = "Other", latitude = 44.0))))
        assertEquals(35L, repository.snapshot().balance)
    }

    @Test fun municipalNamesMatchOriginalIncludingOverlappingAndTruncatedKinds() {
        val method = ProgressionRepository::class.java.getDeclaredMethod("municipalityIdentity", String::class.java)
            .apply { isAccessible = true }
        val kinds = listOf("township", "borough", "municipality", "village", "town", "city")
        val whitespace = Regex("\\s+")
        fun original(value: String): Pair<String, String> {
            val text = value.trim().lowercase(Locale.ROOT).replace(whitespace, " ").removePrefix("the ")
            for (kind in kinds) {
                val prefix = "$kind of "
                if (text.startsWith(prefix)) return text.removePrefix(prefix) to kind
                val suffix = " $kind"
                if (text.endsWith(suffix)) return text.removeSuffix(suffix) to kind
            }
            return text to ""
        }
        val cores = listOf("", " ", "Pine Hill", "İstanbul", "Québec", "city of", "township", "the city", "a\u00a0b", "a\tb\nc")
        val starts = listOf("", "the ", " THE\t") + kinds.map { "$it of " } + kinds.map { "the $it of " }
        val ends = listOf("", " ", "\n") + kinds.map { " $it" } + kinds.map { " $it of" }
        for (start in starts) for (core in cores) for (end in ends) {
            val value = start + core + end
            assertEquals(value, original(value), method.invoke(repository, value))
        }
    }
}
