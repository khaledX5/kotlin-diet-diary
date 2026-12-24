package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Language { ARABIC, ENGLISH }

enum class Tracking(val food: Boolean, val medicine: Boolean) {
    BOTH(true, true),
    FOOD(true, false),
    MEDICINE(false, true),
}

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: Language = Language.ARABIC,
    val tracking: Tracking = Tracking.BOTH,
    val medicineAlarms: Boolean = true,
    val weighEvery: WeighEvery = WeighEvery.WEEK,
    val activity: Activity = Activity.SITTING,
)
