package com.scamshield.app.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.telecom.CallHistoryEntry
import com.scamshield.app.telecom.CallHistoryRepository
import com.scamshield.app.telecom.ContactsRepository
import com.scamshield.app.telecom.DeviceContact
import com.scamshield.app.telecom.IncomingCallerRiskEvaluator
import com.scamshield.app.telecom.OutgoingCallResult
import com.scamshield.app.telecom.SimPhoneAccountOption
import com.scamshield.app.telecom.TelecomOutgoingCallManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel unifying outgoing SIM calling (TelecomManager.placeCall), local Contacts,
 * and local CallLog call history cleanly within the Default Dialer experience.
 */
@HiltViewModel
class TelecomPhoneViewModel @Inject constructor(
    private val outgoingCallManager: TelecomOutgoingCallManager,
    private val contactsRepository: ContactsRepository,
    private val callHistoryRepository: CallHistoryRepository,
    private val callerRiskEvaluator: IncomingCallerRiskEvaluator
) : ViewModel() {

    private val _availableAccounts = MutableStateFlow<List<SimPhoneAccountOption>>(emptyList())
    val availableAccounts: StateFlow<List<SimPhoneAccountOption>> = _availableAccounts.asStateFlow()

    private val _contacts = MutableStateFlow<List<DeviceContact>>(emptyList())
    val contacts: StateFlow<List<DeviceContact>> = _contacts.asStateFlow()

    private val _pickedContact = MutableStateFlow<DeviceContact?>(null)
    val pickedContact: StateFlow<DeviceContact?> = _pickedContact.asStateFlow()

    private val _hasContactsPermission = MutableStateFlow(contactsRepository.hasContactsPermission())
    val hasContactsPermission: StateFlow<Boolean> = _hasContactsPermission.asStateFlow()

    private val _callHistory = MutableStateFlow<List<CallHistoryEntry>>(emptyList())
    val callHistory: StateFlow<List<CallHistoryEntry>> = _callHistory.asStateFlow()

    private val _hasCallLogPermission = MutableStateFlow(callHistoryRepository.hasCallLogPermission())
    val hasCallLogPermission: StateFlow<Boolean> = _hasCallLogPermission.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        refreshPhoneAccounts()
        refreshContacts()
        refreshCallHistory()
    }

    fun refreshPhoneAccounts() {
        _availableAccounts.value = outgoingCallManager.loadCallCapablePhoneAccounts()
    }

    fun refreshContacts() {
        val granted = contactsRepository.hasContactsPermission()
        _hasContactsPermission.value = granted
        if (!granted) {
            _contacts.value = emptyList()
            return
        }
        viewModelScope.launch {
            _contacts.value = contactsRepository.loadContacts()
        }
    }

    fun resolvePickedContact(uri: Uri) {
        viewModelScope.launch {
            _pickedContact.value = contactsRepository.resolvePickedPhoneUri(uri)
        }
    }

    fun clearPickedContact() {
        _pickedContact.value = null
    }

    fun refreshCallHistory() {
        val granted = callHistoryRepository.hasCallLogPermission()
        _hasCallLogPermission.value = granted
        if (!granted) {
            _callHistory.value = emptyList()
            return
        }
        viewModelScope.launch {
            _callHistory.value = callHistoryRepository.loadRecentCalls()
        }
    }

    fun reportNumberAsSpam(phoneNumber: String) {
        viewModelScope.launch {
            callerRiskEvaluator.reportNumberAsSpam(phoneNumber)
        }
    }

    fun markNumberSafe(phoneNumber: String) {
        viewModelScope.launch {
            callerRiskEvaluator.markNumberSafe(phoneNumber)
        }
    }

    fun formatPhoneNumber(rawNumber: String): String = outgoingCallManager.formatDisplayNumber(rawNumber)

    fun placeOutgoingCall(rawNumber: String, account: SimPhoneAccountOption? = null): OutgoingCallResult {
        return outgoingCallManager.placeOutgoingCall(rawNumber, account)
    }
}
