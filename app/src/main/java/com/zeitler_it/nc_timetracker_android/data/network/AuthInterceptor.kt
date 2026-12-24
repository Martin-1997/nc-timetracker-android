package com.zeitler_it.nc_timetracker_android.data.network

import com.zeitler_it.nc_timetracker_android.data.auth.CredentialStore
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import okhttp3.Credentials as OkHttpBasicCredentials

/**
 * Retrofit is built once with a placeholder base URL (the account's real
 * server isn't known until after Login Flow v2 completes, and can change if
 * the user signs out and into a different server). This interceptor
 * rewrites every outgoing request to the currently stored server and
 * attaches HTTP Basic Auth with the stored app password — confirmed
 * against a live Nextcloud instance to work without any CSRF token on
 * every AjaxController endpoint, including ones without @NoCSRFRequired
 * (see PLAN.md §2).
 *
 * For Files-app SSO sessions ([com.zeitler_it.nc_timetracker_android.data.auth.Credentials.isSso]),
 * the stored "app password" isn't a real server credential (see that
 * class's kdoc), so the rewritten request is handed to [SsoNetworkClient]
 * instead — it never reaches [Interceptor.Chain.proceed], since the actual
 * network call happens in the Nextcloud Files app's own process over AIDL.
 */
class AuthInterceptor
    @Inject
    constructor(
        private val credentialStore: CredentialStore,
        private val ssoNetworkClient: SsoNetworkClient,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            val credentials = credentialStore.load() ?: return chain.proceed(original)
            val serverUrl = credentials.serverUrl.toHttpUrlOrNull() ?: return chain.proceed(original)

            val rewrittenUrl =
                original.url
                    .newBuilder()
                    .scheme(serverUrl.scheme)
                    .host(serverUrl.host)
                    .port(serverUrl.port)
                    .build()

            if (credentials.isSso) {
                // No "OCS-APIRequest" header here — the SSO library adds it
                // itself and throws if it's already present.
                val rewritten = original.newBuilder().url(rewrittenUrl).build()
                return ssoNetworkClient.execute(rewritten)
            }

            val authenticated =
                original
                    .newBuilder()
                    .url(rewrittenUrl)
                    .header(
                        "Authorization",
                        OkHttpBasicCredentials.basic(credentials.username, credentials.appPassword),
                    ).header("OCS-APIRequest", "true")
                    .build()

            return chain.proceed(authenticated)
        }
    }
