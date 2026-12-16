package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.privacy.DataLifecycleManager
import com.scamshield.app.privacy.NetworkStats
import com.scamshield.app.privacy.PrivacySecurityAuditor
import com.scamshield.app.privacy.SecurityAuditResult
import com.scamshield.app.privacy.StorageStats
import com.scamshield.app.privacy.StoredDataSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PrivacyViewModel @Inject constructor(
    private val dataLifecycleManager: DataLifecycleManager,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val privacySecurityAuditor: PrivacySecurityAuditor
) : ViewModel() {

    val storageStats: StateFlow<StorageStats> = dataLifecycleManager.storageStats
    val networkStats: StateFlow<NetworkStats> = dataLifecycleManager.networkStats

    private val _auditResult = MutableStateFlow(privacySecurityAuditor.runAudit())
    val auditResult: StateFlow<SecurityAuditResult> = _auditResult.asStateFlow()

    private val _storedDataSummary = MutableStateFlow<StoredDataSummary?>(null)
    val storedDataSummary: StateFlow<StoredDataSummary?> = _storedDataSummary.asStateFlow()

    init {
        loadStoredData()
    }

    fun loadStoredData() {
        viewModelScope.launch {
            _storedDataSummary.value = dataLifecycleManager.getAllStoredData()
        }
    }

    fun refresh() {
        dataLifecycleManager.refreshStats()
        _auditResult.value = privacySecurityAuditor.runAudit()
        loadStoredData()
    }

    fun deleteDetectionLog(id: Long) {
        viewModelScope.launch {
            dataLifecycleManager.deleteDetectionLog(id)
            _auditResult.value = privacySecurityAuditor.runAudit()
            _storedDataSummary.value = dataLifecycleManager.getAllStoredData()
        }
    }

    fun deleteAllDetectionLogs() {
        viewModelScope.launch {
            dataLifecycleManager.deleteAllDetectionLogs()
            _auditResult.value = privacySecurityAuditor.runAudit()
            _storedDataSummary.value = dataLifecycleManager.getAllStoredData()
        }
    }

    fun deleteEverything() {
        viewModelScope.launch {
            privacySecurityAuditor.wipeVolatileBuffersAndLogs()
            dataLifecycleManager.deleteEverything()
            userPreferencesRepository.clearAll()
            _auditResult.value = privacySecurityAuditor.runAudit()
            _storedDataSummary.value = dataLifecycleManager.getAllStoredData()
        }
    }
}
