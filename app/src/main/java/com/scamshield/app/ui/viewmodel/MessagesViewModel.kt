package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.local.MessageScanDao
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.messages.MessageScanResult
import com.scamshield.app.messages.SmsScamAnalyzer
import com.scamshield.app.messages.UrlRiskStatus
import com.scamshield.app.model.ThreatLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel backing offline SMS/message & URL scanning plus privacy-preserving
 * local Room scan metadata (raw message text is kept only in memory while inspecting).
 */
@HiltViewModel
class MessagesViewModel @Inject constructor(
    private val analyzer: SmsScamAnalyzer,
    private val messageScanDao: MessageScanDao
) : ViewModel() {

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _wasSharedInput = MutableStateFlow(false)
    val wasSharedInput: StateFlow<Boolean> = _wasSharedInput.asStateFlow()

    private val _latestResult = MutableStateFlow<MessageScanResult?>(null)
    val latestResult: StateFlow<MessageScanResult?> = _latestResult.asStateFlow()

    val scanHistory: StateFlow<List<MessageScanEntity>> = messageScanDao.getAllScans()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun applySharedText(sharedText: String) {
        _inputText.value = sharedText
        _wasSharedInput.value = sharedText.isNotBlank()
        _latestResult.value = null
    }

    fun clearCurrentScan() {
        _inputText.value = ""
        _wasSharedInput.value = false
        _latestResult.value = null
    }

    fun scanCurrentMessage() {
        val text = _inputText.value.trim()
        if (text.isBlank()) return
        val wasShared = _wasSharedInput.value
        val result = analyzer.analyzeMessage(rawMessage = text, wasShared = wasShared)
        _latestResult.value = result

        val suspiciousUrls = result.urlFindings.any {
            it.status != UrlRiskStatus.UNVERIFIED_EXTERNAL
        }
        viewModelScope.launch {
            messageScanDao.insertScan(
                MessageScanEntity(
                    timestamp = result.scannedAtMs,
                    riskLevel = result.riskLevel.name,
                    scamCategory = result.scamCategory,
                    reasonSummary = result.reason.take(220),
                    urlCount = result.urlFindings.size,
                    hasSuspiciousUrl = suspiciousUrls,
                    wasWarningShown = result.riskLevel >= ThreatLevel.MEDIUM,
                    sourceType = if (wasShared) "SHARED" else "PASTED"
                )
            )
        }
    }

    fun deleteScanRecord(id: Long) {
        viewModelScope.launch {
            messageScanDao.deleteById(id)
        }
    }

    fun clearScanHistory() {
        viewModelScope.launch {
            messageScanDao.deleteAll()
        }
    }
}
