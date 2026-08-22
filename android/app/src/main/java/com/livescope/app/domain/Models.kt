package com.livescope.app.domain

import java.time.Instant

data class Playback(
    val available: Boolean,
    val url: String? = null,
    val reason: String? = null
)

data class LiveStatus(
    val username: String,
    val displayName: String? = null,
    val profileImage: String? = null,
    val isLive: Boolean,
    val title: String? = null,
    val viewerCount: Long? = null,
    val category: String? = null,
    val startedAt: Instant? = null,
    val sourceUrl: String? = null,
    val lastCheckedAt: Instant,
    val playback: Playback,
    val source: String? = null,
    val sourceDisclosure: String? = null
)

enum class ConnectionState { IDLE, LOADING, SUCCESS, ERROR }

enum class ThemePreference { SYSTEM, DARK, LIGHT }

data class AppPreferences(
    val theme: ThemePreference = ThemePreference.DARK,
    val dataSaverEnabled: Boolean = false,
    val languageCode: String = "system",
    val dynamicColorEnabled: Boolean = false
)
