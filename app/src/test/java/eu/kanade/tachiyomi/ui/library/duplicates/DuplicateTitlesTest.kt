package eu.kanade.tachiyomi.ui.library.duplicates

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

class DuplicateTitlesTest {

    @Test
    fun `Small differences don't matter`() {
        listOf("Solo Leveling", "solo-leveling!", " Solo  Leveling (Official)", "SOLO LEVELING [Manhwa]", "Sólo Léveling")
            .map(::normalizeTitle).distinct() shouldBe listOf("sololeveling")
        normalizeTitle("Tom & Jerry") shouldBe normalizeTitle("Tom and Jerry")
        normalizeTitle("Ａｌｉｃｅ") shouldBe normalizeTitle("Alice")
    }

    @Test
    fun `Other works of a series stay separate`() {
        normalizeTitle("Solo Leveling") shouldNotBe normalizeTitle("Solo Leveling (Side Story)")
        normalizeTitle("Mob Psycho 100") shouldNotBe normalizeTitle("Mob Psycho 100 II")
        normalizeTitle("Tower of God") shouldNotBe normalizeTitle("Tower of God 2")
    }

    @Test
    fun `Titles in other scripts are compared too`() {
        normalizeTitle("나 혼자만 레벨업") shouldBe normalizeTitle("나혼자만 레벨업")
        normalizeTitle("ガキ") shouldNotBe normalizeTitle("カキ")
        normalizeTitle("***") shouldNotBe normalizeTitle("!!!")
    }

    @Test
    fun `Only groups of two or more are found`() {
        listOf("B", "a", "b!", "C", "A", "B").findDuplicateTitles { it } shouldBe
            mapOf("a" to listOf("a", "A"), "b" to listOf("B", "b!", "B"))
    }
}
