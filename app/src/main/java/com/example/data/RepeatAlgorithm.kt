package com.example.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.min

const val MILLIS_PER_DAY: Long = 86_400_000L

enum class RepeatLevel(
    val id: String,
    val label: String,
    val subtitle: String,
    val intervalsDays: List<Int>
) {
    CRITICAL(
        id = "CRITICAL",
        label = "Kritik",
        subtitle = "Zor / Sıfırdan",
        intervalsDays = listOf(1, 2, 4, 7, 14, 30)
    ),
    MEDIUM(
        id = "MEDIUM",
        label = "Orta",
        subtitle = "Takıldım",
        intervalsDays = listOf(3, 7, 14, 30)
    ),
    EASY(
        id = "EASY",
        label = "Kolay",
        subtitle = "Dikkat Hatası",
        intervalsDays = listOf(7, 14, 30)
    );

    val initialDays: Int get() = intervalsDays.first()

    companion object {
        fun fromId(id: String?): RepeatLevel =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ReviewResult(val id: String, val label: String) {
    NONE("NONE", "İşaretlenmedi"),
    CORRECT("CORRECT", "Doğru"),
    WRONG("WRONG", "Yanlış");

    companion object {
        fun fromId(id: String?): ReviewResult =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NONE
    }
}

data class WeakTopicSuggestion(
    val examType: ExamType,
    val subject: SubjectKey,
    val topic: String,
    val questionCount: Int,
    val wrongQuestionCount: Int,
    val averagePriority: Double
) {
    val displayTitle: String
        get() = if (topic.isNotBlank()) {
            "${examType.shortLabel} ${subject.displayName} • $topic"
        } else {
            "${examType.shortLabel} ${subject.displayName}"
        }
}

object RepeatAlgorithm {

    fun endOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun isDueToday(
        question: WrongQuestionEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = !question.isSolved && question.nextReviewAt <= endOfTodayMillis(nowMillis)

    fun initialNextReviewAt(
        level: RepeatLevel,
        nowMillis: Long = System.currentTimeMillis()
    ): Long = nowMillis + level.initialDays * MILLIS_PER_DAY

    fun applyCorrectReview(
        question: WrongQuestionEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): WrongQuestionEntity {
        val level = RepeatLevel.fromId(question.repeatLevel)
        val intervals = level.intervalsDays
        val newStreak = question.correctStreak + 1
        return if (question.repeatStep < intervals.lastIndex) {
            val nextStep = question.repeatStep + 1
            val nextReview = nowMillis + intervals[nextStep] * MILLIS_PER_DAY
            question.copy(
                repeatStep = nextStep,
                nextReviewAt = nextReview,
                lastReviewedAt = nowMillis,
                correctStreak = newStreak,
                lastResult = ReviewResult.CORRECT.id,
                isSolved = false,
                updatedAt = nowMillis
            )
        } else {
            question.copy(
                repeatStep = intervals.lastIndex,
                lastReviewedAt = nowMillis,
                correctStreak = newStreak,
                lastResult = ReviewResult.CORRECT.id,
                isSolved = true,
                updatedAt = nowMillis
            )
        }
    }

    fun applyWrongReview(
        question: WrongQuestionEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): WrongQuestionEntity {
        return question.copy(
            repeatStep = 0,
            nextReviewAt = nowMillis + MILLIS_PER_DAY,
            lastReviewedAt = nowMillis,
            wrongCount = question.wrongCount + 1,
            correctStreak = 0,
            lastResult = ReviewResult.WRONG.id,
            isSolved = false,
            updatedAt = nowMillis
        )
    }

    fun applyLevelChange(
        question: WrongQuestionEntity,
        newLevel: RepeatLevel,
        resetSchedule: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): WrongQuestionEntity {
        val nextReview = if (resetSchedule && !question.isSolved) {
            initialNextReviewAt(newLevel, nowMillis)
        } else {
            question.nextReviewAt
        }
        return question.copy(
            repeatLevel = newLevel.id,
            repeatStep = if (resetSchedule) 0 else question.repeatStep.coerceAtMost(newLevel.intervalsDays.lastIndex),
            nextReviewAt = nextReview,
            updatedAt = nowMillis
        )
    }

    fun normalizeTopic(raw: String): String =
        raw.trim().lowercase(Locale("tr", "TR"))

    /**
     * Computes reinforcement priority score used for both daily priority queue and Takviye PDF tests.
     */
    fun computeReinforcementScore(
        question: WrongQuestionEntity,
        targetExamType: ExamType? = null,
        targetSubject: SubjectKey? = null,
        targetTopic: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        var score = 0
        val normalizedTargetTopic = targetTopic?.let { normalizeTopic(it) }.orEmpty()
        val normalizedQuestionTopic = normalizeTopic(question.topic)

        val examMatches = targetExamType != null && ExamType.fromId(question.examType) == targetExamType
        val subjectMatches = targetSubject != null && SubjectKey.fromId(question.subjectId) == targetSubject

        if (normalizedTargetTopic.isNotBlank() &&
            normalizedQuestionTopic == normalizedTargetTopic &&
            (targetExamType == null || examMatches) &&
            (targetSubject == null || subjectMatches)
        ) {
            score += 50
        } else if (targetExamType != null && targetSubject != null && examMatches && subjectMatches) {
            score += 20
        } else if (targetExamType != null && targetSubject == null && examMatches) {
            score += 10
        } else if (targetExamType == null && targetSubject != null && subjectMatches) {
            score += 15
        }

        score += when (RepeatLevel.fromId(question.repeatLevel)) {
            RepeatLevel.CRITICAL -> 40
            RepeatLevel.MEDIUM -> 25
            RepeatLevel.EASY -> 10
        }

        score += min(question.wrongCount.coerceAtLeast(0), 5) * 15

        if (ReviewResult.fromId(question.lastResult) == ReviewResult.WRONG) {
            score += 30
        }

        if (question.nextReviewAt <= nowMillis) {
            val overdueDays = ((nowMillis - question.nextReviewAt).coerceAtLeast(0L) / MILLIS_PER_DAY).toInt()
            score += 25 + min(overdueDays, 10) * 2
        }

        if (question.isSolved) {
            score -= 60
        }

        return score
    }

    /**
     * Finds the weakest topic (or Exam+Subject when topic is blank) to suggest a quick reinforcement test.
     */
    fun findTopWeakSuggestion(
        questions: List<WrongQuestionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): WeakTopicSuggestion? {
        if (questions.isEmpty()) return null
        val candidates = questions.filter { !it.isDeleted }
        if (candidates.isEmpty()) return null

        val grouped = candidates.groupBy { q ->
            val topicNorm = normalizeTopic(q.topic)
            Triple(q.examType, q.subjectId, topicNorm)
        }

        val scoredGroups = grouped.map { (key, items) ->
            val (examId, subjectId, topicNorm) = key
            val displayTopic = if (topicNorm.isBlank()) "" else items.first().topic.trim()
            val wrongItems = items.count {
                ReviewResult.fromId(it.lastResult) == ReviewResult.WRONG || it.wrongCount > 0
            }
            val avgScore = items.map { computeReinforcementScore(it, nowMillis = nowMillis) }.average()
            val boostForRecentWrong = if (items.any { ReviewResult.fromId(it.lastResult) == ReviewResult.WRONG }) 18.0 else 0.0
            val boostForVolume = min(items.size, 6) * 2.5
            WeakTopicSuggestion(
                examType = ExamType.fromId(examId),
                subject = SubjectKey.fromId(subjectId),
                topic = displayTopic,
                questionCount = items.size,
                wrongQuestionCount = wrongItems,
                averagePriority = avgScore + boostForRecentWrong + boostForVolume
            )
        }

        return scoredGroups
            .sortedWith(
                compareByDescending<WeakTopicSuggestion> { it.wrongQuestionCount > 0 }
                    .thenByDescending { it.averagePriority }
                    .thenByDescending { it.questionCount }
            )
            .firstOrNull()
    }

    fun daysUntilLabel(
        nextReviewAt: Long,
        isSolved: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (isSolved) return "Öğrenildi"
        val endOfToday = endOfTodayMillis(nowMillis)
        if (nextReviewAt <= endOfToday) return "Bugün"
        val diffDays = ((nextReviewAt - nowMillis + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).coerceAtLeast(1)
        return "$diffDays gün sonra"
    }
}
