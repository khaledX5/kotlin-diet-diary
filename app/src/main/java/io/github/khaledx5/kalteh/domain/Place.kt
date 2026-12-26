package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/** Where the user was in the app, so that it opens there again. It stays on this phone. */
@Serializable
data class Place(
    val tab: Int = 0,
    /** The day that was open, and the one that was today at the time. */
    val date: String = "",
    val today: String = "",
    val mealId: String? = null,
    val planMealId: String? = null,
    val reminderId: String? = null,
    val bodyOpen: Boolean = false,
    // The coach's side
    val coachTab: Int = 0,
    val clientId: String? = null,
    val readyId: String? = null,
)

/** The same place, now. Whoever was on today finds the new today, and a page of another day is closed. */
fun Place.openedAt(now: LocalDateTime): Place {
    val newToday = diaryDate(now)
    if (today == newToday.toString()) return this
    val day = if (date == today || date.isEmpty()) newToday else minOf(LocalDate.parse(date), lastOpenDate(now))
    return copy(
        date = day.toString(),
        today = newToday.toString(),
        mealId = null,
        planMealId = null,
        reminderId = null,
        bodyOpen = false,
    )
}
