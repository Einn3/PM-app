package com.example.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NodeWardenClientFactory {

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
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

        if (!parsed.isHttps && parsed.host != "localhost" && parsed.host != "127.0.0.1") {
            return Result.failure(IllegalArgumentException("Por seguridad, el Worker remoto debe usar HTTPS."))
        }

        val cleanBase = "${parsed.scheme}://${parsed.host}" +
            (if (parsed.port != 80 && parsed.port != 443) ":${parsed.port}" else "") +
            parsed.encodedPath.trimEnd('/')
        return Result.success(cleanBase)
    }

    fun create(baseUrl: String): NodeWardenApi {
        val validUrl = normalizeAndValidateServerUrl(baseUrl).getOrThrow()
        val retrofitUrl = "$validUrl/"
        return Retrofit.Builder()
            .baseUrl(retrofitUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NodeWardenApi::class.java)
    }
}
