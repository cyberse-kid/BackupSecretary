package com.clickwise.backupsecretary.network

import android.content.Context
import com.clickwise.backupsecretary.BuildConfig
import com.clickwise.backupsecretary.util.TokenManager
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.clickwise.backupsecretary.model.RefreshRequest
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private const val BASE_URL =
        "https://backup-secretary-api-hwcybuc8grhjcjar.chilecentral-01.azurewebsites.net/"

    private lateinit var appContext: Context

    // Llamar una vez desde Application.onCreate
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        // Solo cabeceras en debug (el body lleva contraseña y tokens); el header Authorization siempre oculto
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
        redactHeader("Authorization")
    }

    // Cliente sin Authenticator: lo usa la propia llamada de refresh (evita bucles)
    private val baseClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun buildApi(client: OkHttpClient) = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)

    private val refreshApi: ApiService by lazy { buildApi(baseClient) }

    /**
     * Ante un 401 renueva el access con el refresh guardado y reintenta UNA vez.
     * Si el refresh falla borra los tokens (la UI mandará al login).
     * Corre en un hilo de OkHttp, por eso runBlocking.
     */
    private val tokenAuthenticator = object : Authenticator {
        @Synchronized
        override fun authenticate(route: Route?, response: Response): Request? {
            val sent = response.request.header("Authorization") ?: return null // login/refresh/health
            if (response.priorResponse != null) return null // ya se reintentó

            return runBlocking {
                // Otra llamada ya pudo renovar mientras esperábamos el lock
                val current = TokenManager.getAccessToken(appContext)
                if (current != null && TokenManager.bearerToken(current) != sent) {
                    return@runBlocking response.request.newBuilder()
                        .header("Authorization", TokenManager.bearerToken(current)).build()
                }

                val refresh = TokenManager.getRefreshToken(appContext)
                val body = if (refresh == null) null else try {
                    refreshApi.refreshToken(RefreshRequest(refresh)).takeIf { it.isSuccessful }?.body()
                } catch (e: Exception) {
                    return@runBlocking null // error de red: no se borra la sesión
                }

                if (body == null) {
                    TokenManager.clearTokens(appContext)
                    null
                } else {
                    TokenManager.updateTokens(appContext, body.access, body.refresh)
                    response.request.newBuilder()
                        .header("Authorization", TokenManager.bearerToken(body.access)).build()
                }
            }
        }
    }

    val api: ApiService by lazy {
        buildApi(baseClient.newBuilder().authenticator(tokenAuthenticator).build())
    }
}
