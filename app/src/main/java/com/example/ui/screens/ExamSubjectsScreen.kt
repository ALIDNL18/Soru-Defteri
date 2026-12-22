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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExamType
import com.example.data.SubjectCatalogItem
import com.example.data.SubjectKey
import com.example.data.YksCatalog
import com.example.ui.SubjectStats
import com.example.ui.components.SubjectIconBadge
import com.example.ui.theme.AytTeal
import com.example.ui.theme.PendingCoral
import com.example.ui.theme.SolvedGreen
import com.example.ui.theme.TytIndigo
import com.example.ui.theme.subjectVisualStyle
import java.io.File

@Composable
fun ExamSubjectsScreen(
    examType: ExamType,
    subjectStats: Map<Pair<ExamType, SubjectKey>, SubjectStats>,
    onOpenSubject: (SubjectKey) -> Unit,
    onQuickAddForSubject: (SubjectKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val subjects = YksCatalog.subjectsFor(examType)
    val totalInExam = subjects.sumOf { subjectStats[examType to it.subject]?.total ?: 0 }
    val solvedInExam = subjects.sumOf { subjectStats[examType to it.subject]?.solved ?: 0 }
    val pendingInExam = totalInExam - solvedInExam

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ExamHeaderBanner(
                examType = examType,
                subjectCount = subjects.size,
                totalQuestions = totalInExam,
                solvedQuestions = solvedInExam,
                pendingQuestions = pendingInExam
            )
        }

        items(
            items = subjects,
            key = { "${examType.id}_${it.subject.id}" }
        ) { item ->
            val stats = subjectStats[examType to item.subject] ?: SubjectStats()
            SubjectCard(
                item = item,
                stats = stats,
                onClick = { onOpenSubject(item.subject) },
                onQuickAdd = { onQuickAddForSubject(item.subject) }
            )
        }
    }
}

@Composable
private fun ExamHeaderBanner(
    examType: ExamType,
    subjectCount: Int,
    totalQuestions: Int,
    solvedQuestions: Int,
    pendingQuestions: Int
) {
    val gradientColors = if (examType == ExamType.TYT) {
        listOf(TytIndigo, Color(0xFF1A2B4C))
    } else {
        listOf(AytTeal, Color(0xFF0A4A3E))
    }
    val progress = if (totalQuestions == 0) 0f else solvedQuestions.toFloat() / totalQuestions.toFloat()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradientColors))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (examType == ExamType.TYT) {
                            stringResource(R.string.tyt_title)
                        } else {
                            stringResource(R.string.ayt_title)
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Text(
                        text = "${examType.fullLabel} • $subjectCount Ders",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = totalQuestions.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "soru",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = Color(0xFF7FE0B8),
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeCap = StrokeCap.Round
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$solvedQuestions öğrenildi",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Text(
                        text = "$pendingQuestions tekrar bekliyor",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectCard(
    item: SubjectCatalogItem,
    stats: SubjectStats,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val style = subjectVisualStyle(item.subject)
    val progress = if (stats.total == 0) 0f else stats.solved.toFloat() / stats.total.toFloat()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("subject_card_${item.examType.id.lowercase()}_${item.subject.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 0.dp, end = 6.dp, top = 0.dp, bottom = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Accent highlighter strip on the left edge
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(98.dp)
                    .background(style.accent)
            )
            Spacer(modifier = Modifier.width(14.dp))

            if (stats.latestPhotoPath != null && File(stats.latestPhotoPath).exists()) {
                Box(modifier = Modifier.size(54.dp)) {
                    AsyncImage(
                        model = File(stats.latestPhotoPath),
                        contentDescription = stringResource(R.string.cd_question_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(style.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = style.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            } else {
                SubjectIconBadge(
                    subject = item.subject,
                    size = 54.dp,
                    iconSize = 26.dp,
                    cornerRadius = 15.dp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(item.subject.labelRes),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stats.pending > 0) {
                        Surface(
                            color = PendingCoral.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${stats.pending} yeni",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PendingCoral,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = if (stats.total == 0) "Henüz soru yok" else "${stats.total} soru • ${stats.solved} çözüldü",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (stats.total > 0 && stats.pending == 0) SolvedGreen else style.accent
                    )
                    if (stats.total > 0) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = style.accent,
                            trackColor = style.container,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }

            IconButton(
                onClick = onQuickAdd,
                modifier = Modifier.testTag("quick_add_${item.examType.id.lowercase()}_${item.subject.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(style.container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_add_question),
                        tint = style.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(20.dp)
            )
        }
    }
}
