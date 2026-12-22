package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ExamType
import com.example.data.PdfTestDao
import com.example.data.PdfTestWithItems
import com.example.data.QuestionRepository
import com.example.data.RepeatAlgorithm
import com.example.data.RepeatLevel
import com.example.data.ReviewResult
import com.example.data.SubjectKey
import com.example.data.WeakTopicSuggestion
import com.example.data.WrongQuestionEntity
import com.example.pdf.PdfTestGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LastUndoAction(
    val previousSnapshot: WrongQuestionEntity,
    val wasCorrect: Boolean,
    val message: String,
    val offerUpgradeToCritical: Boolean
)

data class GeneratedPdfUiState(
    val sessionId: Long,
    val title: String,
    val shareUri: Uri,
    val totalIncluded: Int,
    val skippedCount: Int
)

data class PdfBuilderUiState(
    val selectedExam: ExamType? = null,
    val selectedSubject: SubjectKey? = null,
    val selectedTopic: String = "",
    val selectedLevels: Set<RepeatLevel> = RepeatLevel.entries.toSet(),
    val targetCount: Int = 10,
    val customTitle: String = "",
    val isGenerating: Boolean = false,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val errorMessage: String? = null,
    val lastGenerated: GeneratedPdfUiState? = null
)

data class ReviewUiState(
    val allQuestions: List<WrongQuestionEntity> = emptyList(),
    val dueQueue: List<WrongQuestionEntity> = emptyList(),
    val priorityAllQueue: List<WrongQuestionEntity> = emptyList(),
    val isPriorityAllMode: Boolean = false,
    val reviewedCountInSession: Int = 0,
    val activeUndo: LastUndoAction? = null,
    val weakSuggestion: WeakTopicSuggestion? = null,
    val pdfBuilder: PdfBuilderUiState = PdfBuilderUiState(),
    val pdfCandidates: List<WrongQuestionEntity> = emptyList(),
    val availableTopicsForFilter: List<String> = emptyList(),
    val recentSessions: List<PdfTestWithItems> = emptyList(),
    val lastEvaluationMessage: String? = null
) {
    val activeQueue: List<WrongQuestionEntity>
        get() = if (isPriorityAllMode) priorityAllQueue else dueQueue

    val currentCard: WrongQuestionEntity?
        get() = activeQueue.firstOrNull()
}

class ReviewViewModel(
    private val repository: QuestionRepository,
    private val pdfTestDao: PdfTestDao
) : ViewModel() {

    private val _isPriorityAllMode = MutableStateFlow(false)
    private val _sessionReviewedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _activeUndo = MutableStateFlow<LastUndoAction?>(null)
    private val _pdfBuilder = MutableStateFlow(PdfBuilderUiState())
    private val _lastEvaluationMessage = MutableStateFlow<String?>(null)

    private val sessionsFlow: Flow<List<PdfTestWithItems>> = pdfTestDao.observeSessionsWithItems()

    val uiState: StateFlow<ReviewUiState> = combine(
        repository.allQuestions,
        sessionsFlow,
        _isPriorityAllMode,
        _sessionReviewedIds,
        combine(_activeUndo, _pdfBuilder, _lastEvaluationMessage) { undo, builder, evalMsg ->
            Triple(undo, builder, evalMsg)
        }
    ) { questions, sessions, priorityMode, sessionReviewedIds, (undo, builder, evalMsg) ->
        val now = System.currentTimeMillis()
        val dueSorted = questions
            .filter { RepeatAlgorithm.isDueToday(it, now) }
            .sortedByDescending { RepeatAlgorithm.computeReinforcementScore(it, nowMillis = now) }

        val priorityAllSorted = questions
            .filter { it.id !in sessionReviewedIds }
            .sortedByDescending { RepeatAlgorithm.computeReinforcementScore(it, nowMillis = now) }

        val availableTopics = questions
            .filter { q ->
                (builder.selectedExam == null || ExamType.fromId(q.examType) == builder.selectedExam) &&
                    (builder.selectedSubject == null || SubjectKey.fromId(q.subjectId) == builder.selectedSubject) &&
                    q.topic.isNotBlank()
            }
            .map { it.topic.trim() }
            .distinctBy { RepeatAlgorithm.normalizeTopic(it) }
            .sorted()

        val filteredForPdf = questions
            .filter { q ->
                val examOk = builder.selectedExam == null || ExamType.fromId(q.examType) == builder.selectedExam
                val subjOk = builder.selectedSubject == null || SubjectKey.fromId(q.subjectId) == builder.selectedSubject
                val levelOk = builder.selectedLevels.isEmpty() || RepeatLevel.fromId(q.repeatLevel) in builder.selectedLevels
                val topicOk = builder.selectedTopic.isBlank() ||
                    RepeatAlgorithm.normalizeTopic(q.topic) == RepeatAlgorithm.normalizeTopic(builder.selectedTopic)
                examOk && subjOk && levelOk && topicOk
            }
            .sortedByDescending {
                RepeatAlgorithm.computeReinforcementScore(
                    question = it,
                    targetExamType = builder.selectedExam,
                    targetSubject = builder.selectedSubject,
                    targetTopic = builder.selectedTopic.takeIf { t -> t.isNotBlank() },
                    nowMillis = now
                )
            }
            .take(builder.targetCount.coerceIn(1, 50))

        ReviewUiState(
            allQuestions = questions,
            dueQueue = dueSorted,
            priorityAllQueue = priorityAllSorted,
            isPriorityAllMode = priorityMode,
            reviewedCountInSession = sessionReviewedIds.size,
            activeUndo = undo,
            weakSuggestion = RepeatAlgorithm.findTopWeakSuggestion(questions, now),
            pdfBuilder = builder,
            pdfCandidates = filteredForPdf,
            availableTopicsForFilter = availableTopics,
            recentSessions = sessions.take(8),
            lastEvaluationMessage = evalMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReviewUiState()
    )

    fun startPriorityAllMode() {
        _sessionReviewedIds.value = emptySet()
        _isPriorityAllMode.value = true
    }

    fun exitPriorityAllMode() {
        _isPriorityAllMode.value = false
        _sessionReviewedIds.value = emptySet()
    }

    fun markAnswer(question: WrongQuestionEntity, isCorrect: Boolean) {
        viewModelScope.launch {
            val previous = question
            val updated = repository.recordReviewResult(question, isCorrect)
            if (_isPriorityAllMode.value) {
                _sessionReviewedIds.update { it + question.id }
            }
            val nextLabel = RepeatAlgorithm.daysUntilLabel(updated.nextReviewAt, updated.isSolved)
            val msg = if (isCorrect) {
                if (updated.isSolved) "Harika! Bu soru Öğrenildi olarak işaretlendi."
                else "Doğru! Sonraki tekrar: $nextLabel"
            } else {
                "Yanlış kaydedildi. Yarın tekrar karşına çıkacak."
            }
            val canUpgrade = !isCorrect && RepeatLevel.fromId(previous.repeatLevel) != RepeatLevel.CRITICAL
            _activeUndo.value = LastUndoAction(
                previousSnapshot = previous,
                wasCorrect = isCorrect,
                message = msg,
                offerUpgradeToCritical = canUpgrade
            )
        }
    }

    fun undoLastReview() {
        val undo = _activeUndo.value ?: return
        _activeUndo.value = null
        viewModelScope.launch {
            repository.restoreQuestionSnapshot(undo.previousSnapshot)
            if (_isPriorityAllMode.value) {
                _sessionReviewedIds.update { it - undo.previousSnapshot.id }
            }
        }
    }

    fun upgradeLastToCritical() {
        val undo = _activeUndo.value ?: return
        viewModelScope.launch {
            val current = repository.getById(undo.previousSnapshot.id) ?: return@launch
            repository.setRepeatLevel(current, RepeatLevel.CRITICAL, resetSchedule = true)
            _activeUndo.value = undo.copy(
                message = "Seviye 'Kritik' olarak güncellendi (yarın tekrar).",
                offerUpgradeToCritical = false
            )
        }
    }

    fun dismissUndoBanner() {
        _activeUndo.value = null
    }

    fun clearEvaluationMessage() {
        _lastEvaluationMessage.value = null
    }

    fun setPdfExam(examType: ExamType?) {
        _pdfBuilder.update { current ->
            val validSubj = current.selectedSubject?.takeIf { s ->
                examType == null || (examType == ExamType.TYT || s != SubjectKey.TURKCE)
            }
            current.copy(
                selectedExam = examType,
                selectedSubject = validSubj,
                selectedTopic = "",
                errorMessage = null
            )
        }
    }

    fun setPdfSubject(subject: SubjectKey?) {
        _pdfBuilder.update {
            it.copy(
                selectedSubject = subject,
                selectedTopic = "",
                errorMessage = null
            )
        }
    }

    fun setPdfTopic(topic: String) {
        _pdfBuilder.update { it.copy(selectedTopic = topic, errorMessage = null) }
    }

    fun togglePdfRepeatLevel(level: RepeatLevel) {
        _pdfBuilder.update { current ->
            val next = if (level in current.selectedLevels) {
                current.selectedLevels - level
            } else {
                current.selectedLevels + level
            }
            current.copy(
                selectedLevels = if (next.isEmpty()) setOf(level) else next,
                errorMessage = null
            )
        }
    }

    fun setPdfCount(count: Int) {
        _pdfBuilder.update { it.copy(targetCount = count.coerceIn(1, 50), errorMessage = null) }
    }

    fun setPdfTitle(title: String) {
        _pdfBuilder.update { it.copy(customTitle = title, errorMessage = null) }
    }

    fun applyWeakSuggestion(suggestion: WeakTopicSuggestion) {
        _pdfBuilder.update {
            it.copy(
                selectedExam = suggestion.examType,
                selectedSubject = suggestion.subject,
                selectedTopic = suggestion.topic,
                selectedLevels = RepeatLevel.entries.toSet(),
                targetCount = suggestion.questionCount.coerceIn(5, 20),
                customTitle = "${suggestion.displayTitle} Takviye Testi",
                errorMessage = null
            )
        }
    }

    fun generatePdf(context: Context, onSessionCreated: (Long) -> Unit = {}) {
        val state = uiState.value
        val candidates = state.pdfCandidates
        if (candidates.isEmpty()) {
            _pdfBuilder.update { it.copy(errorMessage = "Seçili filtrelere uygun soru bulunamadı.") }
            return
        }
        if (state.pdfBuilder.isGenerating) return

        val title = state.pdfBuilder.customTitle.trim().ifBlank {
            val examPart = state.pdfBuilder.selectedExam?.shortLabel ?: "YKS"
            val subjPart = state.pdfBuilder.selectedSubject?.displayName ?: "Karma"
            val topicPart = state.pdfBuilder.selectedTopic.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
            "$examPart $subjPart$topicPart Takviye Testi"
        }

        _pdfBuilder.update {
            it.copy(
                isGenerating = true,
                progressCurrent = 0,
                progressTotal = candidates.size,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            runCatching {
                val result = PdfTestGenerator.generateNumberedPdf(
                    context = context.applicationContext,
                    title = title,
                    questions = candidates,
                    onProgress = { current, total ->
                        _pdfBuilder.update {
                            it.copy(progressCurrent = current, progressTotal = total)
                        }
                    }
                )
                val sessionId = pdfTestDao.saveSessionWithItems(
                    title = title,
                    pdfPath = result.pdfFile.absolutePath,
                    orderedQuestionIds = result.orderedQuestionIds,
                    skippedCount = result.skippedCount
                )
                sessionId to result
            }.onSuccess { (sessionId, result) ->
                _pdfBuilder.update {
                    it.copy(
                        isGenerating = false,
                        progressCurrent = result.totalRequested,
                        progressTotal = result.totalRequested,
                        errorMessage = null,
                        lastGenerated = GeneratedPdfUiState(
                            sessionId = sessionId,
                            title = title,
                            shareUri = result.shareUri,
                            totalIncluded = result.totalIncluded,
                            skippedCount = result.skippedCount
                        )
                    )
                }
                onSessionCreated(sessionId)
            }.onFailure { error ->
                val detail = "${error.javaClass.simpleName}: ${error.message ?: "Bilinmeyen hata"}"
                _pdfBuilder.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "PDF oluşturulamadı ($detail)"
                    )
                }
            }
        }
    }

    fun observeSessionWithItems(sessionId: Long): Flow<PdfTestWithItems?> =
        pdfTestDao.observeSessionWithItems(sessionId)

    suspend fun loadQuestionsMap(ids: List<Long>): Map<Long, WrongQuestionEntity> =
        if (ids.isEmpty()) emptyMap() else repository.dao.getByIds(ids).associateBy { it.id }

    fun savePdfEvaluation(
        sessionId: Long,
        resultsByItemId: Map<Long, ReviewResult>,
        onSuccess: (Int) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                pdfTestDao.evaluateSessionAndUpdateQuestions(
                    sessionId = sessionId,
                    resultsByItemId = resultsByItemId,
                    questionDao = repository.dao
                )
            }.onSuccess { updatedCount ->
                _lastEvaluationMessage.value = "$updatedCount soru değerlendirildi ve tekrar takvimi güncellendi."
                onSuccess(updatedCount)
            }.onFailure(onError)
        }
    }

    fun deletePdfSession(sessionId: Long) {
        viewModelScope.launch {
            pdfTestDao.deleteSessionById(sessionId)
        }
    }

    companion object {
        fun factory(
            repository: QuestionRepository,
            pdfTestDao: PdfTestDao
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReviewViewModel(repository, pdfTestDao) as T
            }
        }
    }
}
