package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiScriptStoryboard
import com.example.ai.AiStudioRepository
import com.example.core.AppPreferences
import com.example.core.MidadMediaUtils
import com.example.domain.ColorGradingSettings
import com.example.domain.SubtitleItem
import com.example.imageeditor.PhotoEditState
import com.example.imageeditor.PhotoEditorEngine
import com.example.imageeditor.PhotoExportFormat
import com.example.imageeditor.PhotoTextLayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

class AiStudioViewModel(
    private val aiRepo: AiStudioRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    val prefsState = preferences.stateFlow.stateIn(viewModelScope, SharingStarted.Eagerly, com.example.core.StudioPreferencesState())

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _scriptStoryboard = MutableStateFlow<AiScriptStoryboard?>(null)
    val scriptStoryboard: StateFlow<AiScriptStoryboard?> = _scriptStoryboard.asStateFlow()

    private val _generatedSubtitles = MutableStateFlow<List<SubtitleItem>>(emptyList())
    val generatedSubtitles: StateFlow<List<SubtitleItem>> = _generatedSubtitles.asStateFlow()

    private val _generatedBitmap = MutableStateFlow<Bitmap?>(null)
    val generatedBitmap: StateFlow<Bitmap?> = _generatedBitmap.asStateFlow()

    private val _aiColorSuggestion = MutableStateFlow<Pair<ColorGradingSettings, String>?>(null)
    val aiColorSuggestion: StateFlow<Pair<ColorGradingSettings, String>?> = _aiColorSuggestion.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun acceptAiCloudConsent() {
        viewModelScope.launch { preferences.setAiCloudConsent(true) }
    }

    fun sendAssistantPrompt(prompt: String) {
        if (prompt.isBlank()) return
        val userMsg = AiChatMessage(UUID.randomUUID().toString(), true, prompt)
        val replyId = UUID.randomUUID().toString()
        _messages.value = _messages.value + userMsg + AiChatMessage(replyId, false, "...")
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            aiRepo.streamAssistant(prompt)
                .catch { err ->
                    _errorMessage.value = err.localizedMessage ?: "تعذر الاتصال بـ Gemini AI"
                    _messages.value = _messages.value.filterNot { it.id == replyId }
                    _isBusy.value = false
                }
                .collect { accumulated ->
                    _messages.value = _messages.value.map {
                        if (it.id == replyId) it.copy(text = accumulated) else it
                    }
                }
            _isBusy.value = false
        }
    }

    fun generateScript(topic: String, platform: String, language: String) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = aiRepo.generateScriptAndStoryboard(topic, platform, language)
            if (res.isSuccess) {
                _scriptStoryboard.value = res.getOrThrow()
            } else {
                _errorMessage.value = res.exceptionOrNull()?.localizedMessage
            }
            _isBusy.value = false
        }
    }

    fun generateSubtitles(transcript: String, targetLanguage: String, totalDurationMs: Long) {
        if (transcript.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = aiRepo.generateAndTranslateSubtitles(transcript, targetLanguage, totalDurationMs.coerceAtLeast(4000L))
            if (res.isSuccess) {
                _generatedSubtitles.value = res.getOrThrow()
            } else {
                _errorMessage.value = res.exceptionOrNull()?.localizedMessage
            }
            _isBusy.value = false
        }
    }

    fun analyzeFrameColor(frameBitmap: Bitmap, moodGoal: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = aiRepo.analyzeFrameColorWithAi(frameBitmap, moodGoal)
            if (res.isSuccess) {
                _aiColorSuggestion.value = res.getOrThrow()
            } else {
                _errorMessage.value = res.exceptionOrNull()?.localizedMessage
            }
            _isBusy.value = false
        }
    }

    fun generateThumbnailOrArtwork(prompt: String, landscape16x9: Boolean) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = aiRepo.generateImageOrThumbnail(prompt, landscape16x9)
            if (res.isSuccess) {
                _generatedBitmap.value = res.getOrThrow()
            } else {
                _errorMessage.value = res.exceptionOrNull()?.localizedMessage
            }
            _isBusy.value = false
        }
    }

    fun clearError() { _errorMessage.value = null }
}

class PhotoEditorViewModel(
    private val appContext: Context,
    private val aiRepo: AiStudioRepository
) : ViewModel() {

    private val _sourceBitmap = MutableStateFlow<Bitmap?>(null)
    val sourceBitmap: StateFlow<Bitmap?> = _sourceBitmap.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    private val _editState = MutableStateFlow(PhotoEditState())
    val editState: StateFlow<PhotoEditState> = _editState.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _currentImageUri = MutableStateFlow<Uri?>(null)
    val currentImageUri: StateFlow<Uri?> = _currentImageUri.asStateFlow()

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            _isProcessing.value = true
            val bmp = PhotoEditorEngine.loadBitmapFromUri(appContext, uri)
            if (bmp != null) {
                _currentImageUri.value = uri
                _sourceBitmap.value = bmp
                _editState.value = PhotoEditState()
                renderPreview()
            } else {
                _statusMessage.value = "تعذر فتح الصورة المختارة"
            }
            _isProcessing.value = false
        }
    }

    fun setBitmapDirect(bmp: Bitmap) {
        _currentImageUri.value = null
        _sourceBitmap.value = bmp
        _editState.value = PhotoEditState()
        renderPreview()
    }

    fun updateState(transform: (PhotoEditState) -> PhotoEditState) {
        _editState.value = transform(_editState.value)
        renderPreview()
    }

    fun addTextLayer(text: String, colorInt: Int) {
        if (text.isBlank()) return
        val layer = PhotoTextLayer(
            id = UUID.randomUUID().toString().take(8),
            text = text,
            colorInt = colorInt
        )
        updateState { it.copy(textLayers = it.textLayers + layer) }
    }

    fun renderPreview() {
        val src = _sourceBitmap.value ?: return
        val state = _editState.value
        viewModelScope.launch {
            _previewBitmap.value = PhotoEditorEngine.renderEditedBitmap(src, state)
        }
    }

    fun editCurrentImageWithAi(instruction: String) {
        val src = _previewBitmap.value ?: _sourceBitmap.value ?: return
        if (instruction.isBlank()) return
        viewModelScope.launch {
            _isProcessing.value = true
            val res = aiRepo.editImageWithAi(src, instruction)
            if (res.isSuccess) {
                val edited = res.getOrThrow()
                _sourceBitmap.value = edited
                _editState.value = PhotoEditState()
                _previewBitmap.value = edited
                _statusMessage.value = "تم تعديل الصورة بالذكاء الاصطناعي بنجاح"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "فشل تعديل الصورة بالذكاء الاصطناعي"
            }
            _isProcessing.value = false
        }
    }

    fun exportPhoto(format: PhotoExportFormat, shareAfter: Boolean = false) {
        val bmp = _previewBitmap.value ?: return
        viewModelScope.launch {
            _isProcessing.value = true
            val outFile = File(MidadMediaUtils.getExportsDir(appContext), "midad_photo_${System.currentTimeMillis()}.${format.ext}")
            val res = PhotoEditorEngine.exportBitmap(bmp, outFile, format)
            _isProcessing.value = false
            if (res.isSuccess) {
                val publicRes = MidadMediaUtils.saveImageToMidadStudioFolder(appContext, outFile, outFile.name, format.mimeType)
                _statusMessage.value = if (publicRes.isSuccess) {
                    "تم حفظ الصورة في مجلد Midad Studio: ${outFile.name}"
                } else {
                    "تم حفظ الصورة: ${outFile.name}"
                }
                if (shareAfter) {
                    MidadMediaUtils.shareFile(appContext, outFile, format.mimeType, "مشاركة صورة من مِداد ستوديو")
                }
            } else {
                _statusMessage.value = "فشل حفظ الصورة"
            }
        }
    }

    fun clearStatus() { _statusMessage.value = null }
}
