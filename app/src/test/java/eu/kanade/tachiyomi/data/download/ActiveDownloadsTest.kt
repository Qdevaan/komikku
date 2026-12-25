package eu.kanade.tachiyomi.data.download

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ActiveDownloadsTest {

    private data class Item(val source: String, val folder: String, val id: Int = 0)

    private val queue = listOf(
        Item("A", "1"),
        Item("B", "1"),
        Item("A", "2"),
        Item("A", "3"),
        Item("C", "1"),
        Item("B", "2"),
    )

    private fun List<Item>.select(sources: Int, chapters: (String) -> Int) =
        selectActiveDownloads(sources, chapters, Item::source, Item::folder)

    @Test
    fun `One chapter per source keeps the old behavior`() {
        queue.select(5) { 1 } shouldBe listOf(Item("A", "1"), Item("B", "1"), Item("C", "1"))
        queue.select(2) { 1 } shouldBe listOf(Item("A", "1"), Item("B", "1"))
    }

    @Test
    fun `Several chapters of a source run together, in queue order`() {
        queue.select(1) { 2 } shouldBe listOf(Item("A", "1"), Item("A", "2"))
        queue.select(2) { 5 } shouldBe
            listOf(Item("A", "1"), Item("A", "2"), Item("A", "3"), Item("B", "1"), Item("B", "2"))
    }

    @Test
    fun `The limit can differ between sources`() {
        queue.select(5) { if (it == "A") 1 else 3 } shouldBe
            listOf(Item("A", "1"), Item("B", "1"), Item("B", "2"), Item("C", "1"))
    }

    @Test
    fun `Chapters with the same folder wait for each other`() {
        val items = listOf(Item("A", "same", 1), Item("A", "same", 2), Item("A", "other", 3))
        items.select(1) { 3 } shouldBe listOf(Item("A", "same", 1), Item("A", "other", 3))
        items.drop(1).select(1) { 3 } shouldBe listOf(Item("A", "same", 2), Item("A", "other", 3))
    }

    @Test
    fun `A limit below one still downloads and an empty queue is fine`() {
        queue.select(1) { 0 } shouldBe listOf(Item("A", "1"))
        emptyList<Item>().select(5) { 3 } shouldBe emptyList()
    }
}
