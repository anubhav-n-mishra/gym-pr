package com.gympr.app.network

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object RetrofitClient {

    // 10.0.2.2 reaches your host machine's localhost from the emulator.
    // Point this at your deployed backend URL once it's hosted.
    const val BASE_URL = "http://10.225.146.213:4000/"

    // encodeDefaults = true: fields that equal their default (e.g. role = "MEMBER") are still sent.
    // Without it kotlinx.serialization leaves them out and the backend rejects the request.
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        // proof videos can be tens of MB over Wi-Fi
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    val api: ApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ApiService::class.java)
}
