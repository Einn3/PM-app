package com.example.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

object NodeWardenClientFactory {

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val apiCache = ConcurrentHashMap<String, NodeWardenApi>()

    private val resilienceInterceptor = Interceptor { chain ->
        val original = chain.request().newBuilder()
            .header("User-Agent", "NodeWarden-Android/1.0")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-store")
            .build()

        val isSafeToRetry = original.method.equals("GET", ignoreCase = true) ||
            original.method.equals("HEAD", ignoreCase = true) ||
            original.url.encodedPath.endsWith("/prelogin")

        if (!isSafeToRetry) {
            return@Interceptor chain.proceed(original)
        }

        val maxRetries = 2
        var attempt = 0
        var lastException: IOException? = null

        while (true) {
            if (chain.call().isCanceled()) {
                throw IOException("Solicitud cancelada")
            }
            try {
                val response = chain.proceed(original)
                val retryableCode = response.code == 429 ||
                    response.code == 502 ||
                    response.code == 503 ||
                    response.code == 504
                if (!retryableCode || attempt >= maxRetries) {
                    return@Interceptor response
                }
                val retryAfterSec = response.header("Retry-After")?.toLongOrNull()?.coerceIn(1L, 5L)
                response.close()
                val delayMs = retryAfterSec?.times(1000L)
                    ?: ((350L shl attempt) + Random.nextLong(60L, 220L))
                attempt++
                sleepQuietly(delayMs)
            } catch (io: IOException) {
                if (chain.call().isCanceled() || attempt >= maxRetries) {
                    throw io
                }
                lastException = io
                val delayMs = (350L shl attempt) + Random.nextLong(60L, 220L)
                attempt++
                sleepQuietly(delayMs)
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw (lastException ?: IOException("Error de red"))
    }

    private val redirectAuthGuardInterceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.isRedirect) {
            val location = response.header("Location")
            val targetUrl = location?.let { request.url.resolve(it) }
            if (targetUrl != null && !targetUrl.host.equals(request.url.host, ignoreCase = true)) {
                // Prevent Authorization header leakage if the server redirects to a different host
                response.close()
                val strippedReq = request.newBuilder()
                    .url(targetUrl)
                    .removeHeader("Authorization")
                    .build()
                return@Interceptor chain.proceed(strippedReq)
            }
        }
        response
    }

    private fun sleepQuietly(millis: Long) {
        try {
            Thread.sleep(millis)
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Operación interrumpida", ie)
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .cache(null)
            .addInterceptor(resilienceInterceptor)
            .addInterceptor(redirectAuthGuardInterceptor)
            .build()
    }

    fun normalizeAndValidateServerUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Introduce la URL de tu Worker de Cloudflare."))
        }
        val withScheme = if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val parsed = withScheme.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("La URL del Worker no es válida."))

        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Por seguridad, la URL no puede incluir credenciales incrustadas."))
        }

        if (parsed.host.startsWith("169.254.") || parsed.host.equals("metadata.google.internal", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Dirección de servidor no permitida."))
        }

        if (!parsed.isHttps && parsed.host != "localhost" && parsed.host != "127.0.0.1") {
            return Result.failure(IllegalArgumentException("Por seguridad, el Worker remoto debe usar HTTPS."))
        }

        val cleanBase = "${parsed.scheme}://${parsed.host}" +
            (if (parsed.port != 80 && parsed.port != 443) ":${parsed.port}" else "") +
            parsed.encodedPath.trimEnd('/')
        return Result.success(cleanBase)
    }

    fun sanitizeAttachmentFileName(raw: String?): String {
        val base = raw.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .replace("..", ".")
            .trim()
        return base.take(120).ifBlank { "archivo.bin" }
    }

    fun create(baseUrl: String): NodeWardenApi {
        val validUrl = normalizeAndValidateServerUrl(baseUrl).getOrThrow()
        return apiCache.getOrPut(validUrl) {
            val retrofitUrl = "$validUrl/"
            Retrofit.Builder()
                .baseUrl(retrofitUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(NodeWardenApi::class.java)
        }
    }
}
