package com.gympr.app.ui.screens.gyms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.network.AttendanceDto
import com.gympr.app.network.GymDto
import com.gympr.app.network.JoinRequestDto
import com.gympr.app.network.MemberRowDto
import com.gympr.app.network.MembershipDto
import com.gympr.app.network.PlanDto
import com.gympr.app.network.friendlyMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class GymsTab { MY_GYM, FIND, MANAGE }

data class GymsUiState(
    val loading: Boolean = true,
    val role: String = "MEMBER",
    val tab: GymsTab = GymsTab.MY_GYM,

    // member side
    val memberships: List<MembershipDto> = emptyList(),
    val myRequests: List<JoinRequestDto> = emptyList(),
    val visitsThisMonth: Map<String, Int> = emptyMap(),
    val busyGymId: String? = null,

    // find gyms
    val query: String = "",
    val results: List<GymDto> = emptyList(),
    val searching: Boolean = false,

    // owner side
    val ownedGyms: List<GymDto> = emptyList(),
    val selectedGymId: String? = null,
    val pendingRequests: List<JoinRequestDto> = emptyList(),
    val members: List<MemberRowDto> = emptyList(),
    val todayCheckIns: List<AttendanceDto> = emptyList(),
    val plans: List<PlanDto> = emptyList(),

    /** A payment page to open in the browser (set when a real gateway is configured). */
    val openUrl: String? = null,

    val message: String? = null
) {
    val isOwner: Boolean get() = role == "OWNER"
}

/**
 * Everything gym-related in one place:
 *  - members: their membership(s), check in, pay fees, find & request to join gyms
 *  - owners: approve join requests, see members and today's check-ins, manage fee plans
 */
class GymsViewModel(
    private val repository: GymprRepository,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(GymsUiState())
    val uiState: StateFlow<GymsUiState> = _uiState

    private var initialised = false
    private var searchJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val me = repository.getMe(token).getOrNull()
            val role = me?.role ?: _uiState.value.role
            _uiState.update {
                it.copy(
                    role = role,
                    // Pick the starting tab once; afterwards keep whatever the user chose.
                    tab = if (initialised) it.tab else if (role == "OWNER") GymsTab.MANAGE else GymsTab.MY_GYM
                )
            }
            initialised = true

            if (role == "OWNER") loadOwner() else loadMember()
            runSearch(_uiState.value.query)
            _uiState.update { it.copy(loading = false) }
        }
    }

    // ---- loading ----

    private suspend fun loadMember() = coroutineScope {
        val membershipsCall = async { repository.getMyMemberships(token) }
        val requestsCall = async { repository.getMyJoinRequests(token) }
        val attendanceCall = async { repository.getMyAttendance(token) }

        val month = YearMonth.now().toString() // e.g. "2026-10"
        val visits = attendanceCall.await().getOrNull().orEmpty()
            .filter { it.scannedAt.startsWith(month) }
            .groupingBy { it.gymId }
            .eachCount()

        _uiState.update {
            it.copy(
                memberships = membershipsCall.await().getOrNull() ?: it.memberships,
                myRequests = requestsCall.await().getOrNull() ?: it.myRequests,
                visitsThisMonth = visits
            )
        }
    }

    private suspend fun loadOwner() {
        val gyms = repository.getMyGyms(token).getOrNull().orEmpty()
        val current = _uiState.value.selectedGymId
        val selected = gyms.firstOrNull { it.id == current }?.id ?: gyms.firstOrNull()?.id
        _uiState.update { it.copy(ownedGyms = gyms, selectedGymId = selected) }
        if (selected != null) loadOwnerData(selected)
    }

    private suspend fun loadOwnerData(gymId: String) = coroutineScope {
        val requestsCall = async { repository.getGymJoinRequests(token, gymId) }
        val membersCall = async { repository.getGymMembers(token, gymId) }
        val attendanceCall = async { repository.getGymAttendance(token, gymId, startOfTodayIso()) }
        val gymCall = async { repository.getGym(gymId) }

        _uiState.update {
            it.copy(
                pendingRequests = requestsCall.await().getOrNull() ?: it.pendingRequests,
                members = membersCall.await().getOrNull() ?: it.members,
                todayCheckIns = attendanceCall.await().getOrNull() ?: it.todayCheckIns,
                plans = gymCall.await().getOrNull()?.plans ?: it.plans
            )
        }
    }

    private fun startOfTodayIso(): String =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toString()

    // ---- UI actions ----

    fun setTab(tab: GymsTab) {
        _uiState.update { it.copy(tab = tab) }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350) // wait for a pause in typing before hitting the server
            runSearch(query)
        }
    }

    private suspend fun runSearch(query: String) {
        _uiState.update { it.copy(searching = true) }
        repository.searchGyms(query)
            .onSuccess { gyms -> _uiState.update { it.copy(results = gyms, searching = false) } }
            .onFailure { error ->
                _uiState.update {
                    it.copy(searching = false, message = error.friendlyMessage("Couldn't search gyms"))
                }
            }
    }

    // ---- member actions ----

    /** Stand-in for scanning the gym's QR code: checks in at that gym directly. */
    fun checkIn(gymId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyGymId = gymId) }
            repository.checkIn(token, gymId)
                .onSuccess { record ->
                    val text = if (record.alreadyCheckedIn) "You're already checked in today" else "Checked in — nice work!"
                    _uiState.update { it.copy(message = text) }
                    if (_uiState.value.isOwner) {
                        _uiState.value.selectedGymId?.let { loadOwnerData(it) }
                    } else {
                        loadMember()
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't check in")) }
                }
            _uiState.update { it.copy(busyGymId = null) }
        }
    }

    fun payFee(gymId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyGymId = gymId) }
            repository.payFee(token, gymId)
                .onSuccess { payment ->
                    val url = payment.paymentUrl
                    val text = when {
                        url != null -> "Finish paying in your browser — your fee status updates when it's done"
                        payment.status == "paid" -> "Paid ${rupees(payment.amount)} (demo payment) — membership extended"
                        else -> "Payment started — it will show as paid once confirmed"
                    }
                    _uiState.update { it.copy(message = text, openUrl = url) }
                    if (url == null) loadMember()
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Payment failed")) }
                }
            _uiState.update { it.copy(busyGymId = null) }
        }
    }

    // ---- owner actions ----

    fun selectOwnedGym(gymId: String) {
        _uiState.update { it.copy(selectedGymId = gymId) }
        viewModelScope.launch { loadOwnerData(gymId) }
    }

    fun decide(request: JoinRequestDto, approve: Boolean) {
        viewModelScope.launch {
            repository.decideJoinRequest(token, request.id, approve)
                .onSuccess {
                    val who = request.member?.name ?: "Member"
                    _uiState.update { it.copy(message = if (approve) "$who approved" else "$who rejected") }
                    _uiState.value.selectedGymId?.let { loadOwnerData(it) }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't update the request")) }
                }
        }
    }

    fun addPlan(name: String, priceText: String, daysText: String) {
        val gymId = _uiState.value.selectedGymId ?: return
        val price = priceText.toDoubleOrNull()
        val days = daysText.toIntOrNull() ?: 30
        if (name.isBlank() || price == null || price < 0 || days <= 0) {
            _uiState.update { it.copy(message = "Enter a plan name, a price and a number of days") }
            return
        }
        viewModelScope.launch {
            repository.createPlan(token, gymId, name.trim(), price, days)
                .onSuccess {
                    _uiState.update { it.copy(message = "Plan added") }
                    loadOwnerData(gymId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't add the plan")) }
                }
        }
    }

    fun consumeOpenUrl() {
        _uiState.update { it.copy(openUrl = null) }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
