package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Language { ARABIC, ENGLISH }

/** Who holds the phone: someone who follows a plan, or a doctor who makes them. */
enum class Role { FOLLOWER, DOCTOR }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: Language = Language.ARABIC,
    val weighEvery: WeighEvery = WeighEvery.WEEK,
    val activity: Activity = Activity.SITTING,
    /** Null asks on the first opening, and the answer stays. Whoever used the app before there was a choice follows a plan. */
    val role: Role? = Role.FOLLOWER,
)
