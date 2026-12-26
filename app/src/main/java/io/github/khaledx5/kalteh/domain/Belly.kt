package io.github.khaledx5.kalteh.domain

import java.time.LocalDate

val bellyRange = 40.0..250.0

/** Where the tape goes around the belly, from the top down. */
enum class BellyLine { ABOVE, NAVEL, BELOW }

/** The newest measure of each line before [date], which may come from different days. */
fun Diary.lastBelly(date: LocalDate): Map<BellyLine, Double> =
    days.filterKeys { LocalDate.parse(it) < date }.toSortedMap().values.fold(emptyMap()) { all, day -> all + day.belly }
