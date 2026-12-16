package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.privacy.DataLifecycleManager
import com.scamshield.app.privacy.NetworkStats
import com.scamshield.app.privacy.StorageStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PrivacyViewModel @Inject constructor(
    private val dataLifecycleManager: DataLifecycleManager,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val storageStats: StateFlow<StorageStats> = dataLifecycleManager.storageStats
    val networkStats: StateFlow<NetworkStats> = dataLifecycleManager.networkStats

    fun refresh() {
        dataLifecycleManager.refreshStats()
    }

    fun deleteAllDetectionLogs() {
        viewModelScope.launch {
            dataLifecycleManager.deleteAllDetectionLogs()
        }
    }

    fun deleteEverything() {
        viewModelScope.launch {
            dataLifecycleManager.deleteEverything()
            userPreferencesRepository.clearAll()
        }
    }
}
