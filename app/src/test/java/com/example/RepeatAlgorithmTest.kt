package com.example

import com.example.data.ExamType
import com.example.data.MILLIS_PER_DAY
import com.example.data.RepeatAlgorithm
import com.example.data.RepeatLevel
import com.example.data.ReviewResult
import com.example.data.SubjectKey
import com.example.data.WrongQuestionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatAlgorithmTest {

    private fun sampleQuestion(
        id: Long = 1L,
        examType: String = ExamType.AYT.id,
        subjectId: String = SubjectKey.MATEMATIK.id,
        topic: String = "Türev",
        repeatLevel: String = RepeatLevel.MEDIUM.id,
        repeatStep: Int = 0,
        nextReviewAt: Long = 1_000L,
        wrongCount: Int = 0,
        lastResult: String = ReviewResult.NONE.id,
        isSolved: Boolean = false
    ) = WrongQuestionEntity(
        id = id,
        examType = examType,
        subjectId = subjectId,
        photoPath = "/tmp/q$id.jpg",
        topic = topic,
        repeatLevel = repeatLevel,
        repeatStep = repeatStep,
        nextReviewAt = nextReviewAt,
        wrongCount = wrongCount,
        lastResult = lastResult,
        isSolved = isSolved
    )

    @Test
    fun correctReviewAdvancesLadderAndEventuallyLearns() {
        val now = 1_700_000_000_000L
        var q = sampleQuestion(repeatLevel = RepeatLevel.EASY.id, repeatStep = 0)
        // EASY intervals: [7, 14, 30]
        q = RepeatAlgorithm.applyCorrectReview(q, now)
        assertEquals(1, q.repeatStep)
        assertEquals(now + 14 * MILLIS_PER_DAY, q.nextReviewAt)
        assertFalse(q.isSolved)

        q = RepeatAlgorithm.applyCorrectReview(q, now)
        assertEquals(2, q.repeatStep)
        assertEquals(now + 30 * MILLIS_PER_DAY, q.nextReviewAt)
        assertFalse(q.isSolved)

        q = RepeatAlgorithm.applyCorrectReview(q, now)
        assertTrue(q.isSolved)
        assertEquals(3, q.correctStreak)
        assertEquals(ReviewResult.CORRECT.id, q.lastResult)
    }

    @Test
    fun wrongReviewResetsStepPreservesLevelAndSchedulesTomorrow() {
        val now = 1_700_000_000_000L
        val q = sampleQuestion(
            repeatLevel = RepeatLevel.CRITICAL.id,
            repeatStep = 3,
            wrongCount = 1,
            isSolved = true
        )
        val updated = RepeatAlgorithm.applyWrongReview(q, now)
        assertEquals(RepeatLevel.CRITICAL.id, updated.repeatLevel)
        assertEquals(0, updated.repeatStep)
        assertEquals(2, updated.wrongCount)
        assertEquals(0, updated.correctStreak)
        assertFalse(updated.isSolved)
        assertEquals(now + MILLIS_PER_DAY, updated.nextReviewAt)
        assertEquals(ReviewResult.WRONG.id, updated.lastResult)
    }

    @Test
    fun reinforcementScorePrioritizesTopicMatchCriticalWrongAndOverdue() {
        val now = 1_700_000_000_000L
        val strongCandidate = sampleQuestion(
            id = 1,
            topic = "Türev",
            repeatLevel = RepeatLevel.CRITICAL.id,
            wrongCount = 3,
            lastResult = ReviewResult.WRONG.id,
            nextReviewAt = now - 5 * MILLIS_PER_DAY
        )
        val weakCandidate = sampleQuestion(
            id = 2,
            topic = "Limit",
            repeatLevel = RepeatLevel.EASY.id,
            wrongCount = 0,
            lastResult = ReviewResult.CORRECT.id,
            nextReviewAt = now + 10 * MILLIS_PER_DAY,
            isSolved = true
        )
        val s1 = RepeatAlgorithm.computeReinforcementScore(
            strongCandidate,
            targetExamType = ExamType.AYT,
            targetSubject = SubjectKey.MATEMATIK,
            targetTopic = "türev",
            nowMillis = now
        )
        val s2 = RepeatAlgorithm.computeReinforcementScore(
            weakCandidate,
            targetExamType = ExamType.AYT,
            targetSubject = SubjectKey.MATEMATIK,
            targetTopic = "türev",
            nowMillis = now
        )
        assertTrue(s1 > s2)
    }

    @Test
    fun weakTopicSuggestionPrefersWrongHistory() {
        val now = 1_700_000_000_000L
        val questions = listOf(
            sampleQuestion(id = 1, topic = "Optik", subjectId = SubjectKey.FIZIK.id, lastResult = ReviewResult.NONE.id),
            sampleQuestion(id = 2, topic = "Türev", subjectId = SubjectKey.MATEMATIK.id, wrongCount = 2, lastResult = ReviewResult.WRONG.id)
        )
        val suggestion = RepeatAlgorithm.findTopWeakSuggestion(questions, now)
        assertNotNull(suggestion)
        assertEquals("Türev", suggestion!!.topic)
    }
}
