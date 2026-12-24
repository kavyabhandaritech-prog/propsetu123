package com.example.ui.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class PendingAuthAction(val label: String) {
    data class SaveProperty(val propertyId: String) : PendingAuthAction("Save this property")
    data class EnquireProperty(val propertyId: String) : PendingAuthAction("Contact / enquire about this home")
    data class ScheduleVisit(val propertyId: String) : PendingAuthAction("Schedule a visit")
    data class ReportListing(val propertyId: String) : PendingAuthAction("Report this listing")
    data class ConnectFlatmate(val flatmateId: String) : PendingAuthAction("Connect with flatmate poster")
    data object PostFlatmateNeed : PendingAuthAction("Post a flatmate or room request")
    data object PostListing : PendingAuthAction("Post a rental property")
    data object PostRequirement : PendingAuthAction("Post your requirement")
    data object OpenWorkspace : PendingAuthAction("Open your workspace dashboard")
}

/**
 * Preserves a guest's intended destination/action across the Firebase Auth transition
 * (including key(uid) ViewModel re-instantiation after Google Sign-In or Email OTP verification).
 */
object PendingAuthActionStore {
    private val _pendingAction = MutableStateFlow<PendingAuthAction?>(null)
    val pendingAction: StateFlow<PendingAuthAction?> = _pendingAction.asStateFlow()

    fun set(action: PendingAuthAction) {
        _pendingAction.value = action
    }

    fun consume(): PendingAuthAction? {
        val current = _pendingAction.value
        _pendingAction.value = null
        return current
    }

    fun clear() {
        _pendingAction.value = null
    }
}
