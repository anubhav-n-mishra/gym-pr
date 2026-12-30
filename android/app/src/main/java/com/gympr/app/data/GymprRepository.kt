package com.gympr.app.data

import com.gympr.app.network.ApiService
import com.gympr.app.network.AttendanceDto
import com.gympr.app.network.AuthResponse
import com.gympr.app.network.CheckInRequest
import com.gympr.app.network.CreateJoinRequest
import com.gympr.app.network.CreatePlanRequest
import com.gympr.app.network.CreatePrRequest
import com.gympr.app.network.ExerciseDto
import com.gympr.app.network.GymDto
import com.gympr.app.network.InitiatePaymentRequest
import com.gympr.app.network.JoinRequestDto
import com.gympr.app.network.LeaderboardEntryDto
import com.gympr.app.network.LoginRequest
import com.gympr.app.network.MemberRowDto
import com.gympr.app.network.MembershipDto
import com.gympr.app.network.PaymentDto
import com.gympr.app.network.PlanDto
import com.gympr.app.network.PrRecordDto
import com.gympr.app.network.ProgressDto
import com.gympr.app.network.RegisterRequest
import com.gympr.app.network.UserDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

/**
 * Single point of contact between ViewModels and the network layer.
 *
 * ViewModels never talk to Retrofit directly — they only know this class's
 * method signatures, and every call returns a Result instead of throwing.
 * That keeps ViewModels testable: hand them a repository built on a fake
 * ApiService and no real network is involved.
 *
 * Every authenticated call resolves the screen session handle
 * here, so no screen or ViewModel has to remember that detail.
 */
class GymprRepository(private val api: ApiService) {

    private suspend fun bearer(token: String) = TokenStore.bearer(token, api)

    suspend fun logout(handle: String) = TokenStore.logout(handle, api)

    // ---- Auth ----
    suspend fun login(email: String, password: String): Result<AuthResponse> = runCatching {
        TokenStore.start(api.login(LoginRequest(email, password)))
    }

    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String = "MEMBER",
        gymName: String? = null,
        gymAddress: String? = null
    ): Result<AuthResponse> = runCatching {
        TokenStore.start(api.register(RegisterRequest(name, email, password, role, gymName, gymAddress)))
    }

    suspend fun getMe(token: String): Result<UserDto> = runCatching { api.me(bearer(token)) }

    // ---- Exercises & PRs ----
    suspend fun getExercises(): Result<List<ExerciseDto>> = runCatching { api.getExercises() }

    suspend fun getLeaderboard(
        token: String,
        exerciseId: String,
        gymId: String? = null
    ): Result<List<LeaderboardEntryDto>> = runCatching {
        api.getLeaderboard(authHeader = bearer(token), exerciseId = exerciseId, gymId = gymId)
    }

    suspend fun createPrRecord(
        token: String,
        exerciseId: String,
        gymId: String?,
        value: Double,
        videoUrl: String
    ): Result<PrRecordDto> = runCatching {
        api.createPrRecord(bearer(token), CreatePrRequest(exerciseId, gymId, value, videoUrl))
    }

    /** Uploads a recorded proof video and returns its path on the backend (e.g. "/uploads/x.mp4"). */
    suspend fun uploadPrVideo(token: String, file: File): Result<String> = runCatching {
        val body = file.asRequestBody("video/mp4".toMediaType())
        val part = MultipartBody.Part.createFormData("video", file.name, body)
        api.uploadPrVideo(bearer(token), part).url
    }

    suspend fun getPrHistory(token: String, memberId: String): Result<List<PrRecordDto>> = runCatching {
        api.getPrHistory(bearer(token), memberId)
    }

    // ---- Progress ----
    suspend fun getProgress(token: String): Result<ProgressDto> = runCatching { api.getProgress(bearer(token)) }

    // ---- Gyms ----
    suspend fun searchGyms(query: String?): Result<List<GymDto>> = runCatching {
        api.searchGyms(query?.trim()?.takeIf { it.isNotEmpty() })
    }

    suspend fun getGym(id: String): Result<GymDto> = runCatching { api.getGym(id) }

    suspend fun getMyGyms(token: String): Result<List<GymDto>> = runCatching { api.getMyGyms(bearer(token)) }

    suspend fun createPlan(
        token: String,
        gymId: String,
        name: String,
        price: Double,
        durationDays: Int
    ): Result<PlanDto> = runCatching {
        api.createPlan(bearer(token), CreatePlanRequest(gymId, name, price, durationDays))
    }

    // ---- Memberships & join requests ----
    suspend fun getMyMemberships(token: String): Result<List<MembershipDto>> = runCatching {
        api.getMyMemberships(bearer(token))
    }

    suspend fun getGymMembers(token: String, gymId: String): Result<List<MemberRowDto>> = runCatching {
        api.getGymMembers(bearer(token), gymId)
    }

    suspend fun createJoinRequest(token: String, gymId: String, planId: String?): Result<JoinRequestDto> = runCatching {
        api.createJoinRequest(bearer(token), CreateJoinRequest(gymId, planId))
    }

    suspend fun getMyJoinRequests(token: String): Result<List<JoinRequestDto>> = runCatching {
        api.getMyJoinRequests(bearer(token))
    }

    suspend fun getGymJoinRequests(token: String, gymId: String): Result<List<JoinRequestDto>> = runCatching {
        api.getGymJoinRequests(bearer(token), gymId)
    }

    suspend fun decideJoinRequest(token: String, requestId: String, approve: Boolean): Result<JoinRequestDto> =
        runCatching {
            if (approve) api.approveJoinRequest(bearer(token), requestId)
            else api.rejectJoinRequest(bearer(token), requestId)
        }

    // ---- Attendance ----
    suspend fun checkIn(token: String, gymId: String): Result<AttendanceDto> = runCatching {
        api.checkIn(bearer(token), CheckInRequest(gymId))
    }

    suspend fun getMyAttendance(token: String, gymId: String? = null): Result<List<AttendanceDto>> = runCatching {
        api.getMyAttendance(bearer(token), gymId)
    }

    suspend fun getGymAttendance(token: String, gymId: String, fromIso: String?): Result<List<AttendanceDto>> =
        runCatching { api.getGymAttendance(bearer(token), gymId, fromIso) }

    // ---- Payments ----
    suspend fun payFee(token: String, gymId: String): Result<PaymentDto> = runCatching {
        api.initiatePayment(bearer(token), InitiatePaymentRequest(gymId))
    }

    suspend fun getMyPayments(token: String): Result<List<PaymentDto>> = runCatching {
        api.getMyPayments(bearer(token))
    }
}
