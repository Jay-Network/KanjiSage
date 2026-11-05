package com.jworks.kanjisage.data.auth

import android.content.Intent
import android.os.Parcelable
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.Status
import io.github.jan.supabase.createSupabaseClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AuthRepositorySignInTest {
    @Test
    fun cancelledSignInLeavesTheCurrentStateUnchanged() = runTest {
        withRepository { repository ->
            val initialState = repository.authState.value
            repository.handleSignInResult(SignInResultIntent(GoogleSignInStatusCodes.SIGN_IN_CANCELLED))
            assertSame(initialState, repository.authState.value)

            repository.createAnonymousSession()
            val anonymousState = repository.authState.value
            repository.handleSignInResult(SignInResultIntent(GoogleSignInStatusCodes.SIGN_IN_CANCELLED))
            assertSame(anonymousState, repository.authState.value)
        }
    }

    @Test
    fun otherGoogleFailuresExposeTheirStatusCode() = runTest {
        withRepository { repository ->
            for (statusCode in listOf(10, 12500)) {
                repository.handleSignInResult(SignInResultIntent(statusCode))
                assertEquals(
                    AuthState.Error("Google sign-in failed: $statusCode"),
                    repository.authState.value
                )
            }
        }
    }

    private suspend fun withRepository(check: suspend (AuthRepository) -> Unit) {
        val supabase = createSupabaseClient("https://example.test", "test-anon-key") {
            httpEngine = MockEngine { error("A failed Google result must not make a network request") }
        }
        try {
            check(AuthRepository(supabase))
        } finally {
            supabase.close()
        }
    }

    // Supply result extras without an Android runtime or an additional mocking dependency.
    private class SignInResultIntent(statusCode: Int) : Intent() {
        private val status = Status(statusCode)

        override fun hasExtra(name: String?): Boolean = name == "googleSignInStatus"

        @Suppress("DEPRECATION", "UNCHECKED_CAST")
        override fun <T : Parcelable?> getParcelableExtra(name: String?): T? =
            if (name == "googleSignInStatus") status as T else null
    }
}
