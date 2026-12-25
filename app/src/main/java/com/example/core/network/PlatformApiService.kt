package com.example.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * REST API v1 contract matching the NestJS Modular Monolith backend
 * specified in the platform architectural report.
 * Ready to point Retrofit at the production HTTPS endpoint once deployed.
 */
data class LoginRequest(
    val phone: String,
    val password: String,
    val devicePublicKey: String,
    val androidIdHash: String,
    val deviceModel: String,
    val widevineLevel: String,
)

data class PlaybackTokenRequest(
    val lessonId: String,
    val deviceSignature: String,
)

data class PlaybackTokenResponse(
    val token: String,
    val expiresInSeconds: Int,
    val manifestUrl: String,
    val watermarkText: String,
    val secondaryCode: String,
)

data class HeartbeatRequest(
    val lessonId: String,
    val positionSeconds: Int,
    val watchedSecondsDelta: Int,
    val sessionToken: String,
)

data class RedeemCodeRequest(val code: String)

data class AppVersionStatusResponse(
    val minSupportedVersionCode: Int,
    val latestVersionName: String,
    val forceUpdate: Boolean,
    val messageAr: String,
)

interface PlatformApiService {
    @POST("v1/auth/login")
    suspend fun login(@Body request: LoginRequest): Map<String, String>

    @POST("v1/lessons/{lessonId}/playback-token")
    suspend fun requestPlaybackToken(
        @Path("lessonId") lessonId: String,
        @Body request: PlaybackTokenRequest
    ): PlaybackTokenResponse

    @POST("v1/playback/heartbeat")
    suspend fun sendPlaybackHeartbeat(@Body request: HeartbeatRequest): Map<String, Any>

    @POST("v1/subscriptions/redeem-code")
    suspend fun redeemActivationCode(@Body request: RedeemCodeRequest): Map<String, Any>

    @GET("v1/app/version-check")
    suspend fun checkAppVersion(): AppVersionStatusResponse
}
