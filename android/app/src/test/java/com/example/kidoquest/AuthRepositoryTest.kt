package com.example.kidoquest

import android.content.SharedPreferences
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthPayload
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthResult
import com.example.kidoquest.auth.AuthSession
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.auth.AuthTransport
import com.example.kidoquest.auth.SocialProvider
import com.example.kidoquest.story.PlaybackProgressSnapshot
import com.example.kidoquest.story.PlaybackProgressWriter
import com.example.kidoquest.story.storyMediaId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AuthRepositoryTest {
    @Test
    fun socialSigninSendsProviderCredentialAndPersistsKidoQuestSession() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        val requests = mutableListOf<Pair<String, String?>>()
        val repo = AuthRepository(
            store,
            baseUrl = "http://127.0.0.1:3000",
            transport = object : AuthTransport {
                override suspend fun request(
                    url: String,
                    method: String,
                    bodyJson: String?,
                    headers: Map<String, String>,
                ): ApiResponse {
                    requests += url to bodyJson
                    return ApiResponse(
                        code = 201,
                        json = null,
                        authPayload = AuthPayload(
                            userId = "social-user",
                            email = "social@example.com",
                            accessToken = "social-access",
                            refreshToken = "social-refresh",
                            displayName = "Social Name",
                        ),
                    )
                }
            },
        )

        val result = repo.socialSignin(SocialProvider.GOOGLE, "provider-id-token")

        assertTrue(result is AuthResult.Success)
        assertEquals(
            "http://127.0.0.1:3000/api/v1/auth/social/google" to
                """{"credential":"provider-id-token"}""",
            requests.single(),
        )
        assertEquals("Social Name", store.read()?.displayName)
        assertEquals("social-access", store.read()?.accessToken)
    }

    @Test
    fun signupSigninAndLogoutManageSessionState() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        val loggedOut = mutableListOf<String>()
        val transport = object : AuthTransport {
            override suspend fun request(
                url: String,
                method: String,
                bodyJson: String?,
                headers: Map<String, String>,
            ): ApiResponse {
                return when {
                    url.endsWith("/signup") -> ApiResponse(
                        code = 201,
                        json = null,
                        authPayload = AuthPayload(
                            userId = "u1",
                            email = "be@example.com",
                            accessToken = "acc-1",
                            refreshToken = "ref-1",
                        ),
                    )
                    url.endsWith("/logout") -> {
                        loggedOut += headers["Authorization"].orEmpty()
                        ApiResponse(code = 204, json = null)
                    }
                    else -> ApiResponse(code = 404, json = null, errorCode = "NOT_FOUND", errorMessage = "Not found")
                }
            }
        }

        val repo = AuthRepository(store, baseUrl = "http://127.0.0.1:3000", transport = transport)
        val result = repo.signup("Bé Na", "Be@Example.com", "matkhau123")
        assertTrue(result is AuthResult.Success)
        val saved = store.read()!!
        assertEquals("u1", saved.userId)
        assertEquals("be@example.com", saved.email)
        assertEquals("Bé Na", saved.displayName)

        repo.logout()
        assertEquals(listOf("Bearer acc-1"), loggedOut)
        assertNull(store.read())
    }

    @Test
    fun concurrent401CoalescesSingleRefreshAndRetriesAuthorizedRequest() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("u1", "be@example.com", "Bé Na", "old-acc", "old-ref"))
        val refreshCalls = AtomicInteger(0)
        val transport = object : AuthTransport {
            override suspend fun request(
                url: String,
                method: String,
                bodyJson: String?,
                headers: Map<String, String>,
            ): ApiResponse {
                if (url.endsWith("/refresh")) {
                    refreshCalls.incrementAndGet()
                    delay(20)
                    return ApiResponse(
                        code = 200,
                        json = null,
                        authPayload = AuthPayload(
                            accessToken = "new-acc",
                            refreshToken = "new-ref",
                        ),
                    )
                }
                val token = headers["Authorization"]
                return if (token == "Bearer old-acc") {
                    ApiResponse(code = 401, json = null, errorCode = "UNAUTHORIZED", errorMessage = "Expired")
                } else {
                    ApiResponse(code = 200, json = null)
                }
            }
        }

        val repo = AuthRepository(store, baseUrl = "http://127.0.0.1:3000", transport = transport)
        val otherRepo = AuthRepository(store, baseUrl = "http://127.0.0.1:3000", transport = transport)
        val responses = listOf(
            async { repo.authorizedRequest("/api/v1/sessions/s1") },
            async { otherRepo.authorizedRequest("/api/v1/sessions/s2") },
        ).awaitAll()

        assertTrue(responses.all { it.code == 200 })
        assertEquals(1, refreshCalls.get())
        assertEquals("new-acc", store.read()?.accessToken)
        assertEquals("new-ref", store.read()?.refreshToken)
    }

    @Test
    fun cancelledRefreshDoesNotClearStoredSession() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        val session = AuthSession("u1", "be@example.com", "Bé Na", "old-acc", "old-ref")
        store.save(session)
        val transport = object : AuthTransport {
            override suspend fun request(
                url: String,
                method: String,
                bodyJson: String?,
                headers: Map<String, String>,
            ): ApiResponse = throw CancellationException("Playback changed scenes")
        }
        val repo = AuthRepository(store, baseUrl = "http://127.0.0.1:3000", transport = transport)
        val error = runCatching { repo.refreshSession() }.exceptionOrNull()
        assertTrue(error is CancellationException)
        assertEquals(session, store.read())
    }

    @Test
    fun expiredRefreshClearsStoredSession() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("u1", "be@example.com", "Bé Na", "old-acc", "bad-ref"))
        val transport = object : AuthTransport {
            override suspend fun request(
                url: String,
                method: String,
                bodyJson: String?,
                headers: Map<String, String>,
            ): ApiResponse = ApiResponse(code = 401, json = null, errorCode = "UNAUTHORIZED", errorMessage = "Expired")
        }

        val repo = AuthRepository(store, baseUrl = "http://127.0.0.1:3000", transport = transport)
        val res = repo.refreshSession()
        assertTrue(res is AuthResult.Error && res.unauthorized)
        assertNull(store.read())
    }

    @Test
    fun logoutRefreshesExpiredAccessTokenBeforeRevokingSession() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("u1", "be@example.com", "Bé Na", "old-acc", "old-ref"))
        val logoutTokens = mutableListOf<String>()
        val transport = object : AuthTransport {
            override suspend fun request(
                url: String,
                method: String,
                bodyJson: String?,
                headers: Map<String, String>,
            ): ApiResponse = when {
                url.endsWith("/refresh") -> ApiResponse(
                    code = 200,
                    json = null,
                    authPayload = AuthPayload(
                        accessToken = "new-acc",
                        refreshToken = "new-ref",
                    ),
                )
                url.endsWith("/logout") -> {
                    val token = headers["Authorization"].orEmpty()
                    logoutTokens += token
                    if (token == "Bearer old-acc") {
                        ApiResponse(code = 401, json = null)
                    } else {
                        ApiResponse(code = 204, json = null)
                    }
                }
                else -> ApiResponse(code = 404, json = null)
            }
        }

        val repo = AuthRepository(store, baseUrl = "http://127.0.0.1:3000", transport = transport)
        val result = repo.logout()

        assertTrue(result.serverRevoked)
        assertEquals(listOf("Bearer old-acc", "Bearer new-acc"), logoutTokens)
        assertNull(store.read())
    }

    @Test
    fun logoutReportsServerFailureWhileClearingLocalCredentials() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("u1", "be@example.com", "Bé Na", "acc-1", "ref-1"))
        val repo = AuthRepository(
            store,
            baseUrl = "http://127.0.0.1:3000",
            transport = object : AuthTransport {
                override suspend fun request(
                    url: String,
                    method: String,
                    bodyJson: String?,
                    headers: Map<String, String>,
                ) = ApiResponse(code = 503, json = null, errorMessage = "Server unavailable")
            },
        )

        val result = repo.logout()

        assertEquals(false, result.serverRevoked)
        assertEquals("Server unavailable", result.message)
        assertNull(store.read())
    }

    @Test
    fun authorizedRequestNeverRetriesUsingAnotherAccountsToken() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("user-a", "a@example.com", "A", "token-a", "refresh-a"))
        var protectedRequestCount = 0
        val repo = AuthRepository(
            store,
            baseUrl = "http://127.0.0.1:3000",
            transport = object : AuthTransport {
                override suspend fun request(
                    url: String,
                    method: String,
                    bodyJson: String?,
                    headers: Map<String, String>,
                ): ApiResponse {
                    protectedRequestCount++
                    store.save(AuthSession("user-b", "b@example.com", "B", "token-b", "refresh-b"))
                    return ApiResponse(code = 401, json = null, errorMessage = "Expired")
                }
            },
        )

        val response = repo.authorizedRequest("/api/v1/sessions/private")

        assertEquals(401, response.code)
        assertEquals("ACCOUNT_CHANGED", response.errorCode)
        assertEquals(1, protectedRequestCount)
        assertEquals("user-b", store.read()?.userId)
    }

    @Test
    fun successfulResponseFromPreviousAccountIsDiscarded() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("user-a", "a@example.com", "A", "token-a", "refresh-a"))
        val repo = AuthRepository(
            store,
            baseUrl = "http://127.0.0.1:3000",
            transport = object : AuthTransport {
                override suspend fun request(
                    url: String,
                    method: String,
                    bodyJson: String?,
                    headers: Map<String, String>,
                ): ApiResponse {
                    store.save(AuthSession("user-b", "b@example.com", "B", "token-b", "refresh-b"))
                    return ApiResponse(code = 200, json = null)
                }
            },
        )

        val response = repo.authorizedRequest("/api/v1/sessions/private")

        assertEquals(401, response.code)
        assertEquals("ACCOUNT_CHANGED", response.errorCode)
    }

    @Test
    fun playbackMediaIdentityIsScopedToTheAccount() {
        val firstAccount = storyMediaId("user-a", "session-1", "scene-1", 1, usesAccount = true)
        val secondAccount = storyMediaId("user-b", "session-1", "scene-1", 1, usesAccount = true)

        assertTrue(firstAccount != secondAccount)
    }

    @Test
    fun progressSnapshotForPreviousAccountIsNotSent() = runBlocking {
        val store = AuthSessionStore(InMemorySharedPreferences())
        store.save(AuthSession("user-b", "b@example.com", "B", "token-b", "refresh-b"))
        var requestCount = 0
        val repo = AuthRepository(
            store,
            baseUrl = "http://127.0.0.1:3000",
            transport = object : AuthTransport {
                override suspend fun request(
                    url: String,
                    method: String,
                    bodyJson: String?,
                    headers: Map<String, String>,
                ): ApiResponse {
                    requestCount++
                    return ApiResponse(code = 204, json = null)
                }
            },
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            PlaybackProgressWriter(repo, scope).writeSnapshot(
                PlaybackProgressSnapshot(
                    accountId = "user-a",
                    sessionId = "session-1",
                    sceneId = "scene-1",
                    positionMs = 1000L,
                    revision = 1,
                ),
            )
        } finally {
            scope.cancel()
        }

        assertEquals(0, requestCount)
    }

}

private class InMemorySharedPreferences : SharedPreferences {
    private val data = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = data.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
    override fun contains(key: String?): Boolean = data.containsKey(key)
    override fun edit(): SharedPreferences.Editor = Editor(data)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    private class Editor(private val target: MutableMap<String, Any?>) : SharedPreferences.Editor {
        private val pending = linkedMapOf<String, Any?>()
        private var clearFirst = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
        override fun clear() = apply { clearFirst = true }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            if (clearFirst) target.clear()
            pending.forEach { (k, v) -> if (v == null) target.remove(k) else target[k] = v }
        }
    }
}
