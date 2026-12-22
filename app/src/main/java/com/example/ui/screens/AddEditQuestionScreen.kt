package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.runtime.collectAsState
import com.example.data.Difficulty
import com.example.data.ErrorReason
import com.example.data.ExamType
import com.example.data.PhotoStorageManager
import com.example.data.RepeatAlgorithm
import com.example.data.RepeatLevel
import com.example.data.SubjectKey
import com.example.data.WrongQuestionEntity
import com.example.data.YksCatalog
import com.example.ui.theme.AytTeal
import com.example.ui.theme.PendingCoral
import com.example.ui.theme.SolvedGreen
import com.example.ui.theme.TytIndigo
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.subjectVisualStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditQuestionScreen(
    existingQuestion: WrongQuestionEntity?,
    initialExamType: ExamType,
    initialSubject: SubjectKey,
    photoStorage: PhotoStorageManager,
    onBack: () -> Unit,
    onSaveNew: (
        examType: ExamType,
        subject: SubjectKey,
        photoUri: Uri,
        rotationDegrees: Int,
        topic: String,
        errorReason: String,
        difficulty: String,
        note: String,
        isSolved: Boolean,
        repeatLevel: RepeatLevel,
        onDone: (Long) -> Unit,
        onError: (Throwable) -> Unit
    ) -> Unit,
    onSaveEdit: (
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
        repeatLevel: RepeatLevel,
        onDone: () -> Unit,
        onError: (Throwable) -> Unit
    ) -> Unit,
    observeTopics: (ExamType, SubjectKey) -> Flow<List<String>> = { _, _ -> emptyFlow() }
) {
    val isEditing = existingQuestion != null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var examType by remember(existingQuestion?.id) {
        mutableStateOf(
            existingQuestion?.let { ExamType.fromId(it.examType) } ?: initialExamType
        )
    }
    var subject by remember(existingQuestion?.id) {
        mutableStateOf(
            existingQuestion?.let { SubjectKey.fromId(it.subjectId) } ?: initialSubject
        )
    }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var topic by remember(existingQuestion?.id) { mutableStateOf(existingQuestion?.topic ?: "") }
    var errorReason by remember(existingQuestion?.id) { mutableStateOf(existingQuestion?.errorReason ?: "") }
    var difficulty by remember(existingQuestion?.id) {
        mutableStateOf(existingQuestion?.difficulty ?: Difficulty.ORTA.label)
    }
    var repeatLevel by remember(existingQuestion?.id) {
        mutableStateOf(
            existingQuestion?.let { RepeatLevel.fromId(it.repeatLevel) } ?: RepeatLevel.MEDIUM
        )
    }
    var note by remember(existingQuestion?.id) { mutableStateOf(existingQuestion?.note ?: "") }
    var isSolved by remember(existingQuestion?.id) { mutableStateOf(existingQuestion?.isSolved ?: false) }
    var isSaving by remember { mutableStateOf(false) }

    val existingTopics by remember(examType, subject) {
        observeTopics(examType, subject)
    }.collectAsState(initial = emptyList())

    // Ensure selected subject is valid for chosen exam type (e.g., Türkçe only exists in TYT)
    LaunchedEffect(examType) {
        val validSubjects = YksCatalog.subjectsFor(examType).map { it.subject }
        if (subject !in validSubjects) {
            subject = validSubjects.first()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            rotationDegrees = 0
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            pickedPhotoUri = pendingCameraUri
            rotationDegrees = 0
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val (uri, _) = photoStorage.createTempCameraUri()
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.error_camera_unavailable))
            }
        }
    }

    val launchGallery: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val activeSubjectStyle = subjectVisualStyle(subject)
    val catalogItem = YksCatalog.find(examType, subject)
    val hasPhoto = pickedPhotoUri != null || (existingQuestion?.photoPath?.isNotBlank() == true)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("add_edit_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = if (isEditing) {
                            stringResource(R.string.edit_title)
                        } else {
                            stringResource(R.string.add_title)
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            if (!hasPhoto) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.error_no_photo)
                                    )
                                }
                                return@Button
                            }
                            isSaving = true
                            if (existingQuestion == null) {
                                val uri = pickedPhotoUri ?: run {
                                    isSaving = false
                                    return@Button
                                }
                                onSaveNew(
                                    examType,
                                    subject,
                                    uri,
                                    rotationDegrees,
                                    topic,
                                    errorReason,
                                    difficulty,
                                    note,
                                    isSolved,
                                    repeatLevel,
                                    { _ -> isSaving = false },
                                    { error ->
                                        isSaving = false
                                        val detail = "${error.javaClass.simpleName}: ${error.message ?: "Detay yok"}"
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = "${context.getString(R.string.error_save_failed)} ($detail)",
                                                duration = SnackbarDuration.Long
                                            )
                                        }
                                    }
                                )
                            } else {
                                onSaveEdit(
                                    existingQuestion,
                                    examType,
                                    subject,
                                    pickedPhotoUri,
                                    rotationDegrees,
                                    topic,
                                    errorReason,
                                    difficulty,
                                    note,
                                    isSolved,
                                    repeatLevel,
                                    { isSaving = false },
                                    { error ->
                                        isSaving = false
                                        val detail = "${error.javaClass.simpleName}: ${error.message ?: "Detay yok"}"
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = "${context.getString(R.string.error_save_failed)} ($detail)",
                                                duration = SnackbarDuration.Long
                                            )
                                        }
                                    }
                                )
                            }
                        },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = activeSubjectStyle.accent),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_question_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = stringResource(R.string.action_save),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Photo picker / preview card
            PhotoCaptureCard(
                pickedPhotoUri = pickedPhotoUri,
                existingPhotoPath = existingQuestion?.photoPath,
                rotationDegrees = rotationDegrees,
                accentColor = activeSubjectStyle.accent,
                softColor = activeSubjectStyle.container,
                onTakePhoto = launchCamera,
                onPickGallery = launchGallery,
                onRotate = { rotationDegrees = (rotationDegrees + 90) % 360 }
            )

            // Exam Type Selector (TYT / AYT)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.label_exam_type))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExamType.entries.forEach { type ->
                        val selected = examType == type
                        val solid = if (type == ExamType.TYT) TytIndigo else AytTeal
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { examType = type }
                                .testTag("select_exam_${type.id.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) solid else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 0.dp else 1.dp,
                                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${type.shortLabel} (${YksCatalog.subjectsFor(type).size} Ders)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Subject Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.label_subject))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    YksCatalog.subjectsFor(examType).forEach { item ->
                        val selected = subject == item.subject
                        val sStyle = subjectVisualStyle(item.subject)
                        FilterChip(
                            selected = selected,
                            onClick = { subject = item.subject },
                            leadingIcon = {
                                Icon(
                                    imageVector = sStyle.icon,
                                    contentDescription = null,
                                    tint = if (selected) Color.White else sStyle.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.subject.labelRes),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = sStyle.accent,
                                selectedLabelColor = Color.White,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("select_subject_${item.subject.id}")
                        )
                    }
                }
            }

            // Explicit "Tekrar" section with repeat level chips + optional Konu with previous-topic suggestions
            val mergedTopicSuggestions = remember(existingTopics, catalogItem.suggestedTopics) {
                val seen = mutableSetOf<String>()
                val list = mutableListOf<Pair<String, Boolean>>()
                existingTopics.forEach { t ->
                    val key = RepeatAlgorithm.normalizeTopic(t)
                    if (key.isNotBlank() && seen.add(key)) {
                        list.add(t.trim() to true)
                    }
                }
                catalogItem.suggestedTopics.forEach { t ->
                    val key = RepeatAlgorithm.normalizeTopic(t)
                    if (key.isNotBlank() && seen.add(key)) {
                        list.add(t to false)
                    }
                }
                list
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = null,
                            tint = activeSubjectStyle.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        SectionLabel(stringResource(R.string.section_repeat))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RepeatLevel.entries.forEach { level ->
                            val selected = repeatLevel == level
                            val levelColor = when (level) {
                                RepeatLevel.CRITICAL -> PendingCoral
                                RepeatLevel.MEDIUM -> WarmAmber
                                RepeatLevel.EASY -> SolvedGreen
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { repeatLevel = level }
                                    .testTag("select_repeat_${level.id.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) levelColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) levelColor else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = level.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) levelColor else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${level.initialDays} günde",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) levelColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = level.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text(stringResource(R.string.label_topic)) },
                        placeholder = { Text(stringResource(R.string.hint_topic)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = activeSubjectStyle.accent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("topic_input")
                    )

                    Text(
                        text = if (existingTopics.isNotEmpty()) {
                            "Önceki konuların ve hızlı öneriler"
                        } else {
                            stringResource(R.string.label_suggested_topics)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(mergedTopicSuggestions, key = { it.first + "_" + it.second }) { (suggested, isExisting) ->
                            val selected = RepeatAlgorithm.normalizeTopic(topic) == RepeatAlgorithm.normalizeTopic(suggested)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = when {
                                    selected -> activeSubjectStyle.container
                                    isExisting -> activeSubjectStyle.container.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = when {
                                    selected -> BorderStroke(1.dp, activeSubjectStyle.accent)
                                    isExisting -> BorderStroke(0.8.dp, activeSubjectStyle.accent.copy(alpha = 0.4f))
                                    else -> null
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { topic = if (selected) "" else suggested }
                            ) {
                                Text(
                                    text = if (isExisting) "★ $suggested" else suggested,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected || isExisting) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected || isExisting) activeSubjectStyle.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Error reason chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.label_error_reason))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ErrorReason.entries.forEach { reason ->
                        val selected = errorReason == reason.label
                        FilterChip(
                            selected = selected,
                            onClick = { errorReason = if (selected) "" else reason.label },
                            label = {
                                Text(
                                    text = reason.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeSubjectStyle.container,
                                selectedLabelColor = activeSubjectStyle.accent,
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = activeSubjectStyle.accent.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Difficulty & status row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.label_difficulty))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Difficulty.entries.forEach { diff ->
                        val selected = difficulty == diff.label
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { difficulty = diff.label },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) activeSubjectStyle.container else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) activeSubjectStyle.accent else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = diff.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) activeSubjectStyle.accent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Status toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.label_status))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChoiceCard(
                        label = stringResource(R.string.filter_pending),
                        selected = !isSolved,
                        icon = Icons.Rounded.Schedule,
                        selectedColor = MaterialTheme.colorScheme.error,
                        onClick = { isSolved = false },
                        modifier = Modifier.weight(1f)
                    )
                    StatusChoiceCard(
                        label = stringResource(R.string.filter_solved),
                        selected = isSolved,
                        icon = Icons.Rounded.CheckCircle,
                        selectedColor = SolvedGreen,
                        onClick = { isSolved = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Note input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.label_note))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text(stringResource(R.string.hint_note)) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = activeSubjectStyle.accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_input")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PhotoCaptureCard(
    pickedPhotoUri: Uri?,
    existingPhotoPath: String?,
    rotationDegrees: Int,
    accentColor: Color,
    softColor: Color,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onRotate: () -> Unit
) {
    val model: Any? = pickedPhotoUri ?: existingPhotoPath?.takeIf { it.isNotBlank() }?.let { File(it) }

    if (model != null) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.25f)
                        .background(Color(0xFF13171F)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = model,
                        contentDescription = stringResource(R.string.cd_question_photo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(rotationZ = rotationDegrees.toFloat())
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onRotate,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_rotate_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_rotate))
                    }
                    OutlinedButton(
                        onClick = onTakePhoto,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kamera")
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeri")
                    }
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = softColor.copy(alpha = 0.55f),
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Yanlış sorunun fotoğrafını ekle",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTakePhoto,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("take_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_take_photo),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_pick_gallery),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChoiceCard(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) selectedColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) selectedColor else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) selectedColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface
    )
}
