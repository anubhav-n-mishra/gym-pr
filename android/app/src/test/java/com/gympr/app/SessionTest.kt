package com.gympr.app

import com.gympr.app.data.TokenStore
import com.gympr.app.network.ApiService
import com.gympr.app.network.AuthResponse
import com.gympr.app.network.UserDto
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    @Test
    fun expiredSessionRotatesOnceAndLogoutInvalidatesTheHandle() = runBlocking {
        val user = UserDto("id", "Test", "user@example.test", "MEMBER")
        val expired = AuthResponse("expired", user, "refresh", "2000-01-01T00:00:00Z")
        var rotations = 0
        var loggedOut = false
        val api = Proxy.newProxyInstance(
            ApiService::class.java.classLoader, arrayOf(ApiService::class.java)
        ) { _, method, args ->
            when (method.name) {
                "refresh" -> {
                    rotations++
                    expired.copy(token = "new", refreshToken = "next", expiresAt = "2100-01-01T00:00:00Z")
                }
                "logout" -> {
                    loggedOut = args[0] == "Bearer new"
                    Unit
                }
                else -> error("Unexpected network call")
            }
        } as ApiService
        val handle = TokenStore.start(expired).token
        assertNotEquals(expired.token, handle)
        repeat(2) { assertEquals("Bearer new", TokenStore.bearer(handle, api)) }
        assertEquals(1, rotations)
        TokenStore.logout(handle, api)
        assertTrue(loggedOut)
        assertTrue(runCatching { TokenStore.bearer(handle, api) }.isFailure)
    }
}
