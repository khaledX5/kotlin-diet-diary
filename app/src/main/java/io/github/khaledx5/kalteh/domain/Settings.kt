package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Language { ARABIC, ENGLISH }

@Serializable
data class Settings(val theme: ThemeMode = ThemeMode.SYSTEM, val language: Language = Language.ARABIC)
