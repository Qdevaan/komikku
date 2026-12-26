package eu.kanade.tachiyomi.ui.browse.feed

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.model.FeedSavedSearch

class NewFeedsTest {

    @Test
    fun `adds every chosen source once, in order`() {
        getNewFeeds(listOf(3, 1, 3, 2), emptyList()).map { it.source } shouldContainExactly listOf(3, 1, 2)
    }

    @Test
    fun `leaves out what is there already, but not if that's a saved search`() {
        val feeds = listOf(feed(source = 1), feed(source = 2, savedSearch = 5))

        getNewFeeds(listOf(1, 2, 3), feeds).map { it.source } shouldContainExactly listOf(2, 3)
    }

    @Test
    fun `stops when the feed is full`() {
        val feeds = (1L..MaxFeedItems - 2L).map { feed(source = it) }

        getNewFeeds(listOf(100, 101, 102), feeds).map { it.source } shouldContainExactly listOf(100, 101)
        getNewFeeds(listOf(103), feeds + feeds).shouldBeEmpty()
    }

    private fun feed(source: Long, savedSearch: Long? = null) =
        FeedSavedSearch(id = source, source = source, savedSearch = savedSearch, global = true, feedOrder = 0)
}
