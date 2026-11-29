package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudExportLog
import com.example.data.cloud.CloudProjectRecord
import com.example.data.cloud.CloudSharedTemplate
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.CloudUserProfile
import com.example.domain.MidadProject
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudSyncViewModel(
    private val userId: String,
    private val repo: CloudSyncRepository
) : ViewModel() {

    val profileState: StateFlow<CloudUiState<CloudUserProfile?>> = repo.observeProfile(userId)
        .map<CloudUserProfile?, CloudUiState<CloudUserProfile?>> { CloudUiState.Success(it) }
        .catch { err -> emit(mapError(err)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    val cloudProjectsState: StateFlow<CloudUiState<List<CloudProjectRecord>>> = repo.observeCloudProjects(userId)
        .map<List<CloudProjectRecord>, CloudUiState<List<CloudProjectRecord>>> { CloudUiState.Success(it) }
        .catch { err -> emit(mapError(err)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    val cloudExportsState: StateFlow<CloudUiState<List<CloudExportLog>>> = repo.observeCloudExports(userId)
        .map<List<CloudExportLog>, CloudUiState<List<CloudExportLog>>> { CloudUiState.Success(it) }
        .catch { err -> emit(mapError(err)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    val sharedTemplatesState: StateFlow<CloudUiState<List<CloudSharedTemplate>>> = repo.observePublicTemplates()
        .map<List<CloudSharedTemplate>, CloudUiState<List<CloudSharedTemplate>>> { CloudUiState.Success(it) }
        .catch { err -> emit(mapError(err)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        val user = Firebase.auth.currentUser
        if (user != null) {
            viewModelScope.launch {
                repo.ensureUserProfile(
                    displayName = user.displayName ?: "Midad Creator",
                    email = user.email,
                    photoUrl = user.photoUrl?.toString()
                )
            }
        }
    }

    fun backupProject(project: MidadProject, collaboratorUid: String? = null) {
        viewModelScope.launch {
            val collabs = listOfNotNull(collaboratorUid?.trim()?.takeIf { it.isNotBlank() })
            val res = repo.backupProject(project, collabs)
            _actionMessage.value = if (res.isSuccess) {
                "تمت مزامنة المشروع سحابياً: ${project.title}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "فشلت المزامنة السحابية"
            }
        }
    }

    fun deleteCloudProject(projectId: String) {
        viewModelScope.launch {
            val res = repo.deleteCloudProject(projectId)
            _actionMessage.value = if (res.isSuccess) "تم حذف النسخة السحابية" else "تعذر الحذف السحابي"
        }
    }

    fun publishTemplateToCommunity(
        title: String,
        category: String,
        description: String,
        aspectRatio: String,
        payloadJson: String
    ) {
        val author = Firebase.auth.currentUser?.displayName ?: "Midad Creator"
        viewModelScope.launch {
            val res = repo.publishTemplate(title, category, description, aspectRatio, payloadJson, author)
            _actionMessage.value = if (res.isSuccess) {
                "تم نشر القالب في مكتبة المجتمع بنجاح"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر نشر القالب"
            }
        }
    }

    fun recordTemplateDownload(templateId: String) {
        viewModelScope.launch { repo.incrementTemplateDownload(templateId) }
    }

    fun deleteCloudAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val res = repo.deleteAccountCloudData()
            if (res.isSuccess) {
                _actionMessage.value = "تم حذف بيانات الحساب السحابية بنجاح"
                onDeleted()
            } else {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "تعذر حذف الحساب (قد يلزم إعادة تسجيل الدخول)"
            }
        }
    }

    fun clearMessage() { _actionMessage.value = null }

    private fun mapError(err: Throwable): CloudUiState.Error {
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        val msg = fsErr?.localizedMessage ?: err.localizedMessage ?: "تعذر الاتصال بالسحابة"
        return CloudUiState.Error(msg)
    }
}
