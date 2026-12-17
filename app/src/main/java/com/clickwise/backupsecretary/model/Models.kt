package com.clickwise.backupsecretary.model

data class LoginRequest(
    val username: String,
    val password: String
)

data class LoginResponse(
    val access: String,
    val refresh: String
)

data class RefreshRequest(
    val refresh: String
)

// SimpleJWT solo devuelve refresh si ROTATE_REFRESH_TOKENS está activo
data class RefreshResponse(
    val access: String,
    val refresh: String? = null
)

// GET api/health/ (público; 503 con status "error" si falla una base)
data class Health(
    val status: String,
    val postgres: String,
    val mongo: String
)

// bot_response no viene en la lista (el backend lo excluye); el resto son campos de Mongo
data class Lead(
    val _id: String,
    val tenant_id: String,
    val sender_name: String,
    val sender_phone: String,
    val text_content: String,
    val bot_response: String? = null,
    val status: String,
    val is_lead: Boolean,
    val wants_call: Boolean = false,
    val interview_complete: Boolean = false,
    val platform: String,
    val created_at: String,
    val updated_at: String
)

data class LeadListResponse(
    val results: List<Lead>,
    val page: Int
)

data class Contact(
    val session_id: String,
    val sender_phone: String?,
    val sender_name: String?,
    val last_message: String?,
    val is_lead: Boolean,
    val message_count: Int,
    val last_activity: String?,
    val paused: Boolean
)

data class ContactListResponse(
    val results: List<Contact>
)

// Body de contacts/pause y contacts/resume: basta uno de los dos campos
data class ContactControlRequest(
    val contact_phone: String = "",
    val contact_name: String = ""
)

data class ContactControlResponse(
    val paused: Boolean,
    val contact_phone: String,
    val contact_name: String
)

data class DeviceTokenRequest(
    val fcm_token: String
)

data class LeadStatusRequest(
    val status: String
)

data class LeadStatusResponse(
    val status: String,
    val interaction_id: String
)

// GET api/dashboard/?days=N
data class Dashboard(
    val days: Int,
    val plan: String,
    val totals: DashboardTotals,
    val leads_by_status: Map<String, Int>,
    val daily: List<DailyPoint>
)

data class DashboardTotals(
    val messages: Int,
    val conversations: Int,
    val leads: Int,
    val calls_requested: Int,
    val handoffs: Int,
    val paused_now: Int,
    val conversion_rate: Double // 0..1
)

data class DailyPoint(
    val date: String, // YYYY-MM-DD
    val messages: Int,
    val leads: Int
)

data class ChangePasswordRequest(
    val current_password: String,
    val new_password: String
)

data class DetailResponse(val detail: String?)
