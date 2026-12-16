package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val detectionDao: DetectionDao
) : ViewModel() {

    val detections: StateFlow<List<DetectionEntity>> = detectionDao.getAllDetections()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _selectedDetection = MutableStateFlow<DetectionEntity?>(null)
    val selectedDetection: StateFlow<DetectionEntity?> = _selectedDetection.asStateFlow()

    fun loadDetection(id: Long) {
        viewModelScope.launch {
            _selectedDetection.value = detectionDao.getDetectionById(id)
        }
    }

    fun deleteDetection(id: Long) {
        viewModelScope.launch {
            detectionDao.deleteById(id)
        }
    }

    fun markAsSafe(id: Long) {
        viewModelScope.launch {
            detectionDao.markAsSafe(id)
            _selectedDetection.value = detectionDao.getDetectionById(id)
        }
    }
}
