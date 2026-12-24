package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Language { ARABIC, ENGLISH }

enum class Tracking(val food: Boolean, val medicine: Boolean) {
    BOTH(true, true),
    FOOD(true, false),
    MEDICINE(false, true),
}

/** Who holds the phone: someone who follows a plan, or a doctor who makes them. */
enum class Role { FOLLOWER, DOCTOR }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: Language = Language.ARABIC,
    val tracking: Tracking = Tracking.BOTH,
    val medicineAlarms: Boolean = true,
    val weighEvery: WeighEvery = WeighEvery.WEEK,
    val activity: Activity = Activity.SITTING,
    /** Null asks on the first opening, and the answer stays. Whoever used the app before there was a choice follows a plan. */
    val role: Role? = Role.FOLLOWER,
)
