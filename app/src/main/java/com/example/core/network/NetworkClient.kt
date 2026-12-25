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

    private var accessTokenProvider: () -> String? = { null }
    private var deviceIdHashProvider: () -> String = { "unknown" }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    fun configureSessionProviders(
        tokenProvider: () -> String?,
        androidIdHashProvider: () -> String,
    ) {
        accessTokenProvider = tokenProvider
        deviceIdHashProvider = androidIdHashProvider
    }

    private fun buildOkHttpClient(): OkHttpClient {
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
            // Attach hardware signature nonce for sensitive endpoints
            if (original.url.encodedPath.contains("playback-token") ||
                original.url.encodedPath.contains("refresh")
            ) {
                val sig = DeviceSecurityManager.signSessionChallenge(
                    "${original.method}:${original.url.encodedPath}"
                )
                reqBuilder.header("X-Device-Signature", sig)
            }
            chain.proceed(reqBuilder.build())
        }

        val builder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(securityHeaderInterceptor)

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    fun createService(baseUrl: String): PlatformApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(buildOkHttpClient())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PlatformApiService::class.java)
    }

    suspend fun pingServer(rawBaseUrl: String): ServerPingResult = withContext(Dispatchers.IO) {
        val normalized = normalizeBaseUrl(rawBaseUrl)
        if (!normalized.startsWith("https://") && !normalized.startsWith("http://")) {
            return@withContext ServerPingResult(
                reachable = false,
                latencyMs = 0,
                message = "يجب أن يبدأ رابط الخادم بـ https:// (أو http:// للتجربة المحلية)."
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
