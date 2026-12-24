package com.zeitler_it.nc_timetracker_android.di

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.zeitler_it.nc_timetracker_android.BuildConfig
import com.zeitler_it.nc_timetracker_android.data.api.OcsApi
import com.zeitler_it.nc_timetracker_android.data.api.TimeTrackerApi
import com.zeitler_it.nc_timetracker_android.data.network.AuthInterceptor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import javax.inject.Singleton

/**
 * The base URL is a placeholder: [AuthInterceptor] rewrites every request
 * to the account's real, dynamically-configured Nextcloud server. See its
 * kdoc for why.
 */
private const val PLACEHOLDER_BASE_URL = "https://dynamic.invalid/"

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideJson(): Json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
        }

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        val builder =
            OkHttpClient
                .Builder()
                .addInterceptor(authInterceptor)
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY },
            )
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit =
        Retrofit
            .Builder()
            .baseUrl(PLACEHOLDER_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideTimeTrackerApi(retrofit: Retrofit): TimeTrackerApi = retrofit.create(TimeTrackerApi::class.java)

    @Provides
    @Singleton
    fun provideOcsApi(retrofit: Retrofit): OcsApi = retrofit.create(OcsApi::class.java)
}
