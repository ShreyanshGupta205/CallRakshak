package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.privacy.DataLifecycleManager
import com.scamshield.app.privacy.NetworkStats
import com.scamshield.app.privacy.PrivacySecurityAuditor
import com.scamshield.app.privacy.SecurityAuditResult
import com.scamshield.app.privacy.StorageStats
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

    fun refresh() {
        dataLifecycleManager.refreshStats()
        _auditResult.value = privacySecurityAuditor.runAudit()
    }

    fun deleteAllDetectionLogs() {
        viewModelScope.launch {
            dataLifecycleManager.deleteAllDetectionLogs()
            _auditResult.value = privacySecurityAuditor.runAudit()
        }
    }

    fun deleteEverything() {
        viewModelScope.launch {
            privacySecurityAuditor.wipeVolatileBuffersAndLogs()
            dataLifecycleManager.deleteEverything()
            userPreferencesRepository.clearAll()
            _auditResult.value = privacySecurityAuditor.runAudit()
        }
    }
}
