package com.scamshield.app.ml

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the Gemma LLM model - extraction from assets and availability.
 *
 * The model is bundled in assets/ and extracted to internal storage on first launch.
 * This avoids the 100MB APK limit for Play Store while still bundling the model.
 */
@Singleton
class GemmaModelManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _extractionState = MutableStateFlow(ExtractionState.NOT_STARTED)
    val extractionState: StateFlow<ExtractionState> = _extractionState.asStateFlow()

    private val _extractionProgress = MutableStateFlow(0f)
    val extractionProgress: StateFlow<Float> = _extractionProgress.asStateFlow()

    /**
     * Get the path to the extracted model file.
     */
    fun getModelPath(): String {
        return File(context.filesDir, MODEL_FILENAME).absolutePath
    }

    /**
     * Check if the model is already extracted and ready.
     * Also checks alternate locations (ADB push, external storage).
     */
    fun isModelReady(): Boolean {
        return getAvailableModelPath() != null
    }

    /**
     * Find the model in any of the supported locations.
     */
    fun getAvailableModelPath(): String? {
        val possiblePaths = listOf(
            // Primary: app's internal files directory
            File(context.filesDir, MODEL_FILENAME).absolutePath,
            // ADB push location
            "/data/local/tmp/scamshield/$MODEL_FILENAME",
            // External storage
            context.getExternalFilesDir(null)?.let { File(it, MODEL_FILENAME).absolutePath }
        )

        return possiblePaths.filterNotNull().firstOrNull { path ->
            val file = File(path)
            file.exists() && file.length() > MIN_MODEL_SIZE
        }
    }

    /**
     * Check if model exists in assets (including AI pack assets).
     * For install-time AI packs, assets are merged with app assets.
     */
    fun isModelBundled(): Boolean {
        return try {
            // For install-time AI packs, assets are accessible via normal AssetManager
            context.assets.open(MODEL_FILENAME).use { inputStream ->
                // Check if we can read at least some bytes
                inputStream.available() > 0
            }
        } catch (e: Exception) {
            Log.d(TAG, "Model not found in assets: ${e.message}")
            false
        }
    }

    /**
     * Extract the model from assets to internal storage.
     * Call this on first launch or if model file is missing.
     */
    suspend fun extractModelIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        if (isModelReady()) {
            Log.i(TAG, "Model already extracted")
            _extractionState.value = ExtractionState.COMPLETED
            return@withContext true
        }

        if (!isModelBundled()) {
            Log.w(TAG, "Model not bundled in assets")
            _extractionState.value = ExtractionState.NOT_BUNDLED
            return@withContext false
        }

        _extractionState.value = ExtractionState.EXTRACTING
        _extractionProgress.value = 0f

        try {
            val outputFile = File(getModelPath())

            // Delete partial file if exists
            if (outputFile.exists()) {
                outputFile.delete()
            }

            context.assets.open(MODEL_FILENAME).use { inputStream ->
                FileOutputStream(outputFile).use { outputStream ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var bytesRead: Int
                    var totalBytesRead = 0L
                    val totalSize = inputStream.available().toLong()

                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        outputStream.write(buffer, 0, bytesRead)
                        totalBytesRead += bytesRead

                        // Update progress
                        if (totalSize > 0) {
                            _extractionProgress.value = totalBytesRead.toFloat() / totalSize
                        }
                    }
                }
            }

            if (isModelReady()) {
                Log.i(TAG, "Model extracted successfully: ${outputFile.length()} bytes")
                _extractionState.value = ExtractionState.COMPLETED
                true
            } else {
                Log.e(TAG, "Model extraction failed - file too small")
                outputFile.delete()
                _extractionState.value = ExtractionState.FAILED
                false
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to extract model", e)
            _extractionState.value = ExtractionState.FAILED
            false
        }
    }

    /**
     * Delete the extracted model to free space.
     */
    fun deleteExtractedModel() {
        try {
            File(getModelPath()).delete()
            _extractionState.value = ExtractionState.NOT_STARTED
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting model", e)
        }
    }

    /**
     * Get model file size in MB.
     */
    fun getModelSizeMB(): Long {
        val file = File(getModelPath())
        return if (file.exists()) file.length() / (1024 * 1024) else 0
    }

    companion object {
        private const val TAG = "GemmaModelManager"

        // Model filename - must match what's in AI pack assets/
        const val MODEL_FILENAME = "gemma-2b-it-gpu-int4.bin"

        // Minimum valid model size (at least 500MB)
        private const val MIN_MODEL_SIZE = 500 * 1024 * 1024L

        // Buffer size for extraction (1MB)
        private const val BUFFER_SIZE = 1024 * 1024
    }
}

/**
 * State of model extraction.
 */
enum class ExtractionState {
    NOT_STARTED,
    NOT_BUNDLED,
    EXTRACTING,
    COMPLETED,
    FAILED
}
