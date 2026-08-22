package com.livescope.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path

interface LiveScopeApi {
    @GET("api/health")
    suspend fun health(): HealthDto

    @GET("api/account/{username}")
    suspend fun account(@Path("username") username: String): AccountDto

    @GET("api/live/{username}")
    suspend fun live(@Path("username") username: String): LiveStatusDto
}

@Serializable
data class HealthDto(
    val status: String,
    val version: String,
    val provider: String
)

@Serializable
data class AccountDto(
    val username: String,
    val displayName: String? = null,
    val profileImage: String? = null,
    val sourceUrl: String? = null,
    val lastCheckedAt: String
)

@Serializable
data class PlaybackDto(
    val available: Boolean,
    val url: String? = null,
    val reason: String? = null
)

@Serializable
data class LiveStatusDto(
    val username: String,
    val displayName: String? = null,
    val profileImage: String? = null,
    val isLive: Boolean,
    val title: String? = null,
    val viewerCount: Long? = null,
    val category: String? = null,
    val startedAt: String? = null,
    val sourceUrl: String? = null,
    val lastCheckedAt: String,
    val source: String? = null,
    val sourceDisclosure: String? = null,
    val playback: PlaybackDto
)
