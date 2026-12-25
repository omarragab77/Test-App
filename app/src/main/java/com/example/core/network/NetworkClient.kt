// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
package com.example.core.network

import com.example.BuildConfig
import com.example.core.security.DeviceSecurityManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class ServerPingResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val message: String,
    val forceUpdateRequired: Boolean = false,
)

object NetworkClient {
    const val DEFAULT_PLACEHOLDER_URL = "https://api.sanad-edu.example/v1/"

    @Volatile
    private var accessTokenProvider: () -> String? = { null }

    @Volatile
    private var deviceIdHashProvider: () -> String = { "unknown" }

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedService: PlatformApiService? = null

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    // Shared singleton OkHttpClient to reuse TCP/TLS connections and avoid thread pool leaks
    private val sharedHttpClient: OkHttpClient by lazy {
        val securityHeaderInterceptor = Interceptor { chain ->
            val original = chain.request()
            val reqBuilder = original.newBuilder()
                .header("Accept", "application/json")
                .header("X-Client-Platform", "android")
                .header("X-App-Version", BuildConfig.VERSION_NAME)
                .header("X-Device-Id-Hash", deviceIdHashProvider())
            accessTokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
                reqBuilder.header("Authorization", "Bearer $token")
            }
            if (original.url.encodedPath.contains("playback-token") ||
                original.url.encodedPath.contains("refresh")
            ) {
                val fullSig = DeviceSecurityManager.signChallengeBase64(
                    "${original.method}:${original.url.encodedPath}"
                )
                if (fullSig.isNotEmpty()) {
                    reqBuilder.header("X-Device-Signature", fullSig)
                }
            }
            chain.proceed(reqBuilder.build())
        }

        val builder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(securityHeaderInterceptor)

        if (BuildConfig.DEBUG) {
            // BASIC logs method/URL/status without exposing Authorization headers or request bodies
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("X-Device-Signature")
            }
            builder.addInterceptor(logging)
        }
        builder.build()
    }

    fun configureSessionProviders(
        tokenProvider: () -> String?,
        androidIdHashProvider: () -> String,
    ) {
        accessTokenProvider = tokenProvider
        deviceIdHashProvider = androidIdHashProvider
    }

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    fun isAllowedServerUrl(normalizedUrl: String, isDebugBuild: Boolean = BuildConfig.DEBUG): Boolean {
        if (normalizedUrl.startsWith("https://")) return true
        return isDebugBuild && normalizedUrl.startsWith("http://")
    }

    fun createService(baseUrl: String): PlatformApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        require(isAllowedServerUrl(normalized)) {
            "Insecure HTTP URLs are blocked in release builds; use https://"
        }
        val existing = cachedService
        if (existing != null && cachedBaseUrl == normalized) {
            return existing
        }
        return synchronized(this) {
            val doubleChecked = cachedService
            if (doubleChecked != null && cachedBaseUrl == normalized) {
                doubleChecked
            } else {
                Retrofit.Builder()
                    .baseUrl(normalized)
                    .client(sharedHttpClient)
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build()
                    .create(PlatformApiService::class.java)
                    .also {
                        cachedBaseUrl = normalized
                        cachedService = it
                    }
            }
        }
    }

    suspend fun pingServer(rawBaseUrl: String): ServerPingResult = withContext(Dispatchers.IO) {
        val normalized = normalizeBaseUrl(rawBaseUrl)
        if (!isAllowedServerUrl(normalized)) {
            return@withContext ServerPingResult(
                reachable = false,
                latencyMs = 0,
                message = if (BuildConfig.DEBUG) {
                    "يجب أن يبدأ رابط الخادم بـ https:// (أو http:// للتجربة المحلية)."
                } else {
                    "يتطلب إصدار الإنتاج رابط HTTPS آمنًا يبدأ بـ https://."
                }
            )
        }
        val start = System.currentTimeMillis()
        try {
            val service = createService(normalized)
            val response = service.checkAppVersion()
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1)
            ServerPingResult(
                reachable = true,
                latencyMs = latency,
                message = "تم الاتصال بالخادم بنجاح (${latency}ms) · أحدث إصدار: ${response.latestVersionName}",
                forceUpdateRequired = response.forceUpdate,
            )
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            ServerPingResult(
                reachable = false,
                latencyMs = latency,
                message = "تعذّر الوصول للخادم (${e.javaClass.simpleName}). تأكد من تشغيل خدمة NestJS وصحة الرابط."
            )
        }
    }
}
