package tachiyomi.domain.recap.model

import tachiyomi.domain.history.model.ReadChapter
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration

/**
 * What was read in a [period].
 *
 * @property titles The ones with the most chapters first.
 * @property parts Chapters in each part of the period.
 * @property bestStreak The most days in a row with something read.
 */
data class ReadingRecap(
    val period: RecapPeriod,
    val chapters: Int,
    val duration: Duration,
    val titles: List<Title>,
    val parts: List<Int>,
    val activeDays: Int,
    val bestStreak: Int,
) {
    data class Title(val mangaId: Long, val chapters: Int, val duration: Duration)

    companion object {
        fun of(period: RecapPeriod, chapters: List<ReadChapter>, zone: ZoneId): ReadingRecap {
            val dated = chapters.map { it.readAt.atZone(zone).toLocalDate() to it }
                .filter { (date, _) -> date >= period.start && date < period.end }
            val days = dated.mapTo(HashSet()) { (date, _) -> date }
            val parts = MutableList(period.partCount) { 0 }
            dated.forEach { (date, _) -> parts[period.partOf(date)]++ }
            return ReadingRecap(
                period = period,
                chapters = dated.size,
                duration = dated.map { (_, chapter) -> chapter.duration }.sum(),
                titles = dated.groupBy({ (_, chapter) -> chapter.mangaId }, { (_, chapter) -> chapter.duration })
                    .map { (mangaId, durations) -> Title(mangaId, durations.size, durations.sum()) }
                    .sortedWith(compareByDescending<Title> { it.chapters }.thenByDescending { it.duration }),
                parts = parts,
                activeDays = days.size,
                bestStreak = days.getBestStreak(),
            )
        }

        private fun Set<LocalDate>.getBestStreak(): Int {
            return filter { it.minusDays(1) !in this }
                .maxOfOrNull { start -> generateSequence(start) { it.plusDays(1) }.takeWhile { it in this }.count() }
                ?: 0
        }

        private fun List<Duration>.sum(): Duration = fold(Duration.ZERO, Duration::plus)
    }
}

/**
 * The genres that were read most, with the number of chapters. The same genre can be written in different ways.
 *
 * @param genres The genres of each title with how many of its chapters were read.
 */
fun findTopGenres(genres: List<Pair<List<String>, Int>>, count: Int): List<Pair<String, Int>> {
    return genres
        .flatMap { (names, chapters) ->
            names.map(String::trim).filter(String::isNotEmpty).distinctBy(String::lowercase).map { it to chapters }
        }
        .groupBy { (name, _) -> name.lowercase() }
        .map { (_, sameGenre) -> sameGenre.first().first to sameGenre.sumOf { (_, chapters) -> chapters } }
        .sortedByDescending { (_, chapters) -> chapters }
        .take(count)
}
