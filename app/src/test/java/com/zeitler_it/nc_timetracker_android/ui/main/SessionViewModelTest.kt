@file:OptIn(ExperimentalCoroutinesApi::class)

package com.zeitler_it.nc_timetracker_android.ui.main

import com.zeitler_it.nc_timetracker_android.MainDispatcherRule
import com.zeitler_it.nc_timetracker_android.data.auth.AuthRepository
import com.zeitler_it.nc_timetracker_android.data.repository.UsersRepository
import com.zeitler_it.nc_timetracker_android.fakes.FakeCacheStore
import com.zeitler_it.nc_timetracker_android.fakes.FakeCredentialStore
import com.zeitler_it.nc_timetracker_android.fakes.FakeOcsApi
import com.zeitler_it.nc_timetracker_android.fakes.FakeSsoAccountManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SessionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val credentialStore = FakeCredentialStore()
    private val cacheStore = FakeCacheStore()
    private val ssoAccountManager = FakeSsoAccountManager()

    private fun viewModel(): SessionViewModel =
        SessionViewModel(
            AuthRepository(credentialStore, ssoAccountManager, cacheStore),
            UsersRepository(FakeOcsApi()),
        )

    @Test
    fun `signOut only calls onComplete after AuthRepository signOut finishes`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()
            var completed = false

            viewModel.signOut { completed = true }
            assertTrue(!completed)

            advanceUntilIdle()

            assertTrue(completed)
            assertTrue(cacheStore.cleared)
            assertTrue(ssoAccountManager.cleared)
        }

    @Test
    fun `signOut still calls onComplete if AuthRepository signOut throws`() =
        runTest(mainDispatcherRule.testDispatcher) {
            // cacheStore failures are swallowed inside AuthRepository itself
            // (best-effort); ssoManager.clearAccount() isn't, so it's the one
            // that actually reaches SessionViewModel's own catch block.
            ssoAccountManager.clearError = java.io.IOException("SSO library write failed")
            val viewModel = viewModel()
            advanceUntilIdle()
            var completed = false

            viewModel.signOut { completed = true }
            advanceUntilIdle()

            assertTrue(completed)
        }
}
