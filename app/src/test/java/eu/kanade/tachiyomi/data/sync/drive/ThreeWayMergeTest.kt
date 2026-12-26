package eu.kanade.tachiyomi.data.sync.drive

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ThreeWayMergeTest {

    private fun merge(base: String, local: String, remote: String): Map<Char, Char> {
        return ThreeWayMerge.merge(base.toValues(), local.toValues(), remote.toValues())
    }

    /** "a1 b2" is a map with the keys a and b. */
    private fun String.toValues() = split(" ").filter { it.isNotEmpty() }.associate { it[0] to it[1] }

    @Test
    fun `takes over what only one side changed`() {
        merge(base = "a1 b1 c1", local = "a2 b1 c1", remote = "a1 b1 c3") shouldBe "a2 b1 c3".toValues()
        merge(base = "a1", local = "a1 b1", remote = "a1 c1") shouldBe "a1 b1 c1".toValues()
    }

    @Test
    fun `removes what one side removed`() {
        merge(base = "a1 b1 c1", local = "a1 c1", remote = "a1 b1") shouldBe "a1".toValues()
        merge(base = "a1", local = "", remote = "a1") shouldBe emptyMap()
    }

    @Test
    fun `keeps the local change if both changed the same`() {
        merge(base = "a1", local = "a2", remote = "a3") shouldBe "a2".toValues()
        merge(base = "a1", local = "a2", remote = "") shouldBe "a2".toValues()
    }

    @Test
    fun `keeps everything the first time`() {
        merge(base = "", local = "a1 b1", remote = "b2 c2") shouldBe "a1 b1 c2".toValues()
    }

    @Test
    fun `takes over a new order`() {
        merge(base = "a1 b1 c1", local = "a1 b1 c1", remote = "c1 a1 b1").keys.toList() shouldContainExactly
            listOf('c', 'a', 'b')
        merge(base = "a1 b1 c1", local = "b1 a1 c1", remote = "a1 b1 c1").keys.toList() shouldContainExactly
            listOf('b', 'a', 'c')
    }
}
