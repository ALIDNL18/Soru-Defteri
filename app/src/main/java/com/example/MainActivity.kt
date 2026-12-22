package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AppDatabase
import com.example.data.ExamType
import com.example.data.PhotoStorageManager
import com.example.data.QuestionRepository
import com.example.data.SubjectKey
import com.example.sync.DriveSyncManager
import com.example.sync.DriveSyncPrefs
import com.example.ui.QuestionViewModel
import com.example.ui.ReviewViewModel
import com.example.ui.components.DriveSyncSheet
import com.example.ui.screens.AddEditQuestionScreen
import com.example.ui.screens.EvaluatePdfTestScreen
import com.example.ui.screens.ExamSubjectsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.QuestionDetailScreen
import com.example.ui.screens.ReviewScreen
import com.example.ui.screens.SubjectGalleryScreen
import com.example.ui.theme.AytTeal
import com.example.ui.theme.SoruDefteriTheme
import com.example.ui.theme.TytIndigo
import com.example.ui.theme.WarmAmber
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope

object AppRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_TYT = "tyt"
    const val ROUTE_AYT = "ayt"
    const val ROUTE_REVIEW = "review"
    const val ROUTE_EVALUATE_TEST = "evaluate_test/{sessionId}"
    const val ROUTE_GALLERY = "gallery/{examType}/{subjectId}"
    const val ROUTE_DETAIL = "detail/{questionId}"
    const val ROUTE_ADD = "add?examType={examType}&subjectId={subjectId}"
    const val ROUTE_EDIT = "edit/{questionId}"

    fun gallery(examType: ExamType, subject: SubjectKey) =
        "gallery/${examType.id}/${subject.id}"

    fun detail(questionId: Long) = "detail/$questionId"

    fun add(examType: ExamType = ExamType.TYT, subject: SubjectKey = SubjectKey.MATEMATIK) =
        "add?examType=${examType.id}&subjectId=${subject.id}"

    fun edit(questionId: Long) = "edit/$questionId"

    fun evaluateTest(sessionId: Long) = "evaluate_test/$sessionId"
}

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelTabs = listOf(
    TopLevelTab(
        route = AppRoutes.ROUTE_HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    TopLevelTab(
        route = AppRoutes.ROUTE_TYT,
        labelRes = R.string.nav_tyt,
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_tyt"
    ),
    TopLevelTab(
        route = AppRoutes.ROUTE_AYT,
        labelRes = R.string.nav_ayt,
        selectedIcon = Icons.Rounded.School,
        unselectedIcon = Icons.Outlined.School,
        testTag = "nav_ayt"
    ),
    TopLevelTab(
        route = AppRoutes.ROUTE_REVIEW,
        labelRes = R.string.nav_review,
        selectedIcon = Icons.Rounded.Replay,
        unselectedIcon = Icons.Outlined.Replay,
        testTag = "nav_review"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SoruDefteriTheme {
                SoruDefteriApp()
            }
        }
    }
}

@Composable
fun SoruDefteriApp() {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val repository = remember(db, context) {
        val photoStorage = PhotoStorageManager(context.applicationContext)
        QuestionRepository(db.wrongQuestionDao(), photoStorage)
    }
    val driveSyncPrefs = remember(context) { DriveSyncPrefs(context.applicationContext) }
    val driveSyncManager = remember(repository, driveSyncPrefs) {
        DriveSyncManager(repository, driveSyncPrefs)
    }
    val viewModel: QuestionViewModel = viewModel(
        factory = QuestionViewModel.factory(repository, driveSyncManager, driveSyncPrefs)
    )
    val reviewViewModel: ReviewViewModel = viewModel(
        factory = ReviewViewModel.factory(repository, db.pdfTestDao())
    )
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val reviewState by reviewViewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    var showDriveSheet by remember { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val activity = context.findActivity()
            if (activity != null) {
                runCatching {
                    Identity.getAuthorizationClient(activity)
                        .getAuthorizationResultFromIntent(result.data)
                }.onSuccess { authResult ->
                    val token = authResult.accessToken
                    if (!token.isNullOrBlank()) {
                        viewModel.performDriveSync(token)
                    } else {
                        viewModel.setSyncError("Google Drive erişim anahtarı alınamadı.")
                    }
                }.onFailure { err ->
                    viewModel.setSyncError(formatAuthError(err))
                }
            }
        } else {
            viewModel.setSyncError("Google Drive izni iptal edildi.")
        }
    }

    val startDriveAuthorization: () -> Unit = {
        val activity = context.findActivity()
        if (activity == null) {
            viewModel.setSyncError("Google yetkilendirme ekranı açılamadı.")
        } else {
            viewModel.clearSyncError()
            val authRequest = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DriveSyncManager.DRIVE_SCOPE)))
                .build()
            Identity.getAuthorizationClient(activity)
                .authorize(authRequest)
                .addOnSuccessListener { authResult ->
                    if (authResult.hasResolution()) {
                        val pendingIntent = authResult.pendingIntent
                        if (pendingIntent != null) {
                            authLauncher.launch(
                                IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                            )
                        } else {
                            viewModel.setSyncError("Google izin ekranı başlatılamadı.")
                        }
                    } else {
                        val token = authResult.accessToken
                        if (!token.isNullOrBlank()) {
                            viewModel.performDriveSync(token)
                        } else {
                            viewModel.setSyncError("Google Drive erişim anahtarı alınamadı.")
                        }
                    }
                }
                .addOnFailureListener { err ->
                    viewModel.setSyncError(formatAuthError(err))
                }
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = currentRoute in TopLevelTabs.map { it.route }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val fabColor = when (currentRoute) {
        AppRoutes.ROUTE_TYT -> TytIndigo
        AppRoutes.ROUTE_AYT -> AytTeal
        else -> MaterialTheme.colorScheme.primary
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val indicatorColor = when (tab.route) {
                                AppRoutes.ROUTE_TYT -> TytIndigo.copy(alpha = 0.14f)
                                AppRoutes.ROUTE_AYT -> AytTeal.copy(alpha = 0.14f)
                                AppRoutes.ROUTE_REVIEW -> WarmAmber.copy(alpha = 0.16f)
                                else -> MaterialTheme.colorScheme.primaryContainer
                            }
                            val activeContent = when (tab.route) {
                                AppRoutes.ROUTE_TYT -> TytIndigo
                                AppRoutes.ROUTE_AYT -> AytTeal
                                AppRoutes.ROUTE_REVIEW -> WarmAmber
                                else -> MaterialTheme.colorScheme.primary
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activeContent,
                                    selectedTextColor = activeContent,
                                    indicatorColor = indicatorColor,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (isTopLevel && currentRoute != AppRoutes.ROUTE_REVIEW) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            val defaultExam = if (currentRoute == AppRoutes.ROUTE_AYT) ExamType.AYT else ExamType.TYT
                            navController.navigate(AppRoutes.add(defaultExam, SubjectKey.MATEMATIK))
                        },
                        containerColor = fabColor,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("main_add_fab"),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.action_add_question),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (isTopLevel && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val indicatorColor = when (tab.route) {
                                AppRoutes.ROUTE_TYT -> TytIndigo.copy(alpha = 0.14f)
                                AppRoutes.ROUTE_AYT -> AytTeal.copy(alpha = 0.14f)
                                AppRoutes.ROUTE_REVIEW -> WarmAmber.copy(alpha = 0.16f)
                                else -> MaterialTheme.colorScheme.primaryContainer
                            }
                            val activeContent = when (tab.route) {
                                AppRoutes.ROUTE_TYT -> TytIndigo
                                AppRoutes.ROUTE_AYT -> AytTeal
                                AppRoutes.ROUTE_REVIEW -> WarmAmber
                                else -> MaterialTheme.colorScheme.primary
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = activeContent,
                                    selectedTextColor = activeContent,
                                    indicatorColor = indicatorColor
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.ROUTE_HOME,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(AppRoutes.ROUTE_HOME) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                HomeScreen(
                                    state = homeState,
                                    syncState = syncState,
                                    onOpenDriveSync = {
                                        viewModel.clearSyncError()
                                        showDriveSheet = true
                                    },
                                    onOpenExam = { exam ->
                                        navigateToTab(
                                            if (exam == ExamType.TYT) AppRoutes.ROUTE_TYT else AppRoutes.ROUTE_AYT
                                        )
                                    },
                                    onOpenSubject = { exam, subj ->
                                        navController.navigate(AppRoutes.gallery(exam, subj))
                                    },
                                    onOpenQuestion = { id ->
                                        navController.navigate(AppRoutes.detail(id))
                                    },
                                    onAddQuestionClick = {
                                        navController.navigate(AppRoutes.add(ExamType.TYT, SubjectKey.MATEMATIK))
                                    },
                                    onOpenReview = {
                                        navigateToTab(AppRoutes.ROUTE_REVIEW)
                                    }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_TYT) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                ExamSubjectsScreen(
                                    examType = ExamType.TYT,
                                    subjectStats = homeState.subjectStats,
                                    onOpenSubject = { subj ->
                                        navController.navigate(AppRoutes.gallery(ExamType.TYT, subj))
                                    },
                                    onQuickAddForSubject = { subj ->
                                        navController.navigate(AppRoutes.add(ExamType.TYT, subj))
                                    }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_AYT) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                ExamSubjectsScreen(
                                    examType = ExamType.AYT,
                                    subjectStats = homeState.subjectStats,
                                    onOpenSubject = { subj ->
                                        navController.navigate(AppRoutes.gallery(ExamType.AYT, subj))
                                    },
                                    onQuickAddForSubject = { subj ->
                                        navController.navigate(AppRoutes.add(ExamType.AYT, subj))
                                    }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_REVIEW) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                ReviewScreen(
                                    state = reviewState,
                                    onMarkAnswer = { q, isCorrect -> reviewViewModel.markAnswer(q, isCorrect) },
                                    onUndoLastReview = { reviewViewModel.undoLastReview() },
                                    onUpgradeLastToCritical = { reviewViewModel.upgradeLastToCritical() },
                                    onDismissUndo = { reviewViewModel.dismissUndoBanner() },
                                    onClearEvaluationMessage = { reviewViewModel.clearEvaluationMessage() },
                                    onStartPriorityAllMode = { reviewViewModel.startPriorityAllMode() },
                                    onExitPriorityAllMode = { reviewViewModel.exitPriorityAllMode() },
                                    onSetPdfExam = { reviewViewModel.setPdfExam(it) },
                                    onSetPdfSubject = { reviewViewModel.setPdfSubject(it) },
                                    onSetPdfTopic = { reviewViewModel.setPdfTopic(it) },
                                    onTogglePdfRepeatLevel = { reviewViewModel.togglePdfRepeatLevel(it) },
                                    onSetPdfCount = { reviewViewModel.setPdfCount(it) },
                                    onSetPdfTitle = { reviewViewModel.setPdfTitle(it) },
                                    onApplyWeakSuggestion = { reviewViewModel.applyWeakSuggestion(it) },
                                    onGeneratePdf = { reviewViewModel.generatePdf(context) },
                                    onOpenEvaluateSession = { sessionId ->
                                        navController.navigate(AppRoutes.evaluateTest(sessionId))
                                    },
                                    onDeletePdfSession = { sessionId ->
                                        reviewViewModel.deletePdfSession(sessionId)
                                    }
                                )
                            }
                        }

                        composable(
                            route = AppRoutes.ROUTE_EVALUATE_TEST,
                            arguments = listOf(
                                navArgument("sessionId") { type = NavType.LongType }
                            )
                        ) { entry ->
                            val sessionId = entry.arguments?.getLong("sessionId") ?: -1L
                            val sessionWithItems by remember(sessionId) {
                                reviewViewModel.observeSessionWithItems(sessionId)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            EvaluatePdfTestScreen(
                                sessionWithItems = sessionWithItems,
                                loadQuestionsMap = { ids -> reviewViewModel.loadQuestionsMap(ids) },
                                onBack = { navController.popBackStack() },
                                onSaveEvaluation = { sId, resultsMap, onDone, onError ->
                                    reviewViewModel.savePdfEvaluation(
                                        sessionId = sId,
                                        resultsByItemId = resultsMap,
                                        onSuccess = { onDone() },
                                        onError = onError
                                    )
                                }
                            )
                        }

                        composable(
                            route = AppRoutes.ROUTE_GALLERY,
                            arguments = listOf(
                                navArgument("examType") { type = NavType.StringType },
                                navArgument("subjectId") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val examType = ExamType.fromId(entry.arguments?.getString("examType") ?: "TYT")
                            val subject = SubjectKey.fromId(entry.arguments?.getString("subjectId") ?: "matematik")
                            val subjectQuestions by remember(examType, subject) {
                                viewModel.observeSubjectQuestions(examType, subject)
                            }.collectAsStateWithLifecycle(initialValue = emptyList())

                            SubjectGalleryScreen(
                                examType = examType,
                                subject = subject,
                                questions = subjectQuestions,
                                onBack = { navController.popBackStack() },
                                onAddQuestion = {
                                    navController.navigate(AppRoutes.add(examType, subject))
                                },
                                onOpenQuestion = { id ->
                                    navController.navigate(AppRoutes.detail(id))
                                },
                                onToggleSolved = { q -> viewModel.toggleSolved(q) }
                            )
                        }

                        composable(
                            route = AppRoutes.ROUTE_DETAIL,
                            arguments = listOf(
                                navArgument("questionId") { type = NavType.LongType }
                            )
                        ) { entry ->
                            val questionId = entry.arguments?.getLong("questionId") ?: -1L
                            val question by remember(questionId) {
                                viewModel.observeQuestionById(questionId)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            val siblingIds = remember(question, homeState.allQuestions) {
                                val current = question ?: return@remember emptyList()
                                homeState.allQuestions
                                    .filter {
                                        it.examType == current.examType && it.subjectId == current.subjectId
                                    }
                                    .map { it.id }
                            }

                            QuestionDetailScreen(
                                question = question,
                                siblingIds = siblingIds,
                                photoStorage = repository.photoStorage,
                                onBack = { navController.popBackStack() },
                                onEdit = { id -> navController.navigate(AppRoutes.edit(id)) },
                                onNavigateQuestion = { targetId ->
                                    navController.navigate(AppRoutes.detail(targetId)) {
                                        popUpTo(AppRoutes.ROUTE_DETAIL) { inclusive = true }
                                    }
                                },
                                onToggleSolved = { viewModel.toggleSolved(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onRotatePhoto = { viewModel.rotatePhoto(it) },
                                onDelete = { q ->
                                    viewModel.deleteQuestion(q) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(
                            route = AppRoutes.ROUTE_ADD,
                            arguments = listOf(
                                navArgument("examType") {
                                    type = NavType.StringType
                                    defaultValue = ExamType.TYT.id
                                },
                                navArgument("subjectId") {
                                    type = NavType.StringType
                                    defaultValue = SubjectKey.MATEMATIK.id
                                }
                            )
                        ) { entry ->
                            val initExam = ExamType.fromId(entry.arguments?.getString("examType") ?: "TYT")
                            val initSubj = SubjectKey.fromId(entry.arguments?.getString("subjectId") ?: "matematik")

                            AddEditQuestionScreen(
                                existingQuestion = null,
                                initialExamType = initExam,
                                initialSubject = initSubj,
                                photoStorage = repository.photoStorage,
                                onBack = { navController.popBackStack() },
                                observeTopics = { e, s -> viewModel.observeTopicsForSubject(e, s) },
                                onSaveNew = { exam, subj, uri, rot, topic, reason, diff, note, solved, repeatLevel, onDone, onError ->
                                    viewModel.addQuestion(
                                        examType = exam,
                                        subject = subj,
                                        photoUri = uri,
                                        rotationDegrees = rot,
                                        topic = topic,
                                        errorReason = reason,
                                        difficulty = diff,
                                        note = note,
                                        isSolved = solved,
                                        repeatLevel = repeatLevel,
                                        onSuccess = { id ->
                                            onDone(id)
                                            navController.popBackStack()
                                        },
                                        onError = onError
                                    )
                                },
                                onSaveEdit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                            )
                        }

                        composable(
                            route = AppRoutes.ROUTE_EDIT,
                            arguments = listOf(
                                navArgument("questionId") { type = NavType.LongType }
                            )
                        ) { entry ->
                            val questionId = entry.arguments?.getLong("questionId") ?: -1L
                            val existing by remember(questionId) {
                                viewModel.observeQuestionById(questionId)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            AddEditQuestionScreen(
                                existingQuestion = existing,
                                initialExamType = existing?.let { ExamType.fromId(it.examType) } ?: ExamType.TYT,
                                initialSubject = existing?.let { SubjectKey.fromId(it.subjectId) } ?: SubjectKey.MATEMATIK,
                                photoStorage = repository.photoStorage,
                                onBack = { navController.popBackStack() },
                                observeTopics = { e, s -> viewModel.observeTopicsForSubject(e, s) },
                                onSaveNew = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                                onSaveEdit = { current, exam, subj, uri, rot, topic, reason, diff, note, solved, repeatLevel, onDone, onError ->
                                    viewModel.updateQuestion(
                                        existing = current,
                                        examType = exam,
                                        subject = subj,
                                        newPhotoUri = uri,
                                        extraRotationDegrees = rot,
                                        topic = topic,
                                        errorReason = reason,
                                        difficulty = diff,
                                        note = note,
                                        isSolved = solved,
                                        repeatLevel = repeatLevel,
                                        onSuccess = {
                                            onDone()
                                            navController.popBackStack()
                                        },
                                        onError = onError
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDriveSheet) {
        DriveSyncSheet(
            state = syncState,
            onDismiss = { showDriveSheet = false },
            onStartSync = startDriveAuthorization,
            onDisconnect = { viewModel.disconnectDrive() }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatAuthError(error: Throwable): String {
    if (error is ApiException) {
        return when (error.statusCode) {
            10 -> "OAuth yapılandırması eşleşmedi (kod 10). Google Cloud Console'da gen-lang-client-0155829921 projesine Android istemcisini (paket adı: com.aistudio.sorudefteri.yksqnt ve Play Store SHA-1) eklediğini kontrol et."
            12500 -> "Google ile giriş başarısız (kod 12500). Google Play Services güncel mi ve OAuth onay ekranında test kullanıcısı tanımlı mı kontrol et."
            else -> "Google yetkilendirme hatası (kod ${error.statusCode}): ${error.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }
    return "Google yetkilendirme başarısız: ${error.localizedMessage ?: "Bilinmeyen hata"}"
}
