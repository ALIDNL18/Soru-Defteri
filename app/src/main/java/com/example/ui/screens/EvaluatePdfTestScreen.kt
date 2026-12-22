package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExamType
import com.example.data.PdfTestWithItems
import com.example.data.RepeatLevel
import com.example.data.ReviewResult
import com.example.data.SubjectKey
import com.example.data.WrongQuestionEntity
import com.example.ui.components.ZoomablePhotoDialog
import com.example.ui.theme.AytTeal
import com.example.ui.theme.PendingCoral
import com.example.ui.theme.SolvedGreen
import com.example.ui.theme.TytIndigo
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvaluatePdfTestScreen(
    sessionWithItems: PdfTestWithItems?,
    loadQuestionsMap: suspend (List<Long>) -> Map<Long, WrongQuestionEntity>,
    onBack: () -> Unit,
    onSaveEvaluation: (
        sessionId: Long,
        resultsByItemId: Map<Long, ReviewResult>,
        onDone: () -> Unit,
        onError: (Throwable) -> Unit
    ) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resultsMap = remember(sessionWithItems?.session?.id) {
        mutableStateMapOf<Long, ReviewResult>()
    }
    var questionsMap by remember(sessionWithItems?.session?.id) {
        mutableStateOf<Map<Long, WrongQuestionEntity>>(emptyMap())
    }
    var isSaving by remember { mutableStateOf(false) }
    var showUnmarkedDialog by remember { mutableStateOf(false) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(sessionWithItems?.session?.id, sessionWithItems?.items?.size) {
        val current = sessionWithItems ?: return@LaunchedEffect
        current.orderedItems.forEach { item ->
            if (item.id !in resultsMap) {
                resultsMap[item.id] = ReviewResult.fromId(item.result)
            }
        }
        questionsMap = loadQuestionsMap(current.orderedItems.map { it.questionId }.distinct())
    }

    val performSave: () -> Unit = {
        val current = sessionWithItems
        if (current != null && !isSaving) {
            isSaving = true
            onSaveEvaluation(
                current.session.id,
                resultsMap.toMap(),
                {
                    isSaving = false
                    onBack()
                },
                { error ->
                    isSaving = false
                    val detail = "${error.javaClass.simpleName}: ${error.message ?: "Bilinmeyen hata"}"
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = "Değerlendirme kaydedilemedi ($detail)",
                            duration = SnackbarDuration.Long
                        )
                    }
                }
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("evaluate_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.pdf_evaluate_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        sessionWithItems?.session?.title?.let { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (sessionWithItems != null) {
                val ordered = sessionWithItems.orderedItems
                val markedCount = ordered.count {
                    (resultsMap[it.id] ?: ReviewResult.NONE) != ReviewResult.NONE
                }
                val unmarkedCount = ordered.size - markedCount

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "İşaretlenen: $markedCount / ${ordered.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                if (unmarkedCount > 0) {
                                    showUnmarkedDialog = true
                                } else {
                                    performSave()
                                }
                            },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = AytTeal),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_evaluation_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.pdf_save_and_update),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (sessionWithItems == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Test oturumu bulunamadı.", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessionWithItems.orderedItems, key = { it.id }) { item ->
                    val q = questionsMap[item.questionId]
                    val currentResult = resultsMap[item.id] ?: ReviewResult.NONE
                    val examLabel = q?.let { ExamType.fromId(it.examType).shortLabel } ?: "?"
                    val subjLabel = q?.let { SubjectKey.fromId(it.subjectId).displayName } ?: "Silinmiş Soru"
                    val levelLabel = q?.let { RepeatLevel.fromId(it.repeatLevel).label } ?: ""

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = when (currentResult) {
                                ReviewResult.CORRECT -> SolvedGreen.copy(alpha = 0.55f)
                                ReviewResult.WRONG -> PendingCoral.copy(alpha = 0.55f)
                                ReviewResult.NONE -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = TytIndigo.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "#${item.orderNumber}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TytIndigo,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }

                                if (q != null && q.photoPath.isNotBlank()) {
                                    AsyncImage(
                                        model = File(q.photoPath),
                                        contentDescription = stringResource(R.string.cd_question_photo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable {
                                                zoomedPhoto = q.photoPath to "#${item.orderNumber} • $examLabel $subjLabel"
                                            }
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$examLabel $subjLabel" +
                                            (if (!q?.topic.isNullOrBlank()) " • ${q?.topic}" else ""),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (levelLabel.isNotBlank()) {
                                        Text(
                                            text = "Seviye: $levelLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isWrong = currentResult == ReviewResult.WRONG
                                val isCorrect = currentResult == ReviewResult.CORRECT

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = q != null) {
                                            resultsMap[item.id] = if (isWrong) ReviewResult.NONE else ReviewResult.WRONG
                                        }
                                        .testTag("eval_wrong_${item.orderNumber}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isWrong) PendingCoral else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, if (isWrong) PendingCoral else MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                            tint = if (isWrong) Color.White else PendingCoral,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Yanlış",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (isWrong) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = q != null) {
                                            resultsMap[item.id] = if (isCorrect) ReviewResult.NONE else ReviewResult.CORRECT
                                        }
                                        .testTag("eval_correct_${item.orderNumber}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isCorrect) SolvedGreen else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, if (isCorrect) SolvedGreen else MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isCorrect) Color.White else SolvedGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Doğru",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (isCorrect) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUnmarkedDialog && sessionWithItems != null) {
        val unmarked = sessionWithItems.orderedItems.count {
            (resultsMap[it.id] ?: ReviewResult.NONE) == ReviewResult.NONE
        }
        AlertDialog(
            onDismissRequest = { showUnmarkedDialog = false },
            title = { Text("İşaretlenmemiş sorular var") },
            text = {
                Text("$unmarked soru boş bırakıldı. Boş bırakılan sorular atlanıp algoritmaları değiştirilmeden kaydedilecek.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnmarkedDialog = false
                        performSave()
                    }
                ) {
                    Text("Yine de Kaydet", fontWeight = FontWeight.Bold, color = AytTeal)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnmarkedDialog = false }) {
                    Text("Geri Dön")
                }
            }
        )
    }

    zoomedPhoto?.let { (path, title) ->
        ZoomablePhotoDialog(
            photoPath = path,
            title = title,
            onDismiss = { zoomedPhoto = null }
        )
    }
}
