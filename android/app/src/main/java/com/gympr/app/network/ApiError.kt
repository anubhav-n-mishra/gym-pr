package com.gympr.app.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

@Serializable
private data class ErrorBody(val error: String? = null)

private val errorJson = Json { ignoreUnknownKeys = true }

/**
 * Turns any failure into a sentence a user can read.
 *
 * The backend answers problems with {"error": "..."} (e.g. "Join this gym
 * before checking in"), so for HTTP errors we show that text instead of a
 * generic "something went wrong". Network failures get their own message.
 */
fun Throwable.friendlyMessage(fallback: String): String {
    if (this is HttpException) {
        val raw = runCatching { response()?.errorBody()?.string() }.getOrNull()
        val serverMessage = raw?.let {
            runCatching { errorJson.decodeFromString(ErrorBody.serializer(), it).error }.getOrNull()
        }
        if (!serverMessage.isNullOrBlank()) return serverMessage
        if (code() == 401) return "Please log in again"
    }
    if (this is IOException) return "Can't reach the server — check your connection"
    return fallback
}
