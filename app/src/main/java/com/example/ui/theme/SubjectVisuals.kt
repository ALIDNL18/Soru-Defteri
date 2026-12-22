package com.example.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Science
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.ExamType
import com.example.data.SubjectKey

@Immutable
data class SubjectVisualStyle(
    val accent: Color,
    val container: Color,
    val icon: ImageVector
)

@Immutable
data class ExamVisualStyle(
    val accent: Color,
    val container: Color
)

@Composable
fun subjectVisualStyle(subject: SubjectKey): SubjectVisualStyle {
    val dark = LocalIsDarkTheme.current
    return when (subject) {
        SubjectKey.TURKCE -> SubjectVisualStyle(
            accent = if (dark) TurkceAccentDark else TurkceAccent,
            container = if (dark) TurkceContainerDark else TurkceContainer,
            icon = Icons.Rounded.AutoStories
        )
        SubjectKey.MATEMATIK -> SubjectVisualStyle(
            accent = if (dark) MatematikAccentDark else MatematikAccent,
            container = if (dark) MatematikContainerDark else MatematikContainer,
            icon = Icons.Rounded.Calculate
        )
        SubjectKey.FIZIK -> SubjectVisualStyle(
            accent = if (dark) FizikAccentDark else FizikAccent,
            container = if (dark) FizikContainerDark else FizikContainer,
            icon = Icons.Rounded.Bolt
        )
        SubjectKey.KIMYA -> SubjectVisualStyle(
            accent = if (dark) KimyaAccentDark else KimyaAccent,
            container = if (dark) KimyaContainerDark else KimyaContainer,
            icon = Icons.Rounded.Science
        )
        SubjectKey.BIYOLOJI -> SubjectVisualStyle(
            accent = if (dark) BiyolojiAccentDark else BiyolojiAccent,
            container = if (dark) BiyolojiContainerDark else BiyolojiContainer,
            icon = Icons.Rounded.Biotech
        )
    }
}

@Composable
fun examVisualStyle(examType: ExamType): ExamVisualStyle {
    val dark = LocalIsDarkTheme.current
    return when (examType) {
        ExamType.TYT -> ExamVisualStyle(
            accent = if (dark) Color(0xFF9BB8FF) else TytIndigo,
            container = if (dark) Color(0xFF1E2D52) else TytIndigoSoft
        )
        ExamType.AYT -> ExamVisualStyle(
            accent = if (dark) Color(0xFF7ED9C2) else AytTeal,
            container = if (dark) Color(0xFF144237) else AytTealSoft
        )
    }
}

@Composable
fun solvedStatusColors(isSolved: Boolean): Pair<Color, Color> {
    val dark = LocalIsDarkTheme.current
    return if (isSolved) {
        if (dark) Color(0xFF7FE0B8) to Color(0xFF16352A)
        else SolvedGreen to SolvedGreenSoft
    } else {
        if (dark) Color(0xFFFFA585) to Color(0xFF3E2219)
        else PendingCoral to PendingCoralSoft
    }
}
