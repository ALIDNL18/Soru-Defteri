package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ExamType
import com.example.data.QuestionRepository
import com.example.data.RepeatAlgorithm
import com.example.data.RepeatLevel
import com.example.data.SubjectKey
import com.example.data.WrongQuestionEntity
import com.example.sync.DriveApiException
import com.example.sync.DriveSyncManager
import com.example.sync.DriveSyncPrefs
import com.example.ui.components.DriveSyncUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SubjectStats(
    val total: Int = 0,
    val solved: Int = 0,
    val pending: Int = 0,
    val favorites: Int = 0,
    val latestPhotoPath: String? = null
)

data class HomeUiState(
    val allQuestions: List<WrongQuestionEntity> = emptyList(),
    val totalCount: Int = 0,
    val solvedCount: Int = 0,
    val pendingCount: Int = 0,
    val tytCount: Int = 0,
    val tytPendingCount: Int = 0,
    val aytCount: Int = 0,
    val aytPendingCount: Int = 0,
    val recentQuestions: List<WrongQuestionEntity> = emptyList(),
    val subjectStats: Map<Pair<ExamType, SubjectKey>, SubjectStats> = emptyMap(),
    val topFocusSubject: Triple<ExamType, SubjectKey, Int>? = null
)

class QuestionViewModel(
    val repository: QuestionRepository,
    private val driveSyncManager: DriveSyncManager? = null,
    private val driveSyncPrefs: DriveSyncPrefs? = null
) : ViewModel() {

    private val _syncState = MutableStateFlow(
        driveSyncPrefs?.read()?.let {
            DriveSyncUiState(
                isConnected = it.isConnected,
                lastSyncAt = it.lastSyncAt,
                lastSummary = it.lastSummary
            )
        } ?: DriveSyncUiState()
    )
    val syncState: StateFlow<DriveSyncUiState> = _syncState.asStateFlow()

    val homeState: StateFlow<HomeUiState> = repository.allQuestions
        .map { list -> buildHomeState(list) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HomeUiState()
        )

    fun performDriveSync(accessToken: String) {
        val manager = driveSyncManager ?: return
        if (_syncState.value.isSyncing) return
        _syncState.update {
            it.copy(
                isSyncing = true,
                progressMessage = "Bağlantı kuruluyor…",
                errorMessage = null
            )
        }
        viewModelScope.launch {
            runCatching {
                manager.syncWithAccessToken(accessToken) { status ->
                    _syncState.update { it.copy(progressMessage = status) }
                }
            }.onSuccess { report ->
                _syncState.update {
                    it.copy(
                        isConnected = true,
                        isSyncing = false,
                        progressMessage = "",
                        lastSyncAt = report.syncedAt,
                        lastSummary = report.toSummaryText(),
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                val friendlyMessage = when (error) {
                    is DriveApiException -> when (error.code) {
                        401 -> "Google oturum izninin süresi doldu. Lütfen tekrar bağlan."
                        403 -> "Google Drive erişimi reddedildi. Google Cloud projesinde Drive API'nin etkin olduğunu ve test kullanıcısı eklendiğini kontrol et."
                        else -> error.message ?: "Google Drive hatası oluştu."
                    }
                    else -> "Senkronizasyon başarısız: ${error.localizedMessage ?: "İnternet bağlantını kontrol et."}"
                }
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        progressMessage = "",
                        errorMessage = friendlyMessage
                    )
                }
            }
        }
    }

    fun setSyncError(message: String) {
        _syncState.update {
            it.copy(
                isSyncing = false,
                progressMessage = "",
                errorMessage = message
            )
        }
    }

    fun clearSyncError() {
        _syncState.update { it.copy(errorMessage = null) }
    }

    fun disconnectDrive() {
        driveSyncPrefs?.disconnect()
        _syncState.value = DriveSyncUiState()
    }

    fun observeSubjectQuestions(examType: ExamType, subject: SubjectKey): Flow<List<WrongQuestionEntity>> =
        repository.observeBySubject(examType, subject)

    fun observeTopicsForSubject(examType: ExamType, subject: SubjectKey): Flow<List<String>> =
        repository.observeTopicsForSubject(examType, subject)

    fun observeQuestionById(id: Long): Flow<WrongQuestionEntity?> =
        repository.observeById(id)

    suspend fun getQuestionById(id: Long): WrongQuestionEntity? =
        repository.getById(id)

    fun addQuestion(
        examType: ExamType,
        subject: SubjectKey,
        photoUri: Uri,
        rotationDegrees: Int,
        topic: String,
        errorReason: String,
        difficulty: String,
        note: String,
        isSolved: Boolean,
        repeatLevel: RepeatLevel = RepeatLevel.MEDIUM,
        onSuccess: (Long) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                repository.addQuestion(
                    examType = examType,
                    subject = subject,
                    sourceUri = photoUri,
                    rotationDegrees = rotationDegrees,
                    topic = topic,
                    errorReason = errorReason,
                    difficulty = difficulty,
                    note = note,
                    isSolved = isSolved,
                    repeatLevel = repeatLevel
                )
            }.onSuccess(onSuccess).onFailure(onError)
        }
    }

    fun updateQuestion(
        existing: WrongQuestionEntity,
        examType: ExamType,
        subject: SubjectKey,
        newPhotoUri: Uri?,
        extraRotationDegrees: Int,
        topic: String,
        errorReason: String,
        difficulty: String,
        note: String,
        isSolved: Boolean,
        repeatLevel: RepeatLevel = RepeatLevel.fromId(existing.repeatLevel),
        onSuccess: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                repository.updateQuestion(
                    existing = existing,
                    examType = examType,
                    subject = subject,
                    newPhotoUri = newPhotoUri,
                    extraRotationDegrees = extraRotationDegrees,
                    topic = topic,
                    errorReason = errorReason,
                    difficulty = difficulty,
                    note = note,
                    isSolved = isSolved,
                    repeatLevel = repeatLevel
                )
            }.onSuccess { onSuccess() }.onFailure(onError)
        }
    }

    fun toggleSolved(question: WrongQuestionEntity) {
        viewModelScope.launch {
            repository.setSolved(question.id, !question.isSolved)
        }
    }

    fun toggleFavorite(question: WrongQuestionEntity) {
        viewModelScope.launch {
            repository.setFavorite(question.id, !question.isFavorite)
        }
    }

    fun rotatePhoto(question: WrongQuestionEntity) {
        viewModelScope.launch {
            repository.rotateExistingPhoto(question)
        }
    }

    fun deleteQuestion(question: WrongQuestionEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteQuestion(question)
            onDeleted()
        }
    }

    private fun buildHomeState(list: List<WrongQuestionEntity>): HomeUiState {
        val now = System.currentTimeMillis()
        val grouped = list.groupBy { ExamType.fromId(it.examType) to SubjectKey.fromId(it.subjectId) }
        val statsMap = grouped.mapValues { (_, items) ->
            val solved = items.count { it.isSolved }
            val due = items.count { RepeatAlgorithm.isDueToday(it, now) }
            SubjectStats(
                total = items.size,
                solved = solved,
                pending = due,
                favorites = items.count { it.isFavorite },
                latestPhotoPath = items.maxByOrNull { it.createdAt }?.photoPath
            )
        }

        val tytItems = list.filter { ExamType.fromId(it.examType) == ExamType.TYT }
        val aytItems = list.filter { ExamType.fromId(it.examType) == ExamType.AYT }
        val solvedTotal = list.count { it.isSolved }
        val dueTodayTotal = list.count { RepeatAlgorithm.isDueToday(it, now) }

        val topFocus = statsMap.entries
            .filter { it.value.pending > 0 }
            .maxByOrNull { it.value.pending }
            ?.let { Triple(it.key.first, it.key.second, it.value.pending) }

        return HomeUiState(
            allQuestions = list,
            totalCount = list.size,
            solvedCount = solvedTotal,
            pendingCount = dueTodayTotal,
            tytCount = tytItems.size,
            tytPendingCount = tytItems.count { RepeatAlgorithm.isDueToday(it, now) },
            aytCount = aytItems.size,
            aytPendingCount = aytItems.count { RepeatAlgorithm.isDueToday(it, now) },
            recentQuestions = list.take(10),
            subjectStats = statsMap,
            topFocusSubject = topFocus
        )
    }

    companion object {
        fun factory(
            repository: QuestionRepository,
            driveSyncManager: DriveSyncManager? = null,
            driveSyncPrefs: DriveSyncPrefs? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return QuestionViewModel(repository, driveSyncManager, driveSyncPrefs) as T
                }
            }
    }
}
