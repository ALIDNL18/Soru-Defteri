package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExamType
import com.example.data.PdfTestWithItems
import com.example.data.RepeatAlgorithm
import com.example.data.RepeatLevel
import com.example.data.ReviewResult
import com.example.data.SubjectKey
import com.example.data.WeakTopicSuggestion
import com.example.data.WrongQuestionEntity
import com.example.data.YksCatalog
import com.example.ui.GeneratedPdfUiState
import com.example.ui.LastUndoAction
import com.example.ui.PdfBuilderUiState
import com.example.ui.ReviewUiState
import com.example.ui.components.SubjectBadgePill
import com.example.ui.components.ZoomablePhotoDialog
import com.example.ui.components.formatTurkishDate
import com.example.ui.theme.AytTeal
import com.example.ui.theme.PendingCoral
import com.example.ui.theme.SolvedGreen
import com.example.ui.theme.TytIndigo
import com.example.ui.theme.WarmAmber
import java.io.File

@Composable
fun ReviewScreen(
    state: ReviewUiState,
    onMarkAnswer: (WrongQuestionEntity, Boolean) -> Unit,
    onUndoLastReview: () -> Unit,
    onUpgradeLastToCritical: () -> Unit,
    onDismissUndo: () -> Unit,
    onClearEvaluationMessage: () -> Unit,
    onStartPriorityAllMode: () -> Unit,
    onExitPriorityAllMode: () -> Unit,
    onSetPdfExam: (ExamType?) -> Unit,
    onSetPdfSubject: (SubjectKey?) -> Unit,
    onSetPdfTopic: (String) -> Unit,
    onTogglePdfRepeatLevel: (RepeatLevel) -> Unit,
    onSetPdfCount: (Int) -> Unit,
    onSetPdfTitle: (String) -> Unit,
    onApplyWeakSuggestion: (WeakTopicSuggestion) -> Unit,
    onGeneratePdf: () -> Unit,
    onOpenEvaluateSession: (Long) -> Unit,
    onDeletePdfSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var zoomedQuestion by remember { mutableStateOf<WrongQuestionEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.nav_review),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (state.dueQueue.isNotEmpty()) {
                        "Bugün tekrar bekleyen ${state.dueQueue.size} soru var"
                    } else {
                        "Akıllı tekrar ve takviye PDF merkezi"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.dueQueue.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = PendingCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, PendingCoral.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "${state.dueQueue.size} bekliyor",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PendingCoral,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Sub-tab bar
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = TytIndigo,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = if (selectedTab == 0) TytIndigo else AytTeal
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("review_subtab_today"),
                text = {
                    Text(
                        text = stringResource(R.string.review_tab_today),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedTab == 0) TytIndigo else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("review_subtab_pdf"),
                text = {
                    Text(
                        text = stringResource(R.string.review_tab_pdf),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedTab == 1) AytTeal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }

        AnimatedVisibility(visible = state.lastEvaluationMessage != null) {
            state.lastEvaluationMessage?.let { msg ->
                Surface(
                    color = SolvedGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SolvedGreen.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = SolvedGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearEvaluationMessage) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            TodayReviewTab(
                state = state,
                onMarkAnswer = onMarkAnswer,
                onUndoLastReview = onUndoLastReview,
                onUpgradeLastToCritical = onUpgradeLastToCritical,
                onDismissUndo = onDismissUndo,
                onStartPriorityAllMode = onStartPriorityAllMode,
                onExitPriorityAllMode = onExitPriorityAllMode,
                onSwitchToPdfTab = { selectedTab = 1 },
                onZoomPhoto = { zoomedQuestion = it }
            )
        } else {
            ReinforcementPdfTab(
                builder = state.pdfBuilder,
                candidates = state.pdfCandidates,
                availableTopics = state.availableTopicsForFilter,
                weakSuggestion = state.weakSuggestion,
                recentSessions = state.recentSessions,
                onSetExam = onSetPdfExam,
                onSetSubject = onSetPdfSubject,
                onSetTopic = onSetPdfTopic,
                onToggleLevel = onTogglePdfRepeatLevel,
                onSetCount = onSetPdfCount,
                onSetTitle = onSetPdfTitle,
                onApplyWeakSuggestion = onApplyWeakSuggestion,
                onGeneratePdf = onGeneratePdf,
                onOpenEvaluateSession = onOpenEvaluateSession,
                onDeleteSession = onDeletePdfSession
            )
        }
    }

    zoomedQuestion?.let { q ->
        val exam = ExamType.fromId(q.examType).shortLabel
        val subj = SubjectKey.fromId(q.subjectId).displayName
        ZoomablePhotoDialog(
            photoPath = q.photoPath,
            title = "$exam $subj" + (if (q.topic.isNotBlank()) " • ${q.topic}" else ""),
            onDismiss = { zoomedQuestion = null }
        )
    }
}

@Composable
private fun TodayReviewTab(
    state: ReviewUiState,
    onMarkAnswer: (WrongQuestionEntity, Boolean) -> Unit,
    onUndoLastReview: () -> Unit,
    onUpgradeLastToCritical: () -> Unit,
    onDismissUndo: () -> Unit,
    onStartPriorityAllMode: () -> Unit,
    onExitPriorityAllMode: () -> Unit,
    onSwitchToPdfTab: () -> Unit,
    onZoomPhoto: (WrongQuestionEntity) -> Unit
) {
    val currentCard = state.currentCard
    var showNote by remember(currentCard?.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (state.isPriorityAllMode) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TytIndigo.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, TytIndigo.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Öncelikli tekrar modu • Kalan: ${state.activeQueue.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TytIndigo
                        )
                        TextButton(onClick = onExitPriorityAllMode) {
                            Text("Çık", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        state.activeUndo?.let { undo ->
            item {
                UndoBannerCard(
                    undo = undo,
                    onUndo = onUndoLastReview,
                    onUpgradeToCritical = onUpgradeLastToCritical,
                    onDismiss = onDismissUndo
                )
            }
        }

        if (currentCard == null) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(SolvedGreen.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SolvedGreen,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.review_empty_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.review_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (state.allQuestions.isNotEmpty() && !state.isPriorityAllMode) {
                            Button(
                                onClick = onStartPriorityAllMode,
                                colors = ButtonDefaults.buttonColors(containerColor = TytIndigo),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_priority_review_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.review_start_priority))
                            }
                        } else if (state.isPriorityAllMode) {
                            Button(
                                onClick = onExitPriorityAllMode,
                                colors = ButtonDefaults.buttonColors(containerColor = TytIndigo),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("Tekrar Modundan Çık")
                            }
                        }
                        OutlinedButton(
                            onClick = onSwitchToPdfTab,
                            border = BorderStroke(1.dp, AytTeal.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AytTeal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("go_to_pdf_tab_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.review_go_pdf))
                        }
                    }
                }
            }
        } else {
            item(key = "review_card_${currentCard.id}") {
                val exam = ExamType.fromId(currentCard.examType)
                val subject = SubjectKey.fromId(currentCard.subjectId)
                val repeatLevel = RepeatLevel.fromId(currentCard.repeatLevel)
                val levelColor = when (repeatLevel) {
                    RepeatLevel.CRITICAL -> PendingCoral
                    RepeatLevel.MEDIUM -> WarmAmber
                    RepeatLevel.EASY -> SolvedGreen
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SubjectBadgePill(examType = exam, subject = subject)
                            Text(
                                text = "Sıra: 1 / ${state.activeQueue.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = levelColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = repeatLevel.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = levelColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (currentCard.topic.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = currentCard.topic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (currentCard.wrongCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = PendingCoral.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = "${currentCard.wrongCount}× yanlış",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = PendingCoral,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Zoomable question photo preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF13171F))
                                .clickable { onZoomPhoto(currentCard) }
                                .testTag("review_card_photo")
                        ) {
                            AsyncImage(
                                model = File(currentCard.photoPath),
                                contentDescription = stringResource(R.string.cd_question_photo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Büyüt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Collapsible note
                        if (currentCard.note.isNotBlank() || currentCard.errorReason.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showNote = !showNote }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (showNote) {
                                                stringResource(R.string.review_hide_note)
                                            } else {
                                                stringResource(R.string.review_show_note)
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = if (showNote) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    AnimatedVisibility(visible = showNote) {
                                        Column(
                                            modifier = Modifier.padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (currentCard.errorReason.isNotBlank()) {
                                                Text(
                                                    text = "Hata nedeni: ${currentCard.errorReason}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PendingCoral
                                                )
                                            }
                                            if (currentCard.note.isNotBlank()) {
                                                Text(
                                                    text = currentCard.note,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Answer buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onMarkAnswer(currentCard, false) },
                                colors = ButtonDefaults.buttonColors(containerColor = PendingCoral),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("review_wrong_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.review_btn_wrong),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Button(
                                onClick = { onMarkAnswer(currentCard, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = SolvedGreen),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("review_correct_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.review_btn_correct),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UndoBannerCard(
    undo: LastUndoAction,
    onUndo: () -> Unit,
    onUpgradeToCritical: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = if (undo.wasCorrect) SolvedGreen else PendingCoral
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = undo.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onUndo,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("review_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.review_undo), style = MaterialTheme.typography.labelMedium)
                }
                if (undo.offerUpgradeToCritical) {
                    Button(
                        onClick = onUpgradeToCritical,
                        colors = ButtonDefaults.buttonColors(containerColor = PendingCoral),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("upgrade_to_critical_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Seviyeyi Kritik yap", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReinforcementPdfTab(
    builder: PdfBuilderUiState,
    candidates: List<WrongQuestionEntity>,
    availableTopics: List<String>,
    weakSuggestion: WeakTopicSuggestion?,
    recentSessions: List<PdfTestWithItems>,
    onSetExam: (ExamType?) -> Unit,
    onSetSubject: (SubjectKey?) -> Unit,
    onSetTopic: (String) -> Unit,
    onToggleLevel: (RepeatLevel) -> Unit,
    onSetCount: (Int) -> Unit,
    onSetTitle: (String) -> Unit,
    onApplyWeakSuggestion: (WeakTopicSuggestion) -> Unit,
    onGeneratePdf: () -> Unit,
    onOpenEvaluateSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    val context = LocalContext.current
    var customCountInput by remember(builder.targetCount) {
        mutableStateOf(builder.targetCount.toString())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Automatic weak-topic suggestion card
        weakSuggestion?.let { suggestion ->
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = WarmAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarmAmber),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Zayıf Konu Önerisi",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = WarmAmber
                            )
                            Text(
                                text = suggestion.displayTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${suggestion.questionCount} soru • ${suggestion.wrongQuestionCount} yanlış geçmişli",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onApplyWeakSuggestion(suggestion) },
                            colors = ButtonDefaults.buttonColors(containerColor = WarmAmber),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Uygula", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Last generated PDF result card
        builder.lastGenerated?.let { generated ->
            item {
                GeneratedPdfCard(
                    generated = generated,
                    onOpenOrShare = {
                        runCatching {
                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(generated.shareUri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(openIntent, "PDF'i Aç veya Paylaş")
                            )
                        }.onFailure {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, generated.shareUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "PDF'i Paylaş")
                            )
                        }
                    },
                    onEvaluateNow = { onOpenEvaluateSession(generated.sessionId) }
                )
            }
        }

        // Filter Builder Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Takviye Testi Ayarları",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    // Exam filter
                    Text("Sınav Türü", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = builder.selectedExam == null,
                            onClick = { onSetExam(null) },
                            label = { Text("Tümü") }
                        )
                        ExamType.entries.forEach { type ->
                            FilterChip(
                                selected = builder.selectedExam == type,
                                onClick = { onSetExam(type) },
                                label = { Text(type.shortLabel) }
                            )
                        }
                    }

                    // Subject filter
                    val subjList = if (builder.selectedExam != null) {
                        YksCatalog.subjectsFor(builder.selectedExam).map { it.subject }
                    } else {
                        SubjectKey.entries
                    }
                    Text("Ders", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = builder.selectedSubject == null,
                                onClick = { onSetSubject(null) },
                                label = { Text("Tüm Dersler") }
                            )
                        }
                        items(subjList) { subj ->
                            FilterChip(
                                selected = builder.selectedSubject == subj,
                                onClick = { onSetSubject(subj) },
                                label = { Text(subj.displayName) }
                            )
                        }
                    }

                    // Optional topic filter
                    if (availableTopics.isNotEmpty()) {
                        Text("Konu (İsteğe bağlı)", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = builder.selectedTopic.isBlank(),
                                    onClick = { onSetTopic("") },
                                    label = { Text("Tüm Konular") }
                                )
                            }
                            items(availableTopics) { topic ->
                                FilterChip(
                                    selected = RepeatAlgorithm.normalizeTopic(builder.selectedTopic) ==
                                        RepeatAlgorithm.normalizeTopic(topic),
                                    onClick = { onSetTopic(topic) },
                                    label = { Text(topic) }
                                )
                            }
                        }
                    }

                    // Repeat level filter
                    Text("Tekrar Seviyesi", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RepeatLevel.entries.forEach { level ->
                            val selected = level in builder.selectedLevels
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleLevel(level) },
                                label = { Text(level.label) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = when (level) {
                                        RepeatLevel.CRITICAL -> PendingCoral.copy(alpha = 0.16f)
                                        RepeatLevel.MEDIUM -> WarmAmber.copy(alpha = 0.16f)
                                        RepeatLevel.EASY -> SolvedGreen.copy(alpha = 0.16f)
                                    }
                                )
                            )
                        }
                    }

                    // Question count selector (5, 10, 15, 20 + custom up to 50)
                    Text("Soru Sayısı (En fazla 50)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(5, 10, 15, 20).forEach { preset ->
                            val selected = builder.targetCount == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onSetCount(preset) },
                                label = { Text("$preset") }
                            )
                        }
                        OutlinedTextField(
                            value = customCountInput,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(2)
                                customCountInput = digits
                                digits.toIntOrNull()?.let { num ->
                                    if (num in 1..50) onSetCount(num)
                                }
                            },
                            label = { Text("Özel") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(84.dp)
                        )
                    }

                    if (builder.targetCount > 35) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = WarmAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "35+ soru seçildi; PDF oluşturma biraz zaman alabilir.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber
                            )
                        }
                    }

                    OutlinedTextField(
                        value = builder.customTitle,
                        onValueChange = onSetTitle,
                        label = { Text("Test Başlığı (İsteğe bağlı)") },
                        placeholder = { Text("Örn: AYT Türev Tekrar Testi") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (builder.errorMessage != null) {
                        Surface(
                            color = PendingCoral.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = builder.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = PendingCoral,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (builder.isGenerating) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "PDF hazırlanıyor: ${builder.progressCurrent} / ${builder.progressTotal}",
                                style = MaterialTheme.typography.labelLarge,
                                color = AytTeal
                            )
                            val prog = if (builder.progressTotal > 0) {
                                builder.progressCurrent.toFloat() / builder.progressTotal.toFloat()
                            } else 0f
                            LinearProgressIndicator(
                                progress = { prog },
                                color = AytTeal,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Button(
                            onClick = onGeneratePdf,
                            enabled = candidates.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = AytTeal),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("generate_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.pdf_generate_btn)} (${candidates.size} Soru)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // Preview numbered list
        if (candidates.isNotEmpty()) {
            item {
                Text(
                    text = "PDF Soru Sırası (${candidates.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            itemsIndexed(candidates, key = { _, q -> "preview_${q.id}" }) { index, q ->
                val exam = ExamType.fromId(q.examType)
                val subj = SubjectKey.fromId(q.subjectId)
                val lvl = RepeatLevel.fromId(q.repeatLevel)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = TytIndigo.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = TytIndigo,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${exam.shortLabel} ${subj.displayName}" +
                                    (if (q.topic.isNotBlank()) " • ${q.topic}" else ""),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Seviye: ${lvl.label}" +
                                    (if (q.wrongCount > 0) " • ${q.wrongCount}× yanlış" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Recent PDF Test Sessions (evaluate later)
        if (recentSessions.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Son PDF Testleri",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(recentSessions, key = { "session_${it.session.id}" }) { sessionWithItems ->
                val session = sessionWithItems.session
                val totalItems = sessionWithItems.items.size
                val markedCount = sessionWithItems.items.count {
                    ReviewResult.fromId(it.result) != ReviewResult.NONE
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (session.isCompleted) SolvedGreen.copy(alpha = 0.14f)
                                    else AytTeal.copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (session.isCompleted) Icons.Rounded.FactCheck else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (session.isCompleted) SolvedGreen else AytTeal
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatTurkishDate(session.createdAt)} • $totalItems soru" +
                                    (if (session.isCompleted) " • Değerlendirildi ($markedCount/$totalItems)" else " • Bekliyor"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onOpenEvaluateSession(session.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (session.isCompleted) MaterialTheme.colorScheme.surfaceVariant else AytTeal,
                                contentColor = if (session.isCompleted) MaterialTheme.colorScheme.onSurface else Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (session.isCompleted) "Aç" else "Değerlendir",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedPdfCard(
    generated: GeneratedPdfUiState,
    onOpenOrShare: () -> Unit,
    onEvaluateNow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SolvedGreen.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, SolvedGreen.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = SolvedGreen
                )
                Text(
                    text = "PDF Hazır: ${generated.title}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = buildString {
                    append("${generated.totalIncluded} soru eklendi")
                    if (generated.skippedCount > 0) {
                        append(" (${generated.skippedCount} fotoğraf dosyası bulunamadı / atlandı)")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenOrShare,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_share_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.pdf_open_share),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onEvaluateNow,
                    colors = ButtonDefaults.buttonColors(containerColor = SolvedGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("evaluate_pdf_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FactCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.pdf_evaluate_now),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
