package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import kotlinx.serialization.Serializable

private const val REMEMBERED_DAYS = 90L
private const val SHOWN_NOTES = 5

/** The user's own words about one part of a meal, such as which fruit it was. The part's name is copied in. */
@Serializable
data class SlotNote(val slotId: String, val slotName: String, val text: String)

/** Keeps the notes of the parts that [variant] has, without the empty ones. [typed] is by slot id. */
fun slotNotes(variant: Variant, typed: Map<String, String>): List<SlotNote> = variant.slots.mapNotNull { slot ->
    typed[slot.id]?.trim()?.takeIf { it.isNotEmpty() }?.let { SlotNote(slot.id, slot.name, it) }
}

/** What was written lately about this part, or one of the same name in another meal: the most used comes first. */
fun Diary.usualNotes(slot: Slot, date: LocalDate): List<String> =
    (0L..REMEMBERED_DAYS).flatMap { day(date.minusDays(it)).meals.values }.flatMap { it.notes }
        .filter { it.slotId == slot.id || it.slotName == slot.name }
        .groupingBy { it.text }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

/** The ones among [usual] that go on from what is [typed], or all of them before anything is. */
fun matchingNotes(usual: List<String>, typed: String): List<String> {
    val start = typed.trim()
    return usual.filter { it.contains(start, ignoreCase = true) && !it.equals(start, ignoreCase = true) }
        .take(SHOWN_NOTES)
}
