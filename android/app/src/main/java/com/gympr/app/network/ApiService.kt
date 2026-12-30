package com.gympr.app.network

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.Part
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // ---- Auth ----
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): AuthResponse

    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") authHeader: String): Unit

    @GET("auth/me")
    suspend fun me(@Header("Authorization") authHeader: String): UserDto

    // ---- Exercises & PRs ----
    @GET("exercises")
    suspend fun getExercises(): List<ExerciseDto>

    @GET("pr-records/leaderboard")
    suspend fun getLeaderboard(
        @Header("Authorization") authHeader: String,
        @Query("exerciseId") exerciseId: String,
        @Query("gymId") gymId: String? = null,
        @Query("limit") limit: Int = 20
    ): List<LeaderboardEntryDto>

    @POST("pr-records")
    suspend fun createPrRecord(
        @Header("Authorization") authHeader: String,
        @Body body: CreatePrRequest
    ): PrRecordDto

    @GET("pr-records/member/{memberId}")
    suspend fun getPrHistory(
        @Header("Authorization") authHeader: String,
        @Path("memberId") memberId: String
    ): List<PrRecordDto>

    @Multipart
    @POST("uploads/pr-video")
    suspend fun uploadPrVideo(
        @Header("Authorization") authHeader: String,
        @Part video: MultipartBody.Part
    ): UploadDto

    // ---- Progress ----
    @GET("progress/me")
    suspend fun getProgress(@Header("Authorization") authHeader: String): ProgressDto

    // ---- Gyms ----
    @GET("gyms")
    suspend fun searchGyms(@Query("search") search: String? = null): List<GymDto>

    @GET("gyms/{id}")
    suspend fun getGym(@Path("id") id: String): GymDto

    @GET("gyms/mine")
    suspend fun getMyGyms(@Header("Authorization") authHeader: String): List<GymDto>

    @POST("plans")
    suspend fun createPlan(
        @Header("Authorization") authHeader: String,
        @Body body: CreatePlanRequest
    ): PlanDto

    // ---- Memberships & join requests ----
    @GET("members/me/memberships")
    suspend fun getMyMemberships(@Header("Authorization") authHeader: String): List<MembershipDto>

    @GET("members/gym/{gymId}")
    suspend fun getGymMembers(
        @Header("Authorization") authHeader: String,
        @Path("gymId") gymId: String
    ): List<MemberRowDto>

    @POST("join-requests")
    suspend fun createJoinRequest(
        @Header("Authorization") authHeader: String,
        @Body body: CreateJoinRequest
    ): JoinRequestDto

    @GET("join-requests/me")
    suspend fun getMyJoinRequests(@Header("Authorization") authHeader: String): List<JoinRequestDto>

    @GET("join-requests/gym/{gymId}")
    suspend fun getGymJoinRequests(
        @Header("Authorization") authHeader: String,
        @Path("gymId") gymId: String
    ): List<JoinRequestDto>

    @PATCH("join-requests/{id}/approve")
    suspend fun approveJoinRequest(
        @Header("Authorization") authHeader: String,
        @Path("id") id: String
    ): JoinRequestDto

    @PATCH("join-requests/{id}/reject")
    suspend fun rejectJoinRequest(
        @Header("Authorization") authHeader: String,
        @Path("id") id: String
    ): JoinRequestDto

    // ---- Attendance ----
    @POST("attendance/check-in")
    suspend fun checkIn(
        @Header("Authorization") authHeader: String,
        @Body body: CheckInRequest
    ): AttendanceDto

    @GET("attendance/me")
    suspend fun getMyAttendance(
        @Header("Authorization") authHeader: String,
        @Query("gymId") gymId: String? = null
    ): List<AttendanceDto>

    @GET("attendance/gym/{gymId}")
    suspend fun getGymAttendance(
        @Header("Authorization") authHeader: String,
        @Path("gymId") gymId: String,
        @Query("from") from: String? = null
    ): List<AttendanceDto>

    // ---- Payments ----
    @POST("payments/initiate")
    suspend fun initiatePayment(
        @Header("Authorization") authHeader: String,
        @Body body: InitiatePaymentRequest
    ): PaymentDto

    @GET("payments/me")
    suspend fun getMyPayments(@Header("Authorization") authHeader: String): List<PaymentDto>
}
