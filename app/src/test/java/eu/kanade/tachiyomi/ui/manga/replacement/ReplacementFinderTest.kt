package eu.kanade.tachiyomi.ui.manga.replacement

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ReplacementFinderTest {

    @Test
    fun `only the same title counts`() = runTest {
        val results = find(
            mapOf(
                "a" to listOf("Night Courier 2", "Night Courier"),
                "b" to listOf("Night Couriers"),
                "c" to listOf("NIGHT-COURIER (Official)"),
            ),
        )

        results.map { it.source to it.manga } shouldContainExactlyInAnyOrder
            listOf("a" to "Night Courier", "c" to "NIGHT-COURIER (Official)")
    }

    @Test
    fun `sources that fail, hang or have no chapters are skipped`() = runTest {
        val finder = ReplacementFinder<String, String>(
            titleOf = { it },
            search = { source, query ->
                when (source) {
                    "error" -> throw NoSuchMethodError()
                    "hangs" -> awaitCancellation()
                    else -> listOf(query)
                }
            },
            countChapters = { ReplacementFinder.Chapters(count = 0, latest = null) },
        )
        val results = mutableListOf<Replacement<String, String>?>()

        finder.find(listOf("Night Courier"), listOf("error", "hangs", "empty")) { results += it }

        results.size shouldBe 3
        results.filterNotNull().shouldBeEmpty()
    }

    @Test
    fun `sources that end too early come last`() {
        val sorted = listOf(replacement("old", 10.0), replacement("newest", 50.0), replacement("new", 40.0))
            .sortedForReader(lastRead = 30.0)

        sorted.map { it.source } shouldContainExactly listOf("newest", "new", "old")
        sorted.map { it.hasChapterAfter(30.0) } shouldContainExactly listOf(true, true, false)
    }

    private suspend fun find(titles: Map<String, List<String>>): List<Replacement<String, String>> {
        val finder = ReplacementFinder<String, String>(
            titleOf = { it },
            search = { source, _ -> titles.getValue(source) },
            countChapters = { ReplacementFinder.Chapters(count = 5, latest = 5.0) },
        )
        return buildList {
            finder.find(listOf("Night Courier"), titles.keys.toList()) { if (it != null) add(it) }
        }
    }

    private fun replacement(source: String, latest: Double) =
        Replacement(source, source, ReplacementFinder.Chapters(count = latest.toInt(), latest = latest))
}
