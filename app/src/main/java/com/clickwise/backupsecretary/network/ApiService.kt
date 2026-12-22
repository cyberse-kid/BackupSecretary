package com.clickwise.backupsecretary.network

import com.clickwise.backupsecretary.model.*
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    @POST("api/auth/token/")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @POST("api/auth/token/refresh/")
    suspend fun refreshToken(
        @Body request: RefreshRequest
    ): Response<RefreshResponse>

    @POST("api/auth/register-device/")
    suspend fun registerDevice(
        @Header("Authorization") token: String,
        @Body request: DeviceTokenRequest
    ): Response<Unit>

    @POST("api/auth/change-password/")
    suspend fun changePassword(
        @Header("Authorization") token: String,
        @Body request: ChangePasswordRequest
    ): Response<DetailResponse>

    @GET("api/health/")
    suspend fun getHealth(): Response<Health>

    @GET("api/dashboard/")
    suspend fun getDashboard(
        @Header("Authorization") token: String,
        @Query("days") days: Int = 30
    ): Response<Dashboard>

    @GET("api/agent/activity/")
    suspend fun getAgentActivity(
        @Header("Authorization") token: String,
        @Query("days") days: Int,
        @Query("kind") kind: String
    ): Response<AgentActivity>

    @GET("api/appointments/")
    suspend fun getAppointments(
        @Header("Authorization") token: String,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<AppointmentListResponse>

    @POST("api/appointments/")
    suspend fun createAppointment(
        @Header("Authorization") token: String,
        @Body request: NewAppointment
    ): Response<Appointment>

    @PATCH("api/appointments/{id}/")
    suspend fun updateAppointment(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: AppointmentChange
    ): Response<Appointment>

    @GET("api/appointments/settings/")
    suspend fun getAgendaSettings(
        @Header("Authorization") token: String
    ): Response<AgendaSettings>

    @PUT("api/appointments/settings/")
    suspend fun saveAgendaSettings(
        @Header("Authorization") token: String,
        @Body request: AgendaSettings
    ): Response<AgendaSettings>

    @GET("api/leads/")
    suspend fun getLeads(
        @Header("Authorization") token: String,
        @Query("page") page: Int = 1
    ): Response<LeadListResponse>

    @PUT("api/leads/{id}/status/")
    suspend fun updateLeadStatus(
        @Header("Authorization") token: String,
        @Path("id") interactionId: String,
        @Body request: LeadStatusRequest
    ): Response<LeadStatusResponse>

    @GET("api/contacts/")
    suspend fun getContacts(
        @Header("Authorization") token: String
    ): Response<ContactListResponse>

    @POST("api/contacts/pause/")
    suspend fun pauseContact(
        @Header("Authorization") token: String,
        @Body request: ContactControlRequest
    ): Response<ContactControlResponse>

    @POST("api/contacts/resume/")
    suspend fun resumeContact(
        @Header("Authorization") token: String,
        @Body request: ContactControlRequest
    ): Response<ContactControlResponse>
}
